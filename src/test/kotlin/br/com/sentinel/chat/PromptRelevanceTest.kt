package br.com.sentinel.chat

import br.com.sentinel.ai.ChatGateway
import br.com.sentinel.lore.InMemoryLoreStore
import br.com.sentinel.lore.LoreChunk
import kotlin.io.path.Path
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertTrue

class PromptRelevanceTest {
    @Test
    fun `does not inject lore for unrelated questions`() {
        val store = InMemoryLoreStore(maxChunks = 5)
        store.replaceWith(
            listOf(
                LoreChunk(
                    id = "gate.md#1",
                    title = "Gate",
                    sourcePath = Path("gate.md"),
                    content = "sentinela protege portao antigo",
                    ordinal = 1,
                ),
            ),
        )
        val gateway = RecordingGateway("Tudo certo.")
        val service = SentinelChatService(store, SentinelPromptBuilder(), gateway)

        service.ask("Me ajuda a escolher um editor de texto?")

        assertTrue(!gateway.lastPrompt.contains("Memorias antigas"))
        assertTrue(!gateway.lastPrompt.contains("sentinela protege portao antigo"))
    }

    @Test
    fun `uses lore naturally when question mentions the gate`() {
        val store = InMemoryLoreStore(maxChunks = 5)
        store.replaceWith(
            listOf(
                LoreChunk(
                    id = "gate.md#1",
                    title = "Gate",
                    sourcePath = Path("gate.md"),
                    content = "o sentinela aprecia o silencio e protege o portao",
                    ordinal = 1,
                ),
            ),
        )
        val gateway = RecordingGateway("Eu gosto do meu dever.")
        val service = SentinelChatService(store, SentinelPromptBuilder(), gateway)

        service.ask("Mas voce gosta de defender o portao?")

        assertContains(gateway.lastPrompt, "Memorias antigas")
        assertContains(gateway.lastPrompt, "Mas voce gosta de defender o portao?")
    }

    private class RecordingGateway(private val answer: String) : ChatGateway {
        lateinit var lastPrompt: String

        override fun generate(prompt: String): String {
            lastPrompt = prompt
            return answer
        }
    }
}
