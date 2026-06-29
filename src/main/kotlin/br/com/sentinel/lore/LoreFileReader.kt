package br.com.sentinel.lore

import org.springframework.stereotype.Component
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.exists
import kotlin.io.path.isRegularFile
import kotlin.io.path.readText

@Component
class LoreFileReader {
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
                    LoreDocument(
                        title = path.toLoreTitle(),
                        path = directory.relativize(path),
                        content = path.readText().normalizedWhitespace(),
                    )
                }
                .filter { it.content.isNotBlank() }
                .toList()
        }
    }
}

