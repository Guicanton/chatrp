package br.com.sentinel.conversation

internal object ConversationTextSanitizer {
    private val playerLabels = listOf("player", "jogador", "viajante")

    fun removeSpeakerLabels(content: String, npcName: String): String =
        content
            .lines()
            .joinToString("\n") { removeSpeakerLabel(it, npcName).trimEnd() }
            .trim()

    fun cleanNpcAnswer(
        content: String,
        npcName: String,
        playerName: String,
        previousNpcAnswers: List<String> = emptyList(),
    ): String {
        val previousParagraphs = previousNpcAnswers
            .flatMap { paragraphsOf(it) }
            .map { normalize(it) }
            .toSet()

        return paragraphsOf(
            content
                .lines()
                .mapNotNull { cleanNpcAnswerLine(it, npcName, playerName) }
                .joinToString("\n"),
        )
            .filterNot { normalize(it) in previousParagraphs }
            .joinToString("\n\n")
            .trim()
    }

    private fun paragraphsOf(content: String): List<String> =
        content
            .split(Regex("\\n\\s*\\n"))
            .map { it.trim() }
            .filter { it.isNotBlank() }

    fun toMemoryNote(content: String, npcName: String): String =
        removeSpeakerLabels(content, npcName)
            .replace(Regex("\\s+"), " ")
            .trim()

    private fun cleanNpcAnswerLine(line: String, npcName: String, playerName: String): String? {
        if (line.trim().matches(Regex("Player died\\s*:\\s*(true|false)", RegexOption.IGNORE_CASE))) {
            return null
        }
        if (isMechanicalTheftLine(line)) {
            return null
        }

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

    private fun isMechanicalTheftLine(line: String): Boolean {
        val trimmed = line.trim()
        return listOf(
            Regex("Slot\\s*:", RegexOption.IGNORE_CASE),
            Regex("Sucesso do Furto\\s*:", RegexOption.IGNORE_CASE),
            Regex("Item roubado\\s*:", RegexOption.IGNORE_CASE),
            Regex("Target slot\\s*:", RegexOption.IGNORE_CASE),
            Regex("Theft success\\s*:", RegexOption.IGNORE_CASE),
            Regex("Stolen item\\s*:", RegexOption.IGNORE_CASE),
            Regex("Perda Result", RegexOption.IGNORE_CASE),
            Regex("Dano ao\\s*$", RegexOption.IGNORE_CASE),
            Regex("Vida do Jogador Restante\\s*:", RegexOption.IGNORE_CASE),
        ).any { it.containsMatchIn(trimmed) }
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

    private fun normalize(content: String): String =
        content
            .lowercase()
            .replace(Regex("\\s+"), " ")
            .trim()
}
