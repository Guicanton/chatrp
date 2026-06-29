package br.com.sentinel.chat

data class ChatRequest(
    val message: String,
)

data class ChatResponse(
    val answer: String,
)

data class ChatMessage(
    val role: ChatRole,
    val content: String,
)

enum class ChatRole {
    USER,
    SENTINEL,
}

