package br.com.sentinel.conversation

import kotlin.test.Test
import kotlin.test.assertEquals

class ConversationTextSanitizerTest {
    @Test
    fun `removes markdown blockquote markers from npc answers`() {
        val answer = ConversationTextSanitizer.cleanNpcAnswer(
            content = "> Giant Sword carrega o peso das geracoes.",
            npcName = "The Sentinel",
            playerName = "Ayla",
        )

        assertEquals("Giant Sword carrega o peso das geracoes.", answer)
    }
}
