package br.com.sentinel.lore

import kotlin.test.Test
import kotlin.test.assertEquals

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
        assertEquals(10, parsed.metadata.minTrust)
        assertEquals(listOf("gate", "oath"), parsed.metadata.tags)
        assertEquals("# Oath\n\nThe oath text.", parsed.body)
    }
}
