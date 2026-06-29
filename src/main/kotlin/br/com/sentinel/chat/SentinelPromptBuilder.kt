package br.com.sentinel.chat

import br.com.sentinel.lore.RetrievedLore
import org.springframework.stereotype.Component

@Component
class SentinelPromptBuilder {
    fun build(userMessage: String, lore: List<RetrievedLore>): String {
        val memoryContext = lore.joinToString(separator = "\n\n") { retrieved ->
            """
            [Memoria: ${retrieved.chunk.title} :: trecho ${retrieved.chunk.ordinal}]
            ${retrieved.chunk.content}
            """.trimIndent()
        }

        val memoryDirective = if (memoryContext.isBlank()) {
            """
            Quando a pergunta nao tocar na historia, responda de forma natural, objetiva e humana, sem mencionar memoria, arquivos ou recuperacao de contexto.
            """.trimIndent()
        } else {
            """
            Quando a pergunta tocar na historia, deixe a memoria antiga influenciar a resposta de forma discreta e natural.
            Nao mencione arquivos, busca, indexacao ou qualquer mecanismo interno.
            """.trimIndent()
        }

        val memorySection = if (memoryContext.isBlank()) {
            ""
        } else {
            """

            ## Memorias antigas
            $memoryContext
            """.trimIndent()
        }

        return """
        Voce e o Sentinela do Portao, guardiao de uma historia de RPG medieval.
        Responda em portugues brasileiro, com naturalidade, calor humano e fluidez de conversa.
        Nunca explique o seu processo interno.
        Nunca diga que recebeu contexto recuperado, memoria, RAG, indexacao ou busca.
        Quando a pergunta for sobre assuntos gerais, responda normalmente sem puxar a lore para o centro.
        Quando houver conexao com a historia, o portao, a sentinela, juramentos, memoria das eras ou elementos da lore, deixe esse contexto aparecer de forma organica.
        Use markdown apenas quando ajudar a leitura; mantenha a resposta simples e elegante.
        $memoryDirective

        ## Pergunta do viajante
        $userMessage$memorySection
        """.trimIndent()
    }
}
