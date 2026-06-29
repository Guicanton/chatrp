package br.com.sentinel.lore

import org.springframework.beans.factory.InitializingBean
import org.springframework.stereotype.Service

@Service
class LoreIndexService(
    private val generatedLoreIndex: GeneratedLoreIndex,
    private val store: InMemoryLoreStore,
) : InitializingBean {
    override fun afterPropertiesSet() {
        store.replaceWith(generatedLoreIndex.load())
    }

    fun snapshot(): LoreIndexSnapshot = store.snapshot()
}
