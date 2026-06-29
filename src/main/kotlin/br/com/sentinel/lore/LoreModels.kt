package br.com.sentinel.lore

import java.nio.file.Path

data class LoreDocument(
    val title: String,
    val path: Path,
    val content: String,
)

data class LoreChunk(
    val id: String,
    val title: String,
    val sourcePath: Path,
    val content: String,
    val ordinal: Int,
)

data class RetrievedLore(
    val chunk: LoreChunk,
    val score: Int,
)

data class LoreIndexSnapshot(
    val chunks: Int,
    val sources: Int,
)

