package br.com.sentinel.game.encounter

import br.com.sentinel.game.equipment.EquipmentCatalog
import br.com.sentinel.game.equipment.EquipmentId
import br.com.sentinel.game.item.ItemCatalog
import br.com.sentinel.game.item.ItemId
import br.com.sentinel.game.progression.PlayerProgressionService
import br.com.sentinel.game.rpg.AttackResult
import br.com.sentinel.game.rpg.RpgEngine
import br.com.sentinel.game.session.GameSession
import br.com.sentinel.game.session.GameSessionRepository
import br.com.sentinel.game.session.Life
import br.com.sentinel.game.session.SessionId
import br.com.sentinel.game.session.SessionLifecycle
import br.com.sentinel.world.WorldRegion
import kotlin.random.Random

class EncounterRuleException(message: String) : IllegalStateException(message)

fun interface EncounterClock {
    fun nowEpochMillis(): Long
}

interface EncounterRandom {
    fun nextDouble(): Double
    fun nextInt(from: Int, until: Int): Int
}

class KotlinEncounterRandom : EncounterRandom {
    override fun nextDouble(): Double = Random.nextDouble()
    override fun nextInt(from: Int, until: Int): Int = Random.nextInt(from, until)
}

class RandomEncounterService(
    private val repository: GameSessionRepository,
    private val monsterCatalog: MonsterCatalog = MonsterCatalog(),
    private val rpgEngine: RpgEngine = RpgEngine(),
    private val equipmentCatalog: EquipmentCatalog = EquipmentCatalog(),
    private val itemCatalog: ItemCatalog = ItemCatalog(),
    private val progressionService: PlayerProgressionService = PlayerProgressionService(),
    private val random: EncounterRandom = KotlinEncounterRandom(),
    private val clock: EncounterClock = EncounterClock(System::currentTimeMillis),
) {
    private companion object {
        const val COOLDOWN_MIN_MILLIS = 5_000
        const val COOLDOWN_MAX_EXCLUSIVE_MILLIS = 15_001
        const val LOG_LIMIT = 14
    }

    @Synchronized
    fun attempt(
        sessionId: SessionId,
        region: WorldRegion,
        source: EncounterAttemptSource,
    ): RandomEncounterAttemptResult {
        val session = findSession(sessionId)
        session.activeMonsterEncounter?.let { active ->
            return RandomEncounterAttemptResult(snapshot(session, active))
        }

        if (session.lifecycle == SessionLifecycle.ENDED || session.player == null || session.player.life.value <= 0) {
            return RandomEncounterAttemptResult(encounter = null)
        }

        val cooldownRemaining = (session.encounterCooldownUntilEpochMillis - clock.nowEpochMillis()).coerceAtLeast(0)
        if (cooldownRemaining > 0) {
            return RandomEncounterAttemptResult(encounter = null, cooldownRemainingMillis = cooldownRemaining)
        }

        val candidates = monsterCatalog.inRegion(region).filter { monster ->
            val chance = monster.spawnChance(region, source)
            random.nextDouble() < chance
        }
        if (candidates.isEmpty()) return RandomEncounterAttemptResult(encounter = null)

        val monster = candidates[random.nextInt(0, candidates.size)]
        val initial = ActiveMonsterEncounter(
            monsterId = monster.id,
            region = region,
            monsterLife = Life(monster.life),
            monsterMaxLife = Life(monster.life),
            log = listOf(
                EncounterLogEntry("Um ${monster.name.lowercase()} surge entre as sombras.", EncounterLogTone.WARNING),
                EncounterLogEntry("${monster.name} toma a iniciativa."),
            ),
        )
        val opening = monsterAttacks(session, initial, monster, defending = false)
        repository.save(opening.session)
        return RandomEncounterAttemptResult(encounter = snapshot(opening.session, opening.active))
    }

    @Synchronized
    fun current(sessionId: SessionId): RandomEncounterSnapshot? {
        val session = findSession(sessionId)
        val active = session.activeMonsterEncounter ?: return null
        return snapshot(session, active)
    }

    @Synchronized
    fun act(sessionId: SessionId, action: EncounterAction): RandomEncounterSnapshot {
        val session = findSession(sessionId)
        val active = session.activeMonsterEncounter
            ?: throw EncounterRuleException("Nenhum encontro selvagem está ativo.")
        if (active.outcome != EncounterOutcome.ACTIVE) {
            throw EncounterRuleException("O combate já foi resolvido. Decida o destino dos espólios.")
        }
        val monster = monsterCatalog.find(active.monsterId)

        return when (action) {
            EncounterAction.ATTACK -> playerAttacks(session, active, monster)
            EncounterAction.DEFEND -> defend(session, active, monster)
            EncounterAction.FLEE -> flee(session, active, monster)
        }
    }

    @Synchronized
    fun resolveLoot(sessionId: SessionId, choice: MonsterLootChoice): MonsterLootResolution {
        val session = findSession(sessionId)
        val active = session.activeMonsterEncounter
            ?: throw EncounterRuleException("Não há espólios aguardando uma decisão.")
        if (active.outcome != EncounterOutcome.VICTORY) {
            throw EncounterRuleException("Os espólios só podem ser decididos após uma vitória.")
        }

        val completed = when (choice) {
            MonsterLootChoice.COLLECT -> grantLoot(session.copy(activeMonsterEncounter = null), active.loot)
            MonsterLootChoice.LEAVE -> session.copy(activeMonsterEncounter = null)
        }
        repository.save(completed)
        return MonsterLootResolution(snapshot(completed, active), choice)
    }

    private fun playerAttacks(
        session: GameSession,
        active: ActiveMonsterEncounter,
        monster: MonsterDefinition,
    ): RandomEncounterSnapshot {
        val player = requireNotNull(session.player)
        val playerAttributes = equipmentCatalog.effectiveAttributes(player.attributes, session.playerEquipment)
        val attack = rpgEngine.resolveAttack(
            attacker = playerAttributes,
            defender = monster.attributes,
            defenderLife = active.monsterLife,
        )
        val attackLog = if (attack.dodged) {
            EncounterLogEntry("${monster.name} esquivou do seu golpe.", EncounterLogTone.WARNING)
        } else {
            EncounterLogEntry("Seu ataque causou ${attack.damage} de dano.", EncounterLogTone.DAMAGE)
        }
        val afterPlayerAttack = active.copy(
            monsterLife = attack.remainingLife,
            log = active.log.append(attackLog),
        )

        if (attack.remainingLife.value <= 0) {
            val victoryLog = afterPlayerAttack.copy(
                log = afterPlayerAttack.log.append(
                    EncounterLogEntry("${monster.name} foi derrotado. +${monster.experienceReward} EXP.", EncounterLogTone.SUCCESS),
                ),
            )
            val loot = rollLoot(monster)
            val granted = progressionService.grantExperience(
                session,
                monster.experienceReward,
            )
            val completedEncounter = victoryLog.copy(
                outcome = EncounterOutcome.VICTORY,
                experienceGained = granted.experienceGained,
                levelsGained = granted.levelsGained,
                loot = loot,
            )
            val completed = granted.updatedSession.copy(
                activeMonsterEncounter = completedEncounter,
                encounterCooldownUntilEpochMillis = nextCooldown(),
            )
            repository.save(completed)
            return snapshot(completed, completedEncounter)
        }

        val retaliation = monsterAttacks(session, afterPlayerAttack, monster, defending = false)
        repository.save(retaliation.session)
        return snapshot(retaliation.session, retaliation.active)
    }

    private fun defend(
        session: GameSession,
        active: ActiveMonsterEncounter,
        monster: MonsterDefinition,
    ): RandomEncounterSnapshot {
        val prepared = active.copy(
            log = active.log.append(
                EncounterLogEntry("Você firma a guarda e reduz o próximo impacto.", EncounterLogTone.SUCCESS),
            ),
        )
        val retaliation = monsterAttacks(session, prepared, monster, defending = true)
        repository.save(retaliation.session)
        return snapshot(retaliation.session, retaliation.active)
    }

    private fun flee(
        session: GameSession,
        active: ActiveMonsterEncounter,
        monster: MonsterDefinition,
    ): RandomEncounterSnapshot {
        if (random.nextDouble() < monster.fleeChance) {
            val escaped = active.copy(
                log = active.log.append(
                    EncounterLogEntry("Você rompe o cerco e desaparece pela trilha.", EncounterLogTone.SUCCESS),
                ),
                outcome = EncounterOutcome.FLED,
            )
            val completed = session.copy(
                activeMonsterEncounter = null,
                encounterCooldownUntilEpochMillis = nextCooldown(),
            )
            repository.save(completed)
            return snapshot(completed, escaped)
        }

        val failed = active.copy(
            log = active.log.append(
                EncounterLogEntry("A criatura fecha sua rota de fuga.", EncounterLogTone.WARNING),
            ),
        )
        val retaliation = monsterAttacks(session, failed, monster, defending = false)
        repository.save(retaliation.session)
        return snapshot(retaliation.session, retaliation.active)
    }

    private fun monsterAttacks(
        session: GameSession,
        active: ActiveMonsterEncounter,
        monster: MonsterDefinition,
        defending: Boolean,
    ): MonsterAttackTurn {
        val player = requireNotNull(session.player)
        val playerAttributes = equipmentCatalog.effectiveAttributes(player.attributes, session.playerEquipment)
        val rolled = rpgEngine.resolveAttack(
            attacker = monster.attributes,
            defender = playerAttributes,
            defenderLife = player.life,
        )
        val attack = if (defending && !rolled.dodged) {
            val reducedDamage = rolled.damage / 2
            rolled.copy(
                damage = reducedDamage,
                remainingLife = Life((player.life.value - reducedDamage).coerceAtLeast(0)),
            )
        } else {
            rolled
        }
        val combatLog = when {
            attack.dodged -> EncounterLogEntry("Você esquivou das presas do ${monster.name.lowercase()}.", EncounterLogTone.SUCCESS)
            defending -> EncounterLogEntry(
                "Sua guarda conteve parte do ataque: ${attack.damage} de dano.",
                EncounterLogTone.DAMAGE,
            )
            else -> EncounterLogEntry("${monster.name} causou ${attack.damage} de dano.", EncounterLogTone.DAMAGE)
        }
        var nextActive = active.copy(log = active.log.append(combatLog))
        val playerDied = attack.remainingLife.value <= 0
        if (playerDied) {
            nextActive = nextActive.copy(
                log = nextActive.log.append(
                    EncounterLogEntry("Sua jornada termina sob as sombras de ${active.region.title}.", EncounterLogTone.WARNING),
                ),
                outcome = EncounterOutcome.DEFEAT,
            )
        }
        val updated = session.copy(
            player = player.copy(life = attack.remainingLife),
            activeMonsterEncounter = nextActive.takeUnless { playerDied },
            lifecycle = if (playerDied) SessionLifecycle.ENDED else session.lifecycle,
            encounterCooldownUntilEpochMillis = if (playerDied) nextCooldown() else session.encounterCooldownUntilEpochMillis,
        )
        return MonsterAttackTurn(updated, nextActive, playerDied)
    }

    private fun snapshot(
        session: GameSession,
        active: ActiveMonsterEncounter,
    ): RandomEncounterSnapshot {
        val player = requireNotNull(session.player)
        return RandomEncounterSnapshot(
            monster = monsterCatalog.find(active.monsterId),
            region = active.region,
            monsterLife = active.monsterLife,
            monsterMaxLife = active.monsterMaxLife,
            playerLife = player.life,
            playerMaxLife = player.maxLife,
            playerName = player.name,
            playerAvatar = player.avatar.imagePath,
            log = active.log,
            outcome = active.outcome,
            experienceGained = active.experienceGained,
            levelsGained = active.levelsGained,
            loot = active.loot,
        )
    }

    private fun rollLoot(monster: MonsterDefinition): List<MonsterLootDrop> =
        monster.lootTable.mapNotNull { entry ->
            if (random.nextDouble() >= entry.dropChance) return@mapNotNull null
            val quantity = if (entry.minQuantity == entry.maxQuantity) {
                entry.minQuantity
            } else {
                random.nextInt(entry.minQuantity, entry.maxQuantity + 1)
            }
            MonsterLootDrop(entry.kind, entry.itemId, quantity)
        }

    private fun grantLoot(session: GameSession, drops: List<MonsterLootDrop>): GameSession =
        drops.fold(session) { current, drop ->
            when (drop.kind) {
                MonsterLootKind.ITEM -> {
                    val itemId = ItemId(drop.itemId)
                    itemCatalog.find(itemId)
                    current.copy(
                        playerItems = current.playerItems +
                            (itemId to ((current.playerItems[itemId] ?: 0) + drop.quantity)),
                    )
                }
                MonsterLootKind.EQUIPMENT -> {
                    val equipmentId = EquipmentId(drop.itemId)
                    equipmentCatalog.find(equipmentId)
                    current.copy(
                        playerInventory = current.playerInventory + List(drop.quantity) { equipmentId },
                    )
                }
            }
        }

    private fun nextCooldown(): Long =
        clock.nowEpochMillis() + random.nextInt(COOLDOWN_MIN_MILLIS, COOLDOWN_MAX_EXCLUSIVE_MILLIS)

    private fun findSession(sessionId: SessionId): GameSession =
        repository.findById(sessionId) ?: error("Session not found: ${sessionId.value}.")

    private fun List<EncounterLogEntry>.append(entry: EncounterLogEntry): List<EncounterLogEntry> =
        (this + entry).takeLast(LOG_LIMIT)

    private data class MonsterAttackTurn(
        val session: GameSession,
        val active: ActiveMonsterEncounter,
        val playerDied: Boolean,
    )
}
