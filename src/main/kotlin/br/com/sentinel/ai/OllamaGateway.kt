package br.com.sentinel.ai

import dev.langchain4j.model.ollama.OllamaChatModel
import org.springframework.beans.factory.annotation.Value
import org.springframework.stereotype.Component
import java.time.Duration

interface ChatGateway {
    fun generate(prompt: String): String
}

@Component
class OllamaGateway(
    @Value("\${sentinel.ollama.base-url}") private val baseUrl: String,
    @Value("\${sentinel.ollama.model}") private val model: String,
    @Value("\${sentinel.ollama.temperature:0.7}") private val temperature: Double,
    @Value("\${sentinel.ollama.timeout-seconds:90}") private val timeoutSeconds: Long,
) : ChatGateway {
    private val chatModel: OllamaChatModel by lazy {
        OllamaChatModel.builder()
            .baseUrl(baseUrl)
            .modelName(model)
            .think(false)
            .returnThinking(false)
            .temperature(temperature)
            .numPredict(128)
            .timeout(Duration.ofSeconds(timeoutSeconds))
            .build()
    }

    override fun generate(prompt: String): String = chatModel.chat(prompt)
}

