package br.com.sentinel.lore

import kotlin.io.path.Path
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class TextParsingExtensionsTest {
    @Test
    fun `accepts only markdown and text lore files`() {
        assertTrue(Path("portao.md").isSupportedLoreFile())
        assertTrue(Path("sentinela.TXT").isSupportedLoreFile())
        assertFalse(Path("mapa.pdf").isSupportedLoreFile())
    }

    @Test
    fun `normalizes file names into readable lore titles`() {
        assertEquals("Sentinela Do Portao", Path("sentinela-do_portao.md").toLoreTitle())
    }

    @Test
    fun `extracts lowercase searchable tokens`() {
        assertEquals(setOf("sentinela", "guarda", "portao"), "O Sentinela guarda o PORTAO.".searchTokens())
    }
}

