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
        val lists = mutableMapOf<String, MutableList<String>>()
        var readingList: String? = null

        for (line in metadataText.lines()) {
            val trimmed = line.trim()
            if (trimmed.isBlank()) continue

            if (trimmed.endsWith(":")) {
                readingList = trimmed.removeSuffix(":")
                lists.getOrPut(readingList) { mutableListOf() }
                continue
            }

            if (readingList != null && trimmed.startsWith("- ")) {
                lists.getValue(readingList) += trimmed.removePrefix("- ").trim()
                continue
            }

            readingList = null
            val parts = trimmed.split(":", limit = 2)
            if (parts.size == 2) {
                values[parts[0].trim()] = parts[1].trim()
            }
        }

        val npcId = values["npcId"]?.ifBlank { null }
        val npcIds = lists["npcIds"].orEmpty()
        require(npcId == null || npcIds.isEmpty()) { "Lore document cannot define both npcId and npcIds." }

        return ParsedLoreDocument(
            metadata = LoreMetadata(
                type = values.getValue("type"),
                id = values.getValue("id"),
                title = values.getValue("title"),
                npcId = npcId,
                region = values["region"]?.ifBlank { null },
                avatar = values["avatar"]?.ifBlank { null },
                visibility = values["visibility"] ?: "public",
                minTrust = values["minTrust"]?.toInt() ?: 0,
                tags = lists["tags"].orEmpty(),
                npcIds = npcIds,
            ),
            body = body,
        )
    }
}
