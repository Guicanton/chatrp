package br.com.sentinel.lore

import com.fasterxml.jackson.annotation.JsonIgnoreProperties
import com.fasterxml.jackson.module.kotlin.jacksonObjectMapper
import com.fasterxml.jackson.module.kotlin.readValue
import org.springframework.stereotype.Component
import java.nio.file.Path

@Component
class GeneratedLoreIndex {
    private val mapper = jacksonObjectMapper()

    fun load(resourcePath: String = "/generated/lore-index.json"): List<LoreChunk> {
        val stream = javaClass.getResourceAsStream(resourcePath) ?: return emptyList()
        return stream.use { decode(it.bufferedReader().readText()) }
    }

    fun decode(json: String): List<LoreChunk> =
        mapper.readValue<GeneratedLoreIndexFile>(json).chunks.map { it.toDomain() }
}

data class GeneratedLoreIndexFile(
    val chunks: List<GeneratedLoreChunk>,
)

@JsonIgnoreProperties(ignoreUnknown = true)
data class GeneratedLoreChunk(
    val id: String,
    val title: String,
    val sourcePath: String,
    val content: String,
    val ordinal: Int,
    val metadata: LoreMetadata,
) {
    fun toDomain(): LoreChunk =
        LoreChunk(
            id = id,
            title = title,
            sourcePath = Path.of(sourcePath),
            content = content,
            ordinal = ordinal,
            metadata = metadata,
        )
}
