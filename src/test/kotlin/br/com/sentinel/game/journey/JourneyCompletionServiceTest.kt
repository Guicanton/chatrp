package br.com.sentinel.game.journey

import br.com.sentinel.game.equipment.EquipmentCatalog
import br.com.sentinel.game.ranking.AdventurerRankingService
import br.com.sentinel.game.ranking.JsonAdventurerRankingRepository
import br.com.sentinel.game.session.CharacterAttributes
import br.com.sentinel.game.session.Experience
import br.com.sentinel.game.session.GameSession
import br.com.sentinel.game.session.GoldCoins
import br.com.sentinel.game.session.Life
import br.com.sentinel.game.session.PlayerCharacter
import br.com.sentinel.game.session.PlayerProgression
import br.com.sentinel.game.session.SessionId
import br.com.sentinel.game.session.SessionLifecycle
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path
import java.time.OffsetDateTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class JourneyCompletionServiceTest {
    @TempDir
    lateinit var directory: Path

    @Test
    fun `persists a journey only after the timeline ended and remains idempotent`() {
        val rankingService = AdventurerRankingService(JsonAdventurerRankingRepository(directory.toString()))
        val service = JourneyCompletionService(EquipmentCatalog(), rankingService)
        val active = session(SessionLifecycle.CONVERSATION)

        assertFailsWith<IllegalArgumentException> {
            service.complete(active, OffsetDateTime.parse("2026-07-21T18:30:00-03:00"))
        }
        assertEquals(emptyList(), rankingService.best())
        assertEquals(emptyList(), rankingService.recent())

        val endedAt = OffsetDateTime.parse("2026-07-21T18:30:00-03:00")
        val summary = service.complete(active.copy(lifecycle = SessionLifecycle.ENDED), endedAt)
        service.complete(active.copy(lifecycle = SessionLifecycle.ENDED), endedAt.plusHours(1))

        assertEquals(1, rankingService.best().size)
        assertEquals(1, rankingService.recent().size)
        assertEquals("journey-id", rankingService.best().single().journeyId)
        assertEquals("Ayla", rankingService.best().single().name)
        assertEquals(2, rankingService.best().single().level)
        assertEquals(130, rankingService.best().single().experience)
        assertEquals(summary.score, rankingService.best().single().journeyScore)
        assertEquals(35, rankingService.best().single().gold)
        assertEquals(endedAt.toString(), rankingService.best().single().journeyEndedAt)
    }

    private fun session(lifecycle: SessionLifecycle): GameSession =
        GameSession(
            id = SessionId("journey-id"),
            player = PlayerCharacter(
                name = "Ayla",
                life = Life(0),
                maxLife = Life(60),
                attributes = CharacterAttributes(attack = 3, defense = 2, agility = 1, wisdom = 4),
            ),
            progression = PlayerProgression(experience = Experience(130), level = 2),
            npcs = emptyMap(),
            memories = emptyMap(),
            trust = emptyMap(),
            worldFlags = emptySet(),
            lifecycle = lifecycle,
            goldCoins = GoldCoins(35),
        )
}
