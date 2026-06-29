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

data class ConversationResult(
    val answer: String,
    val sessionEnded: Boolean,
)
