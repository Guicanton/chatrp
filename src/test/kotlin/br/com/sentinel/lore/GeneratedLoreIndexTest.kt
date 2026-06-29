package br.com.sentinel.lore

import kotlin.test.Test
import kotlin.test.assertEquals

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
                    "npcId": "sentinel",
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
        assertEquals("sentinel", chunks.single().metadata.npcId)
        assertEquals(30, chunks.single().metadata.minTrust)
    }
}
