package br.com.sentinel.lore

import com.fasterxml.jackson.module.kotlin.jacksonObjectMapper
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.createDirectories
import kotlin.io.path.extension
import kotlin.io.path.isRegularFile
import kotlin.io.path.readText
import kotlin.io.path.writeText

fun main(args: Array<String>) {
    val input = Path.of(args.getOrElse(0) { "lore" })
    val output = Path.of(args.getOrElse(1) { "build/generated-resources/lore/generated/lore-index.json" })
    val parser = FrontMatterParser()
    val chunker = LoreChunker()

    val chunks = Files.walk(input).use { paths ->
        paths
            .filter { it.isRegularFile() && it.extension.lowercase() == "md" }
            .sorted()
            .flatMap { path ->
                val parsed = parser.parse(path.readText())
                val document = LoreDocument(
                    title = parsed.metadata.title,
                    path = input.relativize(path),
                    content = parsed.body.normalizedWhitespace(),
                    metadata = parsed.metadata,
                )
                chunker.chunk(document).stream()
            }
            .map {
                GeneratedLoreChunk(
                    id = it.id,
                    title = it.title,
                    sourcePath = it.sourcePath.toString(),
                    content = it.content,
                    ordinal = it.ordinal,
                    metadata = it.metadata,
                )
            }
            .toList()
    }

    output.parent.createDirectories()
    output.writeText(jacksonObjectMapper().writeValueAsString(GeneratedLoreIndexFile(chunks)))
}
