package br.com.sentinel.game.ranking

import org.springframework.stereotype.Service

@Service
class AdventurerRankingService(
    private val repository: AdventurerRankingRepository,
) {
    fun record(record: AdventurerJourneyRecord) {
        require(record.journeyId.isNotBlank()) { "Journey id must not be blank." }
        require(record.name.isNotBlank()) { "Adventurer name must not be blank." }
        require(record.level > 0) { "Adventurer level must be positive." }
        require(record.experience >= 0) { "Adventurer experience must not be negative." }
        require(record.journeyScore >= 0) { "Journey score must not be negative." }
        require(record.gold >= 0) { "Adventurer gold must not be negative." }
        AdventurerRankingOrder.validateEndedAt(record.journeyEndedAt)

        repository.update { current ->
            val existing = current.best.firstOrNull { it.journeyId == record.journeyId }
                ?: current.recent.firstOrNull { it.journeyId == record.journeyId }
            val canonical = existing ?: record

            AdventurerRankings(
                best = updateBest(current.best, canonical),
                recent = updateRecent(current.recent, canonical),
            )
        }
    }

    fun best(): List<AdventurerJourneyRecord> =
        repository.load().best
            .distinctBy { it.journeyId }
            .sortedWith(AdventurerRankingOrder.BEST)
            .take(LIMIT)

    fun recent(): List<AdventurerJourneyRecord> =
        repository.load().recent
            .distinctBy { it.journeyId }
            .sortedWith(AdventurerRankingOrder.RECENT)
            .take(LIMIT)

    private fun updateBest(
        current: List<AdventurerJourneyRecord>,
        record: AdventurerJourneyRecord,
    ): List<AdventurerJourneyRecord> =
        (current.filterNot { it.journeyId == record.journeyId } + record)
            .distinctBy { it.journeyId }
            .sortedWith(AdventurerRankingOrder.BEST.reversed())
            .takeLast(LIMIT)

    private fun updateRecent(
        current: List<AdventurerJourneyRecord>,
        record: AdventurerJourneyRecord,
    ): List<AdventurerJourneyRecord> =
        (current.filterNot { it.journeyId == record.journeyId } + record)
            .distinctBy { it.journeyId }
            .sortedWith(AdventurerRankingOrder.RECENT)
            .take(LIMIT)

    private companion object {
        const val LIMIT = 10
    }
}
