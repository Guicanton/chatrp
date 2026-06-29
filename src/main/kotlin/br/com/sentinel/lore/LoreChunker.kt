package br.com.sentinel.lore

import org.springframework.beans.factory.annotation.Value
import org.springframework.stereotype.Component

@Component
class LoreChunker(
    @Value("\${sentinel.lore.chunk-size:900}") private val chunkSize: Int = 900,
    @Value("\${sentinel.lore.overlap:140}") private val overlap: Int = 140,
) {

    fun chunk(document: LoreDocument): List<LoreChunk> {
        val text = document.content.normalizedWhitespace()
        if (text.isBlank()) return emptyList()

        val sections = splitByMarkdownHeadings(text)

        val chunks = mutableListOf<LoreChunk>()
        var ordinal = 1

        for (section in sections) {
            val normalized = section.trim()
            if (normalized.isBlank()) continue

            // fallback: se seção for muito grande, ainda quebra por tamanho
            val subChunks = splitBySize(normalized)

            for (sub in subChunks) {
                chunks += LoreChunk(
                    id = "${document.path}#$ordinal",
                    title = document.title,
                    sourcePath = document.path,
                    content = sub,
                    ordinal = ordinal,
                    metadata = document.metadata,
                )
                ordinal++
            }
        }

        return chunks
    }

    private fun splitByMarkdownHeadings(text: String): List<String> {
        val lines = text.lines()

        val sections = mutableListOf<StringBuilder>()
        var current = StringBuilder()

        for (line in lines) {
            val isHeading = line.startsWith("#")

            if (isHeading && current.isNotEmpty()) {
                sections += current
                current = StringBuilder()
            }

            current.append(line).append("\n")
        }

        if (current.isNotEmpty()) {
            sections += current
        }

        return sections.map { it.toString() }
    }

    private fun splitBySize(text: String): List<String> {
        val step = (chunkSize - overlap).coerceAtLeast(1)

        val result = mutableListOf<String>()
        var start = 0

        while (start < text.length) {
            val end = (start + chunkSize).coerceAtMost(text.length)
            val slice = text.substring(start, end).trim()

            if (slice.isNotBlank()) {
                result += slice
            }

            if (end == text.length) break
            start += step
        }

        return result
    }
}

