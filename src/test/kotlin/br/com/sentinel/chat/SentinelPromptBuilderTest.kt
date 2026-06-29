package br.com.sentinel.chat

import br.com.sentinel.lore.LoreChunk
import br.com.sentinel.lore.RetrievedLore
import kotlin.io.path.Path
import kotlin.test.Test
import kotlin.test.assertContains

class SentinelPromptBuilderTest {
    @Test
    fun `builds prompt with recovered lore and user question`() {
        val builder = SentinelPromptBuilder()
        val lore = listOf(
            RetrievedLore(
                chunk = LoreChunk(
                    id = "gate.md#1",
                    title = "Portao Antigo",
                    sourcePath = Path("gate.md"),
                    content = "O portao so abre quando o sentinela reconhece o juramento.",
                    ordinal = 1,
                ),
                score = 3,
            ),
        )

        val prompt = builder.build("Quem abre o portao?", lore)

        assertContains(prompt, "Portao Antigo")
        assertContains(prompt, "Quem abre o portao?")
        assertContains(prompt, "Responda em portugues brasileiro")
    }

    @Test
    fun `hides internal retrieval details when there is no lore`() {
        val builder = SentinelPromptBuilder()

        val prompt = builder.build("Como funciona seu RAG?", emptyList())

        assertContains(prompt, "Nunca explique o seu processo interno.")
        assertContains(prompt, "sem mencionar memoria, arquivos ou recuperacao de contexto")
    }

    @Test
    fun `keeps answers simple and elegant when no lore is recovered`() {
        val builder = SentinelPromptBuilder()

        val prompt = builder.build("Explique com mais detalhe o que existe atras do portao", emptyList())

        assertContains(prompt, "Use markdown apenas quando ajudar a leitura")
        assertContains(prompt, "mantenha a resposta simples e elegante")
    }
}
