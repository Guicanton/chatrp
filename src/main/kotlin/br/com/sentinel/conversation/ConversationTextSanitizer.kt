package br.com.sentinel.conversation

internal object ConversationTextSanitizer {
    private val playerLabels = listOf("player", "jogador", "viajante")

    fun removeSpeakerLabels(content: String, npcName: String): String =
        content
            .lines()
            .joinToString("\n") { removeSpeakerLabel(it, npcName).trimEnd() }
            .trim()

    fun toMemoryNote(content: String, npcName: String): String =
        removeSpeakerLabels(content, npcName)
            .replace(Regex("\\s+"), " ")
            .trim()

    private fun removeSpeakerLabel(line: String, npcName: String): String {
        val labels = playerLabels + npcName
        return labels.fold(line.trimStart()) { current, label ->
            current.replace(Regex("^${Regex.escape(label)}\\s*:\\s*", RegexOption.IGNORE_CASE), "")
        }
    }
}
