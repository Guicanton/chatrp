package br.com.sentinel.game.rpg

import br.com.sentinel.game.session.CharacterAttributes
import br.com.sentinel.game.session.Life
import br.com.sentinel.game.session.NpcState
import br.com.sentinel.game.session.NpcStatus
import br.com.sentinel.game.session.PlayerCharacter
import org.springframework.stereotype.Component
import kotlin.random.Random

@Component
class RpgEngine(private val diceRoller: DiceRoller = RandomDiceRoller()) {
    fun resolveAttack(
        attacker: CharacterAttributes,
        defender: CharacterAttributes,
        defenderLife: Life,
        flavor: String? = null,
    ): AttackResult {
        val attackPower = diceRoller.rollD20().also { roll ->
            require(roll in 1..20) { "D20 roll must be between 1 and 20." }
        } + attacker.attack
        val dodged = defender.agility > attackPower
        val damage = if (dodged) {
            0
        } else {
            (attackPower - defender.defense).coerceAtLeast(0)
        }
        val remainingLife = Life((defenderLife.value - damage).coerceAtLeast(0))

        return AttackResult(
            flavor = flavor?.trim()?.ifBlank { null },
            dodged = dodged,
            damage = damage,
            remainingLife = remainingLife,
        )
    }

    fun playerAttacks(
        player: PlayerCharacter,
        npc: NpcState,
        flavor: String,
        playerAttributes: CharacterAttributes = player.attributes,
        npcAttributes: CharacterAttributes = npc.attributes,
    ): CombatResult {
        require(npc.status == NpcStatus.ALIVE) { "Dead NPCs cannot be attacked." }

        val playerAttack = resolveAttack(
            attacker = playerAttributes,
            defender = npcAttributes,
            defenderLife = npc.life,
            flavor = flavor,
        )
        val npcAfterAttack = npc.copy(
            life = playerAttack.remainingLife,
            status = if (playerAttack.remainingLife.value <= 0) NpcStatus.DEAD else NpcStatus.ALIVE,
        )

        if (npcAfterAttack.status == NpcStatus.DEAD) {
            return CombatResult(
                playerAttack = playerAttack,
                npcCounterattack = null,
                updatedPlayer = player,
                updatedNpc = npcAfterAttack,
                npcDied = true,
                playerDied = false,
            )
        }

        val counterattack = resolveAttack(
            attacker = npcAttributes,
            defender = playerAttributes,
            defenderLife = player.life,
        )
        val updatedPlayer = player.copy(life = counterattack.remainingLife)

        return CombatResult(
            playerAttack = playerAttack,
            npcCounterattack = counterattack,
            updatedPlayer = updatedPlayer,
            updatedNpc = npcAfterAttack,
            npcDied = false,
            playerDied = updatedPlayer.life.value <= 0,
        )
    }

    fun npcAttacks(
        player: PlayerCharacter,
        npcAttributes: CharacterAttributes,
        playerAttributes: CharacterAttributes = player.attributes,
    ): NpcAttackResult {
        val attack = resolveAttack(npcAttributes, playerAttributes, player.life)
        val updatedPlayer = player.copy(life = attack.remainingLife)
        return NpcAttackResult(attack, updatedPlayer, updatedPlayer.life.value <= 0)
    }
}

fun interface DiceRoller {
    fun rollD20(): Int
}

@Component
class RandomDiceRoller : DiceRoller {
    override fun rollD20(): Int = Random.nextInt(from = 1, until = 21)
}
