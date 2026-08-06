package br.com.sentinel.conversation

import br.com.sentinel.ai.ChatGateway
import br.com.sentinel.game.equipment.EquipmentCatalog
import br.com.sentinel.game.loot.LootBreakageEngine
import br.com.sentinel.game.equipment.EquipmentDefinition
import br.com.sentinel.game.equipment.EquipmentLoadout
import br.com.sentinel.game.equipment.EquipmentSlot
import br.com.sentinel.game.progression.PlayerProgressionService
import br.com.sentinel.game.progression.ProgressionGrantResult
import br.com.sentinel.game.rpg.CombatResult
import br.com.sentinel.game.rpg.RpgEngine
import br.com.sentinel.game.session.GameSession
import br.com.sentinel.game.session.GameSessionRepository
import br.com.sentinel.game.session.MemoryMessage
import br.com.sentinel.game.session.NpcId
import br.com.sentinel.game.session.NpcStatus
import br.com.sentinel.game.session.SessionId
import br.com.sentinel.game.session.SessionLifecycle
import br.com.sentinel.game.session.WorldFlag
import br.com.sentinel.game.theft.TheftEngine
import br.com.sentinel.game.theft.TheftResult
import br.com.sentinel.game.trade.MerchantTradeEngine
import br.com.sentinel.game.trade.toSummary
import br.com.sentinel.game.world.WorldStateEngine
import br.com.sentinel.lore.InMemoryLoreStore
import br.com.sentinel.lore.RetrievedLore
import br.com.sentinel.lore.LoreVisibilityFilter
import br.com.sentinel.npc.NpcCatalog
import br.com.sentinel.npc.NpcDefinition
import br.com.sentinel.npc.NpcKind
import org.springframework.stereotype.Service

@Service
class ConversationEngine(
    private val repository: GameSessionRepository,
    private val npcCatalog: NpcCatalog,
    private val loreStore: InMemoryLoreStore,
    private val loreVisibilityFilter: LoreVisibilityFilter = LoreVisibilityFilter(),
    private val planner: ConversationPlanner,
    private val promptBuilder: ConversationPromptBuilder,
    private val rpgEngine: RpgEngine = RpgEngine(),
    private val theftEngine: TheftEngine = TheftEngine(),
    private val equipmentCatalog: EquipmentCatalog = EquipmentCatalog(),
    private val worldStateEngine: WorldStateEngine = WorldStateEngine(),
    private val progressionService: PlayerProgressionService = PlayerProgressionService(),
    private val lootBreakageEngine: LootBreakageEngine = LootBreakageEngine(),
    private val merchantTradeEngine: MerchantTradeEngine = MerchantTradeEngine(equipmentCatalog),
    private val gateway: ChatGateway,
) {
    fun handle(sessionId: SessionId, npcId: NpcId, action: ConversationAction): ConversationResult {
        val session = repository.findById(sessionId) ?: error("Session not found: ${sessionId.value}.")
        require(session.player != null) { "A player character is required before conversation." }
        val npcState = session.npcs[npcId] ?: error("Unknown NPC: ${npcId.value}.")

        val npc = npcCatalog.find(npcId)
        check(npc.kind != NpcKind.MONSTER || session.hasResolvedMonsterEncounter(npcId)) {
            "Monster opening attack must resolve before player actions."
        }
        val plan = planner.plan(action)
        if (npcState.status == NpcStatus.DEAD && plan.intent != PlayerIntent.STEAL) {
            return ConversationResult(
                answer = "*${npc.name} jaz sem vida. Nenhuma palavra ou golpe encontra resposta agora; resta apenas recolher o que ficou para tras.*",
                sessionEnded = session.lifecycle == SessionLifecycle.ENDED,
            )
        }
        if (action is ConversationAction.Talk && npc.kind == NpcKind.MERCHANT) {
            merchantTradeEngine.resolveReply(session, npc, action.message)?.let { trade ->
                val updated = trade.updatedSession
                    .append(npcId, "player", action.message)
                    .append(npcId, npc.name, trade.message)
                repository.save(updated)
                return ConversationResult(
                    answer = trade.message,
                    sessionEnded = updated.lifecycle == SessionLifecycle.ENDED,
                    merchantTrade = trade.copy(updatedSession = updated).toSummary(),
                )
            }
        }

        return when (plan.intent) {
            PlayerIntent.TALK -> handleTalk(session, npcId, npc, plan.text)
            PlayerIntent.ATTACK -> handleAttack(session, npcId, npc, plan.text)
            PlayerIntent.STEAL -> handleSteal(session, npcId, npc, action as ConversationAction.Steal)
        }
    }

    fun beginMonsterEncounter(sessionId: SessionId, npcId: NpcId): ConversationResult? {
        val session = repository.findById(sessionId) ?: error("Session not found: ${sessionId.value}.")
        val npc = npcCatalog.find(npcId)
        val npcState = session.npcs[npcId] ?: error("Unknown NPC: ${npcId.value}.")
        if (npc.kind != NpcKind.MONSTER || npcState.status == NpcStatus.DEAD || session.hasResolvedMonsterEncounter(npcId)) {
            return null
        }

        val player = requireNotNull(session.player)
        val attack = rpgEngine.npcAttacks(
            player = player,
            npcAttributes = equipmentCatalog.effectiveAttributes(npcState.attributes, session.npcEquipment[npcId] ?: EquipmentLoadout()),
            playerAttributes = equipmentCatalog.effectiveAttributes(player.attributes, session.playerEquipment),
        )
        val afterAttack = session.copy(player = attack.updatedPlayer)
            .let { if (attack.playerDied) worldStateEngine.endTimeline(it) else it }
        val answer = generateAnswer(promptBuilder.buildMonsterOpeningPrompt(afterAttack, npc, attack.attack), npc.name, player.name, emptyList())
        val updated = afterAttack
            .append(npcId, npc.name, answer)
            .let { it.copy(worldFlags = it.worldFlags + monsterEncounterResolvedFlag(npcId)) }
        repository.save(updated)

        return ConversationResult(
            answer = answer,
            sessionEnded = updated.lifecycle == SessionLifecycle.ENDED,
            combatSummary = attack.toCombatSummary(npcState.life.value),
        )
    }

    private fun GameSession.hasResolvedMonsterEncounter(npcId: NpcId): Boolean =
        monsterEncounterResolvedFlag(npcId) in worldFlags || memories[npcId]?.messages?.isNotEmpty() == true

    private fun monsterEncounterResolvedFlag(npcId: NpcId): WorldFlag =
        WorldFlag("monster-encounter-resolved:${npcId.value}")

    private fun handleTalk(
        session: GameSession,
        npcId: NpcId,
        npc: br.com.sentinel.npc.NpcDefinition,
        message: String,
    ): ConversationResult {
        require(message.isNotBlank()) { "Conversation message cannot be blank." }

        val player = requireNotNull(session.player)
        val equippedItems = equippedItemsFor(session, npcId)
        val mentionedEquippedItems = equippedItems.filter { it.isMentionedIn(message) }
        val lore = retrieveLore(message, equippedItems)
            .map { it.chunk }
            .filter { loreVisibilityFilter.isVisible(it, session, npcId) }

        if (npc.kind == NpcKind.MONSTER) {
            return handleMonsterTalk(session, npcId, npc, message, lore, mentionedEquippedItems)
        }

        val prompt = promptBuilder.buildTalkPrompt(session, npc, message, lore, mentionedEquippedItems)
        val answer = generateAnswer(prompt, npc.name, player.name, session.previousNpcAnswers(npcId))
        val updated = session
            .append(npcId, "player", message)
            .append(npcId, npc.name, answer)
            .let { worldStateEngine.reduceNpcAttention(it, npcId) }
            .let { worldStateEngine.changeTrust(it, npcId, 1) }

        repository.save(updated)
        return ConversationResult(answer = answer, sessionEnded = updated.lifecycle == SessionLifecycle.ENDED)
    }

    private fun handleMonsterTalk(
        session: GameSession,
        npcId: NpcId,
        npc: NpcDefinition,
        message: String,
        lore: List<br.com.sentinel.lore.LoreChunk>,
        equippedItems: List<EquippedItemContext>,
    ): ConversationResult {
        val player = requireNotNull(session.player)
        val npcState = session.npcs.getValue(npcId)
        val attack = rpgEngine.npcAttacks(
            player = player,
            npcAttributes = equipmentCatalog.effectiveAttributes(npcState.attributes, session.npcEquipment[npcId] ?: EquipmentLoadout()),
            playerAttributes = equipmentCatalog.effectiveAttributes(player.attributes, session.playerEquipment),
        )
        val afterAttack = session.copy(player = attack.updatedPlayer)
            .let { if (attack.playerDied) worldStateEngine.endTimeline(it) else it }
        val answer = generateAnswer(
            promptBuilder.buildMonsterTalkPrompt(afterAttack, npc, message, lore, equippedItems, attack.attack),
            npc.name,
            player.name,
            session.previousNpcAnswers(npcId),
        )
        val updated = afterAttack.append(npcId, "player", message).append(npcId, npc.name, answer)
        repository.save(updated)
        return ConversationResult(
            answer = answer,
            sessionEnded = updated.lifecycle == SessionLifecycle.ENDED,
            combatSummary = attack.toCombatSummary(npcState.life.value),
        )
    }

    private fun handleAttack(
        session: GameSession,
        npcId: NpcId,
        npc: br.com.sentinel.npc.NpcDefinition,
        flavor: String,
    ): ConversationResult {
        require(flavor.isNotBlank()) { "Attack flavor cannot be blank." }

        val player = requireNotNull(session.player)
        val npcState = session.npcs.getValue(npcId)
        val combat = rpgEngine.playerAttacks(
            player = player,
            npc = npcState,
            flavor = flavor,
            playerAttributes = equipmentCatalog.effectiveAttributes(player.attributes, session.playerEquipment),
            npcAttributes = equipmentCatalog.effectiveAttributes(
                npcState.attributes,
                session.npcEquipment[npcId] ?: EquipmentLoadout(),
            ),
        )
        val sessionAfterCombat = session.copy(
            player = combat.updatedPlayer,
            npcs = session.npcs + (npcId to combat.updatedNpc),
        )
        val sessionAfterLootBreakage = if (combat.npcDied) {
            lootBreakageEngine.applyToDefeatedNpc(sessionAfterCombat, npcId)
                .let { merchantTradeEngine.clearPendingOfferFor(it, npcId) }
        } else {
            sessionAfterCombat
        }
        val progressionGrant = progressionService.grantExperienceForNpcDeath(
            session = sessionAfterLootBreakage,
            experienceReward = npc.experienceReward,
            npcDied = combat.npcDied,
        )
        val sessionAfterProgression = progressionGrant.updatedSession
            .let { worldStateEngine.changeTrust(it, npcId, -5) }
            .let { if (combat.playerDied) worldStateEngine.endTimeline(it) else it }

        val prompt = promptBuilder.buildCombatPrompt(sessionAfterProgression, npc, flavor, combat)
        val answer = generateAnswer(prompt, npc.name, player.name, session.previousNpcAnswers(npcId))
        val updated = sessionAfterProgression
            .append(npcId, "player", flavor)
            .append(npcId, npc.name, answer)

        repository.save(updated)
        return ConversationResult(
            answer = answer,
            sessionEnded = updated.lifecycle == SessionLifecycle.ENDED,
            combatSummary = combat.toSummary(progressionGrant),
            playerProgression = progressionService.snapshot(updated.progression),
        )
    }

    private fun handleSteal(
        session: GameSession,
        npcId: NpcId,
        npc: br.com.sentinel.npc.NpcDefinition,
        action: ConversationAction.Steal,
    ): ConversationResult {
        val theft = theftEngine.attemptSteal(session, npcId, action.slot, action.confirmed)
        if (theft.confirmation != null) {
            return ConversationResult(
                answer = "",
                sessionEnded = false,
                equipmentConfirmation = theft.confirmation,
            )
        }

        val sessionAfterTheft = theft.updatedSession.let {
            if (theft.playerDied) worldStateEngine.endTimeline(it) else it
        }

        val prompt = promptBuilder.buildTheftPrompt(sessionAfterTheft, npc, theft, action.approach)
        val player = requireNotNull(session.player)
        val answer = generateAnswer(prompt, npc.name, player.name, session.previousNpcAnswers(npcId))
        val updated = sessionAfterTheft
            .append(npcId, "player", "Saque: ${action.slot}")
            .append(npcId, npc.name, answer)

        repository.save(updated)
        return ConversationResult(
            answer = answer,
            sessionEnded = updated.lifecycle == SessionLifecycle.ENDED,
            theftSummary = theft.toSummary(),
        )
    }

    private fun GameSession.append(npcId: NpcId, speaker: String, content: String): GameSession =
        worldStateEngine.appendMemory(this, npcId, MemoryMessage(speaker, content))

    private fun equippedItemsFor(session: GameSession, npcId: NpcId): List<EquippedItemContext> =
        session.npcEquipment[npcId]
            ?.entries()
            .orEmpty()
            .mapNotNull { (slot, itemId) -> equipmentCatalog.findOrNull(itemId)?.toContext(slot) }

    private fun EquipmentDefinition.toContext(slot: EquipmentSlot): EquippedItemContext =
        EquippedItemContext(
            id = id.value,
            slot = slot,
            name = name,
            category = category.name,
            rarity = rarity.name,
            attackBonus = attackBonus,
            defenseBonus = defenseBonus,
            description = description,
            loreRef = loreRef,
        )

    private fun retrieveLore(message: String, equippedItems: List<EquippedItemContext>): List<RetrievedLore> =
        (loreStore.retrieve(message) + retrieveMentionedEquipmentLore(message, equippedItems))
            .distinctBy { it.chunk.id }

    private fun retrieveMentionedEquipmentLore(
        message: String,
        equippedItems: List<EquippedItemContext>,
    ): List<RetrievedLore> =
        equippedItems
            .filter { it.isMentionedIn(message) }
            .flatMap { item -> item.loreQueries().flatMap(loreStore::retrieve) }

    private fun EquippedItemContext.isMentionedIn(message: String): Boolean {
        val normalizedMessage = message.normalizedForEquipment()
        return searchTerms().any { it.normalizedForEquipment() in normalizedMessage }
    }

    private fun EquippedItemContext.loreQueries(): List<String> =
        listOfNotNull(
            name,
            id.replace("_", " "),
            loreRef,
            loreRef?.substringAfterLast(".")?.replace("_", " "),
        ).distinct()

    private fun EquippedItemContext.searchTerms(): List<String> =
        (loreQueries() + slot.searchAliases() + category).distinct()

    private fun EquipmentSlot.searchAliases(): List<String> =
        when (this) {
            EquipmentSlot.HAND_WEAPON -> listOf("arma", "espada", "weapon")
            EquipmentSlot.SHIELD -> listOf("escudo", "shield")
            EquipmentSlot.ARMOR -> listOf("armadura", "armor")
            EquipmentSlot.LEGS -> listOf("calca", "perneiras", "legs")
            EquipmentSlot.HELMET -> listOf("capacete", "elmo", "helmet")
        }

    private fun String.normalizedForEquipment(): String =
        lowercase()
            .replace("_", " ")
            .replace("-", " ")

    private fun generateAnswer(
        prompt: String,
        npcName: String,
        playerName: String,
        previousNpcAnswers: List<String>,
    ): String =
        ConversationTextSanitizer.cleanNpcAnswer(gateway.generate(prompt), npcName, playerName, previousNpcAnswers)
            .ifBlank { "$npcName remains silent." }

    private fun GameSession.previousNpcAnswers(npcId: NpcId): List<String> =
        memories[npcId]
            ?.messages
            .orEmpty()
            .filterNot { it.speaker.equals("player", ignoreCase = true) }
            .map { it.content }

    private fun PlayerProgressionService.grantExperienceForNpcDeath(
        session: GameSession,
        experienceReward: Int,
        npcDied: Boolean,
    ): ProgressionGrantResult =
        if (npcDied) {
            grantExperience(session, experienceReward)
        } else {
            ProgressionGrantResult(session, experienceGained = 0, levelsGained = 0)
        }

    private fun CombatResult.toSummary(progressionGrant: ProgressionGrantResult): CombatSummary =
        CombatSummary(
            damageDealt = playerAttack.damage,
            damageTaken = npcCounterattack?.damage ?: 0,
            playerLife = updatedPlayer.life.value,
            npcLife = updatedNpc.life.value,
            experienceGained = progressionGrant.experienceGained,
            levelsGained = progressionGrant.levelsGained,
            playerAttackDodged = playerAttack.dodged,
            npcCounterattackDodged = npcCounterattack?.dodged ?: false,
            npcDied = npcDied,
            playerDied = playerDied,
        )

    private fun br.com.sentinel.game.rpg.NpcAttackResult.toCombatSummary(npcLife: Int): CombatSummary =
        CombatSummary(
            damageDealt = 0,
            damageTaken = attack.damage,
            playerLife = updatedPlayer.life.value,
            npcLife = npcLife,
            playerAttackDodged = false,
            npcCounterattackDodged = attack.dodged,
            npcDied = false,
            playerDied = playerDied,
        )

    private fun TheftResult.toSummary(): TheftSummary =
        TheftSummary(
            success = success,
            slot = slot,
            stolenItem = stolenItem,
            damageTaken = damageTaken,
            playerLife = playerLife,
            playerDied = playerDied,
        )
}
