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
)

data class ConversationHistoryMessageResponse(
    val role: String,
    val content: String,
)

data class ConversationHistoryResponse(
    val messages: List<ConversationHistoryMessageResponse>,
)
