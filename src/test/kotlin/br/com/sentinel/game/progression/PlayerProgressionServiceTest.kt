package br.com.sentinel.game.progression

import br.com.sentinel.game.session.CharacterAttributes
import br.com.sentinel.game.session.Experience
import br.com.sentinel.game.session.GameSession
import br.com.sentinel.game.session.Life
import br.com.sentinel.game.session.NpcId
import br.com.sentinel.game.session.PlayerCharacter
import br.com.sentinel.game.session.PlayerProgression
import br.com.sentinel.game.session.SessionId
import br.com.sentinel.game.session.SessionLifecycle
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class PlayerProgressionServiceTest {
    private val service = PlayerProgressionService()

    @Test
    fun `experience table resolves progressive levels until thirty`() {
        val table = ExperienceTable.default()

        assertEquals(1, table.levelFor(0))
        assertEquals(2, table.levelFor(100))
        assertEquals(5, table.levelFor(800))
        assertEquals(30, table.levelFor(368_300))
        assertEquals(368_300, table.experienceFor(30))
        assertEquals(null, table.nextExperienceFor(30))
    }

    @Test
    fun `granting experience raises level and gives two attribute points per level`() {
        val result = service.grantExperience(session(), 800)

        assertEquals(800, result.updatedSession.progression.experience.value)
        assertEquals(5, result.updatedSession.progression.level)
        assertEquals(8, result.updatedSession.progression.unspentAttributePoints)
        assertEquals(4, result.levelsGained)
    }

    @Test
    fun `spending attribute point increases selected stat and consumes one point`() {
        val session = session().copy(
            progression = PlayerProgression(experience = Experience(800), level = 5, unspentAttributePoints = 3),
        )

        val updated = service.spendAttributePoint(session, PlayerAttribute.WISDOM)

        assertEquals(5, updated.player?.attributes?.wisdom)
        assertEquals(35, updated.player?.life?.value)
        assertEquals(65, updated.player?.maxLife?.value)
        assertEquals(2, updated.progression.unspentAttributePoints)
    }

    @Test
    fun `each attribute point increases current and maximum life by five`() {
        PlayerAttribute.entries.forEach { attribute ->
            val updated = service.spendAttributePoint(
                session().copy(
                    player = PlayerCharacter(
                        name = "Ayla",
                        life = Life(48),
                        attributes = CharacterAttributes(attack = 3, defense = 2, agility = 1, wisdom = 4),
                        maxLife = Life(60),
                    ),
                    progression = PlayerProgression(unspentAttributePoints = 1),
                ),
                attribute,
            )

            assertEquals(53, updated.player?.life?.value, "$attribute should grant current life.")
            assertEquals(65, updated.player?.maxLife?.value, "$attribute should grant maximum life.")
        }
    }

    @Test
    fun `cannot spend attribute point without available points`() {
        val error = assertFailsWith<IllegalArgumentException> {
            service.spendAttributePoint(session(), PlayerAttribute.ATTACK)
        }

        assertEquals("No attribute points available.", error.message)
    }

    private fun session() = GameSession(
        id = SessionId("session"),
        player = PlayerCharacter("Ayla", Life(30), CharacterAttributes(attack = 3, defense = 2, agility = 1, wisdom = 4)),
        npcs = emptyMap<NpcId, br.com.sentinel.game.session.NpcState>(),
        memories = emptyMap(),
        trust = emptyMap(),
        worldFlags = emptySet(),
        lifecycle = SessionLifecycle.CONVERSATION,
    )
}
