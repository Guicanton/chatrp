package br.com.sentinel.conversation

import br.com.sentinel.game.equipment.EquipmentDefinition
import br.com.sentinel.game.equipment.EquipmentSlot

sealed class ConversationAction {
    data class Talk(val message: String) : ConversationAction()
    data class Attack(val flavor: String) : ConversationAction()
    data class Steal(val slot: EquipmentSlot) : ConversationAction()
}

enum class PlayerIntent {
    TALK,
    ATTACK,
    STEAL,
}

data class ConversationPlan(
    val intent: PlayerIntent,
    val text: String,
)

data class CombatSummary(
    val damageDealt: Int,
    val damageTaken: Int,
    val playerLife: Int,
    val npcLife: Int,
    val playerAttackDodged: Boolean,
    val npcCounterattackDodged: Boolean,
    val npcDied: Boolean,
    val playerDied: Boolean,
)

data class ConversationResult(
    val answer: String,
    val sessionEnded: Boolean,
    val combatSummary: CombatSummary? = null,
    val theftSummary: TheftSummary? = null,
)

data class TheftSummary(
    val success: Boolean,
    val slot: EquipmentSlot,
    val stolenItem: EquipmentDefinition?,
    val damageTaken: Int,
    val playerLife: Int,
    val playerDied: Boolean,
)
