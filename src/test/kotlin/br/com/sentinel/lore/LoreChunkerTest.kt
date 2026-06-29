package br.com.sentinel.lore

import kotlin.io.path.Path
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class LoreChunkerTest {
    @Test
    fun `splits long documents into overlapping chunks`() {
        val chunker = LoreChunker(chunkSize = 10, overlap = 2)
        val document = LoreDocument("Gate", Path("gate.md"), "0123456789abcdefghij")

        val chunks = chunker.chunk(document)

        assertEquals(3, chunks.size)
        assertEquals("0123456789", chunks[0].content)
        assertEquals("89abcdefgh", chunks[1].content)
        assertEquals("ghij", chunks[2].content)
    }

    @Test
    fun `ignores blank documents`() {
        val chunker = LoreChunker(chunkSize = 10, overlap = 2)

        assertTrue(chunker.chunk(LoreDocument("Blank", Path("blank.md"), "   ")).isEmpty())
    }
}

