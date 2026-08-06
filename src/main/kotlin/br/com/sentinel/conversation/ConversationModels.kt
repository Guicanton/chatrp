package br.com.sentinel.conversation

import br.com.sentinel.game.equipment.EquipmentDefinition
import br.com.sentinel.game.equipment.EquipmentSlot
import br.com.sentinel.game.progression.PlayerProgressionSnapshot
import br.com.sentinel.game.theft.EquipmentTransferConfirmation
import br.com.sentinel.game.trade.MerchantTradeSummary

sealed class ConversationAction {
    data class Talk(val message: String) : ConversationAction()
    data class Attack(val flavor: String) : ConversationAction()
    data class Steal(val slot: EquipmentSlot, val approach: String = "", val confirmed: Boolean = false) : ConversationAction()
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

data class EquippedItemContext(
    val id: String,
    val slot: EquipmentSlot,
    val name: String,
    val category: String,
    val rarity: String,
    val attackBonus: Int,
    val defenseBonus: Int,
    val description: String,
    val loreRef: String?,
)

data class CombatSummary(
    val damageDealt: Int,
    val damageTaken: Int,
    val playerLife: Int,
    val npcLife: Int,
    val experienceGained: Int = 0,
    val levelsGained: Int = 0,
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
    val equipmentConfirmation: EquipmentTransferConfirmation? = null,
    val playerProgression: PlayerProgressionSnapshot? = null,
    val merchantTrade: MerchantTradeSummary? = null,
)

data class TheftSummary(
    val success: Boolean,
    val slot: EquipmentSlot,
    val stolenItem: EquipmentDefinition?,
    val damageTaken: Int,
    val playerLife: Int,
    val playerDied: Boolean,
)
