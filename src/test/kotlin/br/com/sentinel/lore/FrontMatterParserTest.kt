package br.com.sentinel.lore

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class FrontMatterParserTest {
    @Test
    fun `parses metadata and body`() {
        val parsed = FrontMatterParser().parse(
            """
            ---
            type: lore
            id: sentinel-oath
            title: The Sentinel Oath
            npcId: sentinel
            avatar: /images/npcs/sentinel-avatar.png
            visibility: public
            minTrust: 10
            tags:
              - gate
              - oath
            ---
            # Oath

            The oath text.
            """.trimIndent(),
        )

        assertEquals("lore", parsed.metadata.type)
        assertEquals("sentinel-oath", parsed.metadata.id)
        assertEquals("sentinel", parsed.metadata.npcId)
        assertEquals("/images/npcs/sentinel-avatar.png", parsed.metadata.avatar)
        assertEquals(emptyList(), parsed.metadata.npcIds)
        assertEquals(10, parsed.metadata.minTrust)
        assertEquals(listOf("gate", "oath"), parsed.metadata.tags)
        assertEquals("# Oath\n\nThe oath text.", parsed.body)
    }

    @Test
    fun `parses multiple npc ids`() {
        val parsed = FrontMatterParser().parse(
            """
            ---
            type: lore
            id: shared-gate
            title: Shared Gate
            npcIds:
              - sentinel
              - king
            visibility: public
            minTrust: 10
            tags:
              - gate
            ---
            Shared text.
            """.trimIndent(),
        )

        assertEquals(null, parsed.metadata.npcId)
        assertEquals(listOf("sentinel", "king"), parsed.metadata.npcIds)
    }

    @Test
    fun `rejects singular and multiple npc ids together`() {
        val error = assertFailsWith<IllegalArgumentException> {
            FrontMatterParser().parse(
                """
                ---
                type: lore
                id: ambiguous
                title: Ambiguous
                npcId: sentinel
                npcIds:
                  - king
                ---
                Ambiguous text.
                """.trimIndent(),
            )
        }

        assertEquals("Lore document cannot define both npcId and npcIds.", error.message)
    }
}
