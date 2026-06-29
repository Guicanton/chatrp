package br.com.sentinel.lore

import org.springframework.beans.factory.annotation.Value
import org.springframework.stereotype.Component
import java.util.concurrent.atomic.AtomicReference

@Component
class InMemoryLoreStore(
    @Value("\${sentinel.lore.max-chunks:5}") private val maxChunks: Int,
) {
    private val chunks = AtomicReference<List<LoreChunk>>(emptyList())

    fun replaceWith(nextChunks: List<LoreChunk>) {
        chunks.set(nextChunks)
    }

    fun snapshot(): LoreIndexSnapshot {
        val current = chunks.get()
        return LoreIndexSnapshot(
            chunks = current.size,
            sources = current.map { it.sourcePath }.distinct().size,
        )
    }

    fun retrieve(query: String): List<RetrievedLore> {
        val queryTokens = query.searchTokens()
        if (queryTokens.isEmpty()) return emptyList()

        return chunks.get()
            .mapNotNull { chunk ->
                val score = chunk.content.searchTokens().count { it in queryTokens }
                if (score > 0) RetrievedLore(chunk, score) else null
            }
            .sortedWith(compareByDescending<RetrievedLore> { it.score }.thenBy { it.chunk.sourcePath.toString() })
            .take(maxChunks)
    }
}

