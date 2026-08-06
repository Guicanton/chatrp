package br.com.sentinel.lore

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class GeneratedLoreIndexTest {
    @Test
    fun `loads chunks from generated json`() {
        val json = """
            {
              "chunks": [
                {
                  "id": "sentinel.md#1",
                  "title": "The Sentinel",
                  "sourcePath": "sentinel.md",
                  "content": "gate oath",
                  "ordinal": 1,
                  "metadata": {
                    "type": "lore",
                    "id": "sentinel-oath",
                    "title": "The Sentinel",
                    "npcIds": ["sentinel", "king"],
                    "visibility": "public",
                    "minTrust": 30,
                    "tags": ["gate", "oath"]
                  }
                }
              ]
            }
        """.trimIndent()

        val chunks = GeneratedLoreIndex().decode(json)

        assertEquals(1, chunks.size)
        assertEquals("sentinel.md#1", chunks.single().id)
        assertEquals(listOf("sentinel", "king"), chunks.single().metadata.npcIds)
        assertEquals(30, chunks.single().metadata.minTrust)
    }

    @Test
    fun `generated sentinel lore keeps gate passage forbidden`() {
        val sentinelLore = GeneratedLoreIndex().load()
            .filter { it.metadata.id == "sentinel" || it.metadata.id == "sentinel-vigilia" }
            .joinToString("\n") { it.content.lowercase() }

        assertTrue(sentinelLore.contains("nenhuma alma passa"))
        assertTrue(sentinelLore.contains("sobre seu cadaver") || sentinelLore.contains("sobre o cadaver dele"))
        assertTrue(sentinelLore.contains("jamais concede permissao") || sentinelLore.contains("nunca concede passagem"))
    }
}
