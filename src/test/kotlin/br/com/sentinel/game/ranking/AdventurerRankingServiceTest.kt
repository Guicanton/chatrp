package br.com.sentinel.game.ranking

import com.fasterxml.jackson.module.kotlin.jacksonObjectMapper
import com.fasterxml.jackson.module.kotlin.readValue
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path
import java.time.OffsetDateTime
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class AdventurerRankingServiceTest {
    @TempDir
    lateinit var directory: Path

    @Test
    fun `creates both files and keeps only the ten best and ten most recent journeys`() {
        val service = service()

        (1..14).forEach { index ->
            service.record(record(index))
        }

        assertTrue(Files.exists(directory.resolve("best-adventurers.json")))
        assertTrue(Files.exists(directory.resolve("recent-adventurers.json")))
        assertEquals((14 downTo 5).map { "journey-$it" }, service.best().map { it.journeyId })
        assertEquals((14 downTo 5).map { "journey-$it" }, service.recent().map { it.journeyId })

        val storedBest = jacksonObjectMapper().findAndRegisterModules()
            .readValue<List<AdventurerJourneyRecord>>(Files.readString(directory.resolve("best-adventurers.json")))
        assertEquals((5..14).map { "journey-$it" }, storedBest.map { it.journeyId })
    }

    @Test
    fun `uses every deterministic tie breaker in the documented order`() {
        val service = service()
        val endedAt = OffsetDateTime.parse("2026-07-21T18:30:00-03:00")
        val records = listOf(
            record(1, score = 900, level = 9, experience = 800, gold = 700, endedAt = endedAt.plusMinutes(3)),
            record(2, score = 900, level = 10, experience = 600, gold = 100, endedAt = endedAt.plusMinutes(4)),
            record(3, score = 900, level = 10, experience = 700, gold = 100, endedAt = endedAt.plusMinutes(5)),
            record(4, score = 900, level = 10, experience = 700, gold = 200, endedAt = endedAt.plusMinutes(2)),
            record(5, score = 900, level = 10, experience = 700, gold = 200, endedAt = endedAt.plusMinutes(1)),
            record(6, score = 1_000, level = 1, experience = 0, gold = 0, endedAt = endedAt.plusMinutes(9)),
        )

        records.reversed().forEach(service::record)

        assertEquals(
            listOf("journey-6", "journey-5", "journey-4", "journey-3", "journey-2", "journey-1"),
            service.best().map { it.journeyId },
        )
    }

    @Test
    fun `is idempotent by journey id and preserves the first completed record`() {
        val service = service()
        val original = record(1, score = 500)

        service.record(original)
        service.record(original.copy(name = "Changed", journeyScore = 9_999))

        assertEquals(listOf(original), service.best())
        assertEquals(listOf(original), service.recent())
    }

    @Test
    fun `recovers safely from invalid or empty json`() {
        val repository = JsonAdventurerRankingRepository(directory.toString())
        val service = AdventurerRankingService(repository)
        Files.writeString(directory.resolve("best-adventurers.json"), "not-json")
        Files.writeString(directory.resolve("recent-adventurers.json"), "")

        assertEquals(emptyList(), service.best())
        assertEquals(emptyList(), service.recent())

        service.record(record(1))
        assertEquals(listOf("journey-1"), service.best().map { it.journeyId })
        assertEquals(listOf("journey-1"), service.recent().map { it.journeyId })
    }

    @Test
    fun `serializes concurrent journey completions without duplicates or corrupt json`() {
        val service = service()
        val executor = Executors.newFixedThreadPool(8)

        try {
            val tasks = (1..60).flatMap { index ->
                listOf(
                    Runnable { service.record(record(index)) },
                    Runnable { service.record(record(index)) },
                )
            }
            executor.invokeAll(tasks.map { task -> java.util.concurrent.Callable { task.run() } })
        } finally {
            executor.shutdown()
            assertTrue(executor.awaitTermination(10, TimeUnit.SECONDS))
        }

        val best = service.best()
        val recent = service.recent()
        assertEquals(10, best.size)
        assertEquals(10, recent.size)
        assertEquals(10, best.map { it.journeyId }.distinct().size)
        assertEquals(10, recent.map { it.journeyId }.distinct().size)
        assertEquals((60 downTo 51).map { "journey-$it" }, best.map { it.journeyId })

        val mapper = jacksonObjectMapper().findAndRegisterModules()
        assertEquals(10, mapper.readValue<List<AdventurerJourneyRecord>>(Files.readString(directory.resolve("best-adventurers.json"))).size)
        assertEquals(10, mapper.readValue<List<AdventurerJourneyRecord>>(Files.readString(directory.resolve("recent-adventurers.json"))).size)
        assertTrue(Files.list(directory).use { files -> files.noneMatch { it.fileName.toString().endsWith(".tmp") } })
    }

    private fun service(): AdventurerRankingService =
        AdventurerRankingService(JsonAdventurerRankingRepository(directory.toString()))

    private fun record(
        index: Int,
        score: Int = index * 100,
        level: Int = index,
        experience: Int = index * 10,
        gold: Int = index,
        endedAt: OffsetDateTime = OffsetDateTime.parse("2026-07-21T18:00:00-03:00").plusMinutes(index.toLong()),
    ): AdventurerJourneyRecord =
        AdventurerJourneyRecord(
            journeyId = "journey-$index",
            name = "Adventurer $index",
            avatar = "/images/players/male-default-character.png",
            level = level,
            experience = experience,
            journeyScore = score,
            gold = gold,
            journeyEndedAt = endedAt.toString(),
        )
}
