package br.com.sentinel.game.session

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class CharacterCreationServiceTest {
    private val service = CharacterCreationService()

    @Test
    fun `creates session character with exactly ten points and twenty life`() {
        val session = service.createSession(
            CharacterCreationRequest(
                name = "Ayla",
                attack = 3,
                defense = 2,
                agility = 1,
                wisdom = 4,
            ),
        )

        assertEquals(SessionLifecycle.NPC_SELECTION, session.lifecycle)
        assertEquals("Ayla", session.player?.name)
        assertEquals(20, session.player?.life?.value)
        assertEquals(10, session.player?.attributes?.total)
        assertEquals(100, session.npcs.getValue(NpcId("sentinel")).life.value)
        assertEquals(30, session.trust.getValue(NpcId("sentinel")).value)
        assertEquals(null, session.playerEquipment.handWeapon)
        assertEquals("giant_sword", session.npcEquipment.getValue(NpcId("sentinel")).handWeapon?.value)
        assertEquals(40, session.npcAttention.getValue(NpcId("sentinel")))
    }

    @Test
    fun `rejects attribute total different from ten`() {
        val error = assertFailsWith<IllegalArgumentException> {
            service.createSession(
                CharacterCreationRequest("Ayla", attack = 1, defense = 1, agility = 1, wisdom = 1),
            )
        }

        assertEquals("Character attributes must use exactly 10 points.", error.message)
    }

    @Test
    fun `rejects attributes outside zero to twenty`() {
        val error = assertFailsWith<IllegalArgumentException> {
            service.createSession(
                CharacterCreationRequest("Ayla", attack = 21, defense = 0, agility = 0, wisdom = -11),
            )
        }

        assertEquals("Character attributes must be between 0 and 20.", error.message)
    }
}
