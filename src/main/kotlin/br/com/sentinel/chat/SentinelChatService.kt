package br.com.sentinel.chat

import br.com.sentinel.ai.ChatGateway
import br.com.sentinel.lore.InMemoryLoreStore
import org.springframework.stereotype.Service

@Service
class SentinelChatService(
    private val loreStore: InMemoryLoreStore,
    private val promptBuilder: SentinelPromptBuilder,
    private val gateway: ChatGateway,
) {
    private val history = mutableListOf<ChatMessage>()

    @Synchronized
    fun ask(message: String): ChatResponse {
        val cleanMessage = message.trim()
        require(cleanMessage.isNotBlank()) { "A mensagem nao pode ficar vazia." }

        val retrievedLore = retrieveLoreIfRelevant(cleanMessage)
        val prompt = promptBuilder.build(cleanMessage, retrievedLore)
        val answer = runCatching { gateway.generate(prompt).trim() }
            .getOrElse {
                "A chama do oraculo local se apagou por um instante. Verifique se o Ollama esta rodando em `http://localhost:11434` com o modelo `qwen2.5:3b`."
            }
            .ifBlank { "O Sentinela permaneceu em silencio. Tente reformular a pergunta." }

        history += ChatMessage(ChatRole.USER, cleanMessage)
        history += ChatMessage(ChatRole.SENTINEL, answer)

        return ChatResponse(answer)
    }

    @Synchronized
    fun history(): List<ChatMessage> = history.toList()

    private fun retrieveLoreIfRelevant(message: String): List<br.com.sentinel.lore.RetrievedLore> {
        val queryTokens = message.lowercase()
        val loreKeywords = listOf(
            "portao",
            "portão",
            "sentinela",
            "sentinel",
            "juramento",
            "memoria",
            "memória",
            "guardiao",
            "guardião",
            "vale",
            "lore",
            "eras",
        )

        val isLikelyLoreRelated = loreKeywords.any { it in queryTokens }
        if (!isLikelyLoreRelated) return emptyList()

        return loreStore.retrieve(message)
    }
}
