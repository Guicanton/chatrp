package br.com.sentinel.lore

class FrontMatterParser {
    fun parse(text: String): ParsedLoreDocument {
        val normalized = text.replace("\r\n", "\n").replace('\r', '\n').trim()
        require(normalized.startsWith("---\n")) { "Lore document must start with front matter." }

        val end = normalized.indexOf("\n---", startIndex = 4)
        require(end > 0) { "Lore document front matter must be closed." }

        val metadataText = normalized.substring(4, end).trim()
        val body = normalized.substring(end + 4).trim()
        val values = mutableMapOf<String, String>()
        val tags = mutableListOf<String>()
        var readingTags = false

        for (line in metadataText.lines()) {
            val trimmed = line.trim()
            if (trimmed.isBlank()) continue

            if (trimmed == "tags:") {
                readingTags = true
                continue
            }

            if (readingTags && trimmed.startsWith("- ")) {
                tags += trimmed.removePrefix("- ").trim()
                continue
            }

            readingTags = false
            val parts = trimmed.split(":", limit = 2)
            if (parts.size == 2) {
                values[parts[0].trim()] = parts[1].trim()
            }
        }

        return ParsedLoreDocument(
            metadata = LoreMetadata(
                type = values.getValue("type"),
                id = values.getValue("id"),
                title = values.getValue("title"),
                npcId = values["npcId"]?.ifBlank { null },
                visibility = values["visibility"] ?: "public",
                minTrust = values["minTrust"]?.toInt() ?: 0,
                tags = tags,
            ),
            body = body,
        )
    }
}
