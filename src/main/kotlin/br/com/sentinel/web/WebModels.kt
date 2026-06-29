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

data class ConversationResponse(
    val answer: String,
    val sessionEnded: Boolean,
)
