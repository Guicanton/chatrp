package br.com.sentinel.lore

import kotlin.io.path.Path
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class InMemoryLoreStoreTest {
    @Test
    fun `retrieves chunks ranked by lexical overlap`() {
        val store = InMemoryLoreStore(maxChunks = 2)
        store.replaceWith(
            listOf(
                LoreChunk("1", "Gate", Path("gate.md"), "portao antigo de pedra", 1),
                LoreChunk("2", "Oath", Path("oath.md"), "sentinela guarda portao antigo", 1),
                LoreChunk("3", "Village", Path("village.md"), "mercado com tavernas", 1),
            ),
        )

        val results = store.retrieve("Quem guarda o portao antigo?")

        assertEquals(listOf("2", "1"), results.map { it.chunk.id })
        assertEquals(2, results.size)
    }

    @Test
    fun `replaces index atomically`() {
        val store = InMemoryLoreStore(maxChunks = 5)
        store.replaceWith(listOf(LoreChunk("1", "Old", Path("old.md"), "portao velho", 1)))
        store.replaceWith(listOf(LoreChunk("2", "New", Path("new.md"), "sentinela novo", 1)))

        assertEquals(1, store.snapshot().chunks)
        assertTrue(store.retrieve("velho").isEmpty())
        assertEquals("2", store.retrieve("sentinela").single().chunk.id)
    }
}

