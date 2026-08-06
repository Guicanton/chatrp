package br.com.sentinel.game.rpg

import br.com.sentinel.game.session.Life
import br.com.sentinel.game.session.NpcState
import br.com.sentinel.game.session.PlayerCharacter

data class AttackResult(
    val flavor: String?,
    val dodged: Boolean,
    val damage: Int,
    val remainingLife: Life,
)

data class CombatResult(
    val playerAttack: AttackResult,
    val npcCounterattack: AttackResult?,
    val updatedPlayer: PlayerCharacter,
    val updatedNpc: NpcState,
    val npcDied: Boolean,
    val playerDied: Boolean,
)

data class NpcAttackResult(
    val attack: AttackResult,
    val updatedPlayer: PlayerCharacter,
    val playerDied: Boolean,
)
