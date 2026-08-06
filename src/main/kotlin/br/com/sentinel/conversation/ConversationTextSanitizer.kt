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
                .joinToString("\n")
                .removeMetaFictionLeak(npcName, playerName),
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
        val withoutBlockquoteMarker = line.replaceFirst(Regex("^\\s*>\\s?"), "")
        if (line.trim().matches(Regex("Player died\\s*:\\s*(true|false)", RegexOption.IGNORE_CASE))) {
            return null
        }
        if (isMechanicalTheftLine(line)) {
            return null
        }

        if (firstPlayerLabel(withoutBlockquoteMarker.trimStart(), playerName) == 0) {
            return null
        }

        val withoutNpcLabel = removeSpeakerLabel(withoutBlockquoteMarker, npcName)
        val withoutMemoryLabel = withoutNpcLabel.replace(
            Regex("^${Regex.escape(npcName)}\\s+lembrou\\s*:\\s*", RegexOption.IGNORE_CASE),
            "",
        )
        val playerLabel = firstPlayerLabel(withoutMemoryLabel, playerName) ?: return withoutMemoryLabel.trimEnd()
        val beforePlayerSpeech = withoutMemoryLabel.substring(0, playerLabel).trimEnd()

        return beforePlayerSpeech.ifBlank { null }
    }

    private fun String.removeMetaFictionLeak(npcName: String, playerName: String): String =
        replace(
            Regex("\\bum personagem\\s+(?:livre\\s+)?dentro\\s+deste\\s+jogo\\s+de\\s+fantasia\\s+narrativa\\b", RegexOption.IGNORE_CASE),
            npcName,
        )
            .replace(
                Regex("\\buma personagem\\s+(?:livre\\s+)?dentro\\s+deste\\s+jogo\\s+de\\s+fantasia\\s+narrativa\\b", RegexOption.IGNORE_CASE),
                npcName,
            )
            .replace(Regex("\\bdentro\\s+deste\\s+jogo\\b", RegexOption.IGNORE_CASE), "neste mundo")
            .replace(Regex("\\bjogo\\s+de\\s+fantasia\\s+narrativa\\b", RegexOption.IGNORE_CASE), "mundo")
            .replace(Regex("\\bfantasia\\s+narrativa\\b", RegexOption.IGNORE_CASE), "mundo")
            .replace(Regex("\\bRPG\\b", RegexOption.IGNORE_CASE), "mundo")
            .replace(Regex("\\bNPCs?\\b", RegexOption.IGNORE_CASE), "habitantes")
            .replace(Regex("\\bpersonagens?\\b", RegexOption.IGNORE_CASE), "habitantes")
            .replace(Regex("\\bjogador(?:a|es|as)?\\b", RegexOption.IGNORE_CASE), playerName)
            .replace(Regex("\\bplayers?\\b", RegexOption.IGNORE_CASE), "viajantes")
            .replace(Regex("\\busers?\\b", RegexOption.IGNORE_CASE), "viajantes")
            .replace(Regex("\\busuarios?\\b", RegexOption.IGNORE_CASE), "viajantes")
            .replace(
                Regex("\\bcomo\\s+se\\s+fossem\\s+atores\\s+nos\\s+palcos\\s+mortais\\b", RegexOption.IGNORE_CASE),
                "como almas atravessando os patios mortais",
            )
            .replace(Regex("\\batores\\s+nos\\s+palcos\\s+mortais\\b", RegexOption.IGNORE_CASE), "almas nos patios mortais")
            .replace(Regex("\\batores\\b", RegexOption.IGNORE_CASE), "visitantes")
            .replace(Regex("\\bator\\b", RegexOption.IGNORE_CASE), "visitante")
            .replace(Regex("\\batrizes\\b", RegexOption.IGNORE_CASE), "visitantes")
            .replace(Regex("\\batriz\\b", RegexOption.IGNORE_CASE), "visitante")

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
