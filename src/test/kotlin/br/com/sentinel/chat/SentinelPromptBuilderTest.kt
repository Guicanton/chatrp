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
    fun `keeps rag answers concise unless the user asks for depth`() {
        val builder = SentinelPromptBuilder()

        val prompt = builder.build("Como funciona seu RAG?", emptyList())

        assertContains(prompt, "Se a pergunta for sobre RAG, mantenha o tom singelo e pratico")
        assertContains(prompt, "Mantenha a resposta curta por padrao")
    }

    @Test
    fun `allows deeper answers only when the user asks for more detail`() {
        val builder = SentinelPromptBuilder()

        val prompt = builder.build("Explique com mais detalhe o que existe atras do portao", emptyList())

        assertContains(prompt, "Quando o usuario pedir mais detalhes")
        assertContains(prompt, "pode expandir a resposta com mais profundidade")
    }
}
