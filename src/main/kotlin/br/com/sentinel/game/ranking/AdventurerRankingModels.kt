package br.com.sentinel.game.ranking

import java.time.Instant
import java.time.OffsetDateTime

data class AdventurerJourneyRecord(
    val journeyId: String,
    val name: String,
    val avatar: String,
    val level: Int,
    val experience: Int,
    val journeyScore: Int,
    val gold: Int,
    val journeyEndedAt: String,
)

data class AdventurerRankings(
    val best: List<AdventurerJourneyRecord> = emptyList(),
    val recent: List<AdventurerJourneyRecord> = emptyList(),
)

object AdventurerRankingOrder {
    val BEST: Comparator<AdventurerJourneyRecord> =
        compareByDescending<AdventurerJourneyRecord> { it.journeyScore }
            .thenByDescending { it.level }
            .thenByDescending { it.experience }
            .thenByDescending { it.gold }
            .thenBy { it.endedAtInstant() }
            .thenBy { it.journeyId }

    val RECENT: Comparator<AdventurerJourneyRecord> =
        compareByDescending<AdventurerJourneyRecord> { it.endedAtInstant() }
            .thenBy { it.journeyId }

    fun validateEndedAt(value: String): Instant = OffsetDateTime.parse(value).toInstant()

    private fun AdventurerJourneyRecord.endedAtInstant(): Instant = validateEndedAt(journeyEndedAt)
}
