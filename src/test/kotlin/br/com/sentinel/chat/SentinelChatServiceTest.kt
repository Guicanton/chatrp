package br.com.sentinel.chat

import br.com.sentinel.ai.ChatGateway
import br.com.sentinel.lore.InMemoryLoreStore
import br.com.sentinel.lore.LoreChunk
import kotlin.io.path.Path
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals

class SentinelChatServiceTest {
    @Test
    fun `sends prompt enriched with retrieved lore to gateway`() {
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
        val gateway = RecordingGateway("O portao esta guardado.")
        val service = SentinelChatService(store, SentinelPromptBuilder(), gateway)

        val response = service.ask("Quem protege o portao?")

        assertEquals("O portao esta guardado.", response.answer)
        assertContains(gateway.lastPrompt, "sentinela protege portao antigo")
        assertEquals(2, service.history().size)
    }

    private class RecordingGateway(private val answer: String) : ChatGateway {
        lateinit var lastPrompt: String

        override fun generate(prompt: String): String {
            lastPrompt = prompt
            return answer
        }
    }
}

