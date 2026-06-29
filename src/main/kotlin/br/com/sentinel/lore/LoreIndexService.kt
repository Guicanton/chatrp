package br.com.sentinel.lore

import org.springframework.beans.factory.InitializingBean
import org.springframework.beans.factory.annotation.Value
import org.springframework.stereotype.Service
import java.nio.file.Path

@Service
class LoreIndexService(
    private val reader: LoreFileReader,
    private val chunker: LoreChunker,
    private val store: InMemoryLoreStore,
    @Value("\${sentinel.lore.directory:lore}") loreDirectory: String,
) : InitializingBean {
    private val directory = Path.of(loreDirectory)

    override fun afterPropertiesSet() {
        reindex()
    }

    fun reindex(): LoreIndexSnapshot {
        val chunks = reader.readFrom(directory).flatMap(chunker::chunk)
        store.replaceWith(chunks)
        return store.snapshot()
    }

    fun snapshot(): LoreIndexSnapshot = store.snapshot()
}

