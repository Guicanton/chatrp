package br.com.sentinel.lore

import org.springframework.stereotype.Component
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.extension
import kotlin.io.path.exists
import kotlin.io.path.isRegularFile
import kotlin.io.path.readText

@Component
class LoreFileReader(
    private val frontMatterParser: FrontMatterParser = FrontMatterParser(),
) {
    fun readFrom(directory: Path): List<LoreDocument> {
        if (!directory.exists()) {
            Files.createDirectories(directory)
            return emptyList()
        }

        return Files.walk(directory).use { paths ->
            paths
                .filter { it.isRegularFile() && it.isSupportedLoreFile() }
                .sorted()
                .map { path ->
                    val content = path.readText()
                    val parsed = if (path.extension.lowercase() == "md" && content.normalizedWhitespace().startsWith("---\n")) {
                        frontMatterParser.parse(content)
                    } else {
                        null
                    }
                    LoreDocument(
                        title = parsed?.metadata?.title ?: path.toLoreTitle(),
                        path = directory.relativize(path),
                        content = (parsed?.body ?: content).normalizedWhitespace(),
                        metadata = parsed?.metadata ?: LoreMetadata(
                            type = "lore",
                            id = directory.relativize(path).toString(),
                            title = path.toLoreTitle(),
                            npcId = null,
                            visibility = "public",
                            minTrust = 0,
                            tags = emptyList(),
                        ),
                    )
                }
                .filter { it.content.isNotBlank() }
                .toList()
        }
    }
}

