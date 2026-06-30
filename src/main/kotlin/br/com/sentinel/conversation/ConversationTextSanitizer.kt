package br.com.sentinel.conversation

internal object ConversationTextSanitizer {
    private val playerLabels = listOf("player", "jogador", "viajante")

    fun removeSpeakerLabels(content: String, npcName: String): String =
        content
            .lines()
            .joinToString("\n") { removeSpeakerLabel(it, npcName).trimEnd() }
            .trim()

    fun cleanNpcAnswer(content: String, npcName: String, playerName: String): String =
        content
            .lines()
            .mapNotNull { cleanNpcAnswerLine(it, npcName, playerName) }
            .joinToString("\n")
            .trim()

    fun toMemoryNote(content: String, npcName: String): String =
        removeSpeakerLabels(content, npcName)
            .replace(Regex("\\s+"), " ")
            .trim()

    private fun cleanNpcAnswerLine(line: String, npcName: String, playerName: String): String? {
        if (firstPlayerLabel(line.trimStart(), playerName) == 0) {
            return null
        }

        val withoutNpcLabel = removeSpeakerLabel(line, npcName)
        val withoutMemoryLabel = withoutNpcLabel.replace(
            Regex("^${Regex.escape(npcName)}\\s+lembrou\\s*:\\s*", RegexOption.IGNORE_CASE),
            "",
        )
        val playerLabel = firstPlayerLabel(withoutMemoryLabel, playerName) ?: return withoutMemoryLabel.trimEnd()
        val beforePlayerSpeech = withoutMemoryLabel.substring(0, playerLabel).trimEnd()

        return beforePlayerSpeech.ifBlank { null }
    }

    private fun removeSpeakerLabel(line: String, npcName: String): String {
        val labels = playerLabels + npcName
        return labels.fold(line.trimStart()) { current, label ->
            current.replace(Regex("^${Regex.escape(label)}\\s*:\\s*", RegexOption.IGNORE_CASE), "")
        }
    }

    private fun firstPlayerLabel(line: String, playerName: String): Int? {
        val labels = playerLabels + playerName
        return labels
            .mapNotNull { label ->
                Regex("(^|\\s)${Regex.escape(label)}\\s*:", RegexOption.IGNORE_CASE)
                    .find(line)
                    ?.range
                    ?.first
            }
            .minOrNull()
    }
}
