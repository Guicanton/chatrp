package br.com.sentinel.web

data class CreateSessionRequest(
    val name: String,
    val attack: Int,
    val defense: Int,
    val agility: Int,
    val wisdom: Int,
)

data class CreateSessionResponse(
    val sessionId: String,
)

data class ConversationRequest(
    val message: String,
)

data class AttackRequest(
    val flavor: String,
)

data class StealRequest(
    val slot: String,
)

data class CombatSummaryResponse(
    val damageDealt: Int,
    val damageTaken: Int,
    val playerLife: Int,
    val npcLife: Int,
    val playerAttackDodged: Boolean,
    val npcCounterattackDodged: Boolean,
    val npcDied: Boolean,
    val playerDied: Boolean,
)

data class ConversationResponse(
    val answer: String,
    val sessionEnded: Boolean,
    val combatSummary: CombatSummaryResponse? = null,
    val theftSummary: TheftSummaryResponse? = null,
    val equipment: EquipmentStateResponse? = null,
)

data class ConversationHistoryMessageResponse(
    val role: String,
    val content: String,
)

data class ConversationHistoryResponse(
    val messages: List<ConversationHistoryMessageResponse>,
)

data class EquipmentItemResponse(
    val id: String,
    val name: String,
    val slot: String,
    val category: String,
    val rarity: String,
    val description: String,
    val attackBonus: Int? = null,
    val defenseBonus: Int? = null,
)

data class EquipmentSlotResponse(
    val slot: String,
    val item: EquipmentItemResponse?,
)

data class PlayerStatusResponse(
    val life: Int,
    val attack: Int,
    val defense: Int,
    val agility: Int,
    val wisdom: Int,
)

data class EquipmentStateResponse(
    val npc: List<EquipmentSlotResponse>,
    val player: List<EquipmentSlotResponse>,
    val playerStatus: PlayerStatusResponse,
    val npcAttention: Int,
)

data class TheftSummaryResponse(
    val success: Boolean,
    val slot: String,
    val stolenItem: EquipmentItemResponse?,
    val damageTaken: Int,
    val playerLife: Int,
    val playerDied: Boolean,
)
