package br.com.sentinel.game.journey

import br.com.sentinel.game.equipment.EquipmentCatalog
import br.com.sentinel.game.progression.PlayerProgressionService
import br.com.sentinel.game.ranking.AdventurerJourneyRecord
import br.com.sentinel.game.ranking.AdventurerRankingService
import br.com.sentinel.game.session.GameSession
import br.com.sentinel.game.session.SessionLifecycle
import org.springframework.stereotype.Service
import java.time.OffsetDateTime
import java.time.ZoneOffset

@Service
class JourneyCompletionService(
    equipmentCatalog: EquipmentCatalog,
    private val rankingService: AdventurerRankingService,
) {
    private val summaryService = JourneySummaryService(equipmentCatalog, PlayerProgressionService())

    fun complete(
        session: GameSession,
        journeyEndedAt: OffsetDateTime = OffsetDateTime.now(ZoneOffset.UTC),
    ): JourneySummary {
        require(session.lifecycle == SessionLifecycle.ENDED) { "Only an ended journey can be completed." }
        val summary = summaryService.summarize(session)

        rankingService.record(
            AdventurerJourneyRecord(
                journeyId = session.id.value,
                name = summary.playerName,
                avatar = summary.avatar,
                level = summary.progression.level,
                experience = summary.progression.experience,
                journeyScore = summary.score,
                gold = summary.goldCoins,
                journeyEndedAt = journeyEndedAt.toString(),
            ),
        )

        return summary
    }
}
