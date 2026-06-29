package br.com.sentinel.npc

import br.com.sentinel.game.session.CharacterAttributes
import br.com.sentinel.game.session.NpcId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class NpcCatalogTest {
    @Test
    fun `finds npc by content id`() {
        val catalog = NpcCatalog(listOf(sentinel()))

        assertEquals("The Sentinel", catalog.find(NpcId("sentinel")).name)
    }

    @Test
    fun `rejects duplicate npc ids`() {
        val error = assertFailsWith<IllegalArgumentException> {
            NpcCatalog(listOf(sentinel(), sentinel()))
        }

        assertEquals("NPC ids must be unique.", error.message)
    }

    private fun sentinel() = NpcDefinition(
        id = NpcId("sentinel"),
        name = "The Sentinel",
        portrait = "/images/npcs/sentinel.png",
        location = "gate",
        initialTrust = 30,
        attributes = CharacterAttributes(attack = 5, defense = 1, agility = 0, wisdom = 4),
    )
}
