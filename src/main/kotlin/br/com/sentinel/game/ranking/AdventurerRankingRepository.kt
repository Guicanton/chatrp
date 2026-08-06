package br.com.sentinel.game.ranking

fun interface RankingUpdate {
    fun apply(current: AdventurerRankings): AdventurerRankings
}

interface AdventurerRankingRepository {
    fun load(): AdventurerRankings

    fun update(operation: RankingUpdate): AdventurerRankings
}
