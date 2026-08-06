package br.com.sentinel.game.ranking

import com.fasterxml.jackson.module.kotlin.jacksonObjectMapper
import com.fasterxml.jackson.module.kotlin.readValue
import org.slf4j.LoggerFactory
import org.springframework.beans.factory.annotation.Value
import org.springframework.stereotype.Repository
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import java.nio.file.StandardCopyOption.REPLACE_EXISTING
import java.util.concurrent.locks.ReentrantLock
import kotlin.concurrent.withLock

@Repository
class JsonAdventurerRankingRepository(
    @Value("\${sentinel.rankings.directory:data}") dataDirectory: String,
) : AdventurerRankingRepository {
    private val directory = Path.of(dataDirectory)
    private val bestFile = directory.resolve("best-adventurers.json")
    private val recentFile = directory.resolve("recent-adventurers.json")
    private val mapper = jacksonObjectMapper().findAndRegisterModules()
    private val lock = ReentrantLock()

    init {
        lock.withLock {
            Files.createDirectories(directory)
            ensureFile(bestFile)
            ensureFile(recentFile)
        }
    }

    override fun load(): AdventurerRankings = lock.withLock { readRankings() }

    override fun update(operation: RankingUpdate): AdventurerRankings = lock.withLock {
        val updated = operation.apply(readRankings())
        writeRankings(updated)
        updated
    }

    private fun readRankings(): AdventurerRankings =
        AdventurerRankings(
            best = readList(bestFile),
            recent = readList(recentFile),
        )

    private fun readList(path: Path): List<AdventurerJourneyRecord> {
        if (Files.notExists(path) || Files.size(path) == 0L) return emptyList()
        val content = Files.readString(path)
        if (content.isBlank()) return emptyList()

        return runCatching { mapper.readValue<List<AdventurerJourneyRecord>>(content) }
            .onFailure { exception ->
                logger.warn("Ignoring invalid adventurer ranking file {}: {}", path, exception.message)
            }
            .getOrDefault(emptyList())
    }

    private fun writeRankings(rankings: AdventurerRankings) {
        val bestTemporary = serializeToTemporary(bestFile, rankings.best)
        val recentTemporary = serializeToTemporary(recentFile, rankings.recent)

        try {
            replaceAtomically(bestTemporary, bestFile)
            replaceAtomically(recentTemporary, recentFile)
        } finally {
            Files.deleteIfExists(bestTemporary)
            Files.deleteIfExists(recentTemporary)
        }
    }

    private fun ensureFile(path: Path) {
        if (Files.notExists(path)) {
            val temporary = serializeToTemporary(path, emptyList<AdventurerJourneyRecord>())
            try {
                replaceAtomically(temporary, path)
            } finally {
                Files.deleteIfExists(temporary)
            }
        }
    }

    private fun serializeToTemporary(
        target: Path,
        records: List<AdventurerJourneyRecord>,
    ): Path {
        val temporary = Files.createTempFile(directory, target.fileName.toString(), ".tmp")
        Files.newBufferedWriter(temporary).use { writer ->
            mapper.writerWithDefaultPrettyPrinter().writeValue(writer, records)
        }
        return temporary
    }

    private fun replaceAtomically(source: Path, target: Path) {
        try {
            Files.move(source, target, ATOMIC_MOVE, REPLACE_EXISTING)
        } catch (_: AtomicMoveNotSupportedException) {
            Files.move(source, target, REPLACE_EXISTING)
        }
    }

    private companion object {
        val logger = LoggerFactory.getLogger(JsonAdventurerRankingRepository::class.java)
    }
}
