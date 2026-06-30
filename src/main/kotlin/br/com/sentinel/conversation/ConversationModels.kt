package br.com.sentinel.conversation

sealed class ConversationAction {
    data class Talk(val message: String) : ConversationAction()
    data class Attack(val flavor: String) : ConversationAction()
}

enum class PlayerIntent {
    TALK,
    ATTACK,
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
)
