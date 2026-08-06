package br.com.sentinel.game.session

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class CharacterCreationServiceTest {
    private val service = CharacterCreationService()

    @Test
    fun `creates session character with exactly ten points and sixty life`() {
        val session = service.createSession(
            CharacterCreationRequest(name = "Ayla", attack = 3, defense = 2, agility = 1, wisdom = 4),
        )

        assertEquals(SessionLifecycle.NPC_SELECTION, session.lifecycle)
        assertEquals("Ayla", session.player?.name)
        assertEquals(60, session.player?.life?.value)
        assertEquals(60, session.player?.maxLife?.value)
        assertEquals(10, session.player?.attributes?.total)
        assertEquals(1, session.progression.level)
        assertEquals(0, session.progression.experience.value)
        assertEquals(0, session.progression.unspentAttributePoints)
        assertEquals(100, session.npcs.getValue(NpcId("sentinel")).life.value)
        assertEquals(60, session.npcs.getValue(NpcId("ivann")).life.value)
        assertEquals(30, session.trust.getValue(NpcId("sentinel")).value)
        assertEquals(null, session.playerEquipment.handWeapon)
        assertEquals("giant_sword", session.npcEquipment.getValue(NpcId("sentinel")).handWeapon?.value)
        assertEquals(40, session.npcAttention.getValue(NpcId("sentinel")))
        assertEquals(
            listOf(
                "fire_sword", "brute_axe", "magician_club", "holy_spear", "double_knife", "wand_of_decay",
                "dragon_armor", "simbyan_legs",
            ),
            session.merchantInventories.getValue(NpcId("perigous")).map { it.value },
        )
    }

    @Test
    fun `keeps the selected alternative avatar in the player session`() {
        val session = service.createSession(
            CharacterCreationRequest(
                name = "Ayla", attack = 3, defense = 2, agility = 1, wisdom = 4, avatar = PlayerAvatar.FEMALE_2,
            ),
        )

        assertEquals(PlayerAvatar.FEMALE_2, session.player?.avatar)
        assertEquals("/images/players/female-default-character-2.png", session.player?.avatar?.imagePath)
    }

    @Test
    fun `rejects attribute total different from ten`() {
        val error = assertFailsWith<IllegalArgumentException> {
            service.createSession(CharacterCreationRequest("Ayla", attack = 1, defense = 1, agility = 1, wisdom = 1))
        }

        assertEquals("Character attributes must use exactly 10 points.", error.message)
    }

    @Test
    fun `rejects player names longer than the profile supports`() {
        val error = assertFailsWith<IllegalArgumentException> {
            service.createSession(
                CharacterCreationRequest(
                    name = "A".repeat(PLAYER_NAME_MAX_LENGTH + 1), attack = 3, defense = 2, agility = 1, wisdom = 4,
                ),
            )
        }

        assertEquals("Character name must have at most 24 characters.", error.message)
    }

    @Test
    fun `accepts a player name at the maximum supported length`() {
        val unicodeName = "Aurea".repeat(5).take(PLAYER_NAME_MAX_LENGTH)
        val session = service.createSession(
            CharacterCreationRequest(name = unicodeName, attack = 3, defense = 2, agility = 1, wisdom = 4),
        )

        assertEquals(unicodeName, session.player?.name)
    }

    @Test
    fun `rejects player names that violate naming rules`() {
        val invalidNames = mapOf(
            "ayla" to "Character name must start with an uppercase letter.",
            "Ayla3" to "Character name may contain only letters, one space, and hyphens.",
            "Ayla!" to "Character name may contain only letters, one space, and hyphens.",
            "Ana Maria Silva" to "Character name may contain at most one space.",
            "Moooo" to "Character name cannot repeat the same character three or more times in sequence.",
        )

        invalidNames.forEach { (name, expectedMessage) ->
            val error = assertFailsWith<IllegalArgumentException> {
                service.createSession(CharacterCreationRequest(name, attack = 3, defense = 2, agility = 1, wisdom = 4))
            }

            assertEquals(expectedMessage, error.message)
        }
    }

    @Test
    fun `rejects attributes outside zero to ten`() {
        val error = assertFailsWith<IllegalArgumentException> {
            service.createSession(CharacterCreationRequest("Ayla", attack = 11, defense = 0, agility = 0, wisdom = -1))
        }

        assertEquals("Character attributes must be between 0 and 10.", error.message)
    }
}
