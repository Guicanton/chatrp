package br.com.sentinel.lore

import java.nio.file.Path

data class LoreMetadata(
    val type: String,
    val id: String,
    val title: String,
    val npcId: String?,
    val visibility: String,
    val minTrust: Int,
    val tags: List<String>,
    val npcIds: List<String> = emptyList(),
    val region: String? = null,
    val avatar: String? = null,
)

data class ParsedLoreDocument(
    val metadata: LoreMetadata,
    val body: String,
)

data class LoreDocument(
    val title: String,
    val path: Path,
    val content: String,
    val metadata: LoreMetadata = LoreMetadata(
        type = "lore",
        id = path.toString(),
        title = title,
        npcId = null,
        visibility = "public",
        minTrust = 0,
        tags = emptyList(),
        region = null,
        avatar = null,
    ),
)

data class LoreChunk(
    val id: String,
    val title: String,
    val sourcePath: Path,
    val content: String,
    val ordinal: Int,
    val metadata: LoreMetadata = LoreMetadata(
        type = "lore",
        id = id,
        title = title,
        npcId = null,
        visibility = "public",
        minTrust = 0,
        tags = emptyList(),
        region = null,
        avatar = null,
    ),
)

data class RetrievedLore(
    val chunk: LoreChunk,
    val score: Int,
)

data class LoreIndexSnapshot(
    val chunks: Int,
    val sources: Int,
)

