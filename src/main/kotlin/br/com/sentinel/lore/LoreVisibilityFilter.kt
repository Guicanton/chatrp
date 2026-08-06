package br.com.sentinel.lore

import br.com.sentinel.game.session.GameSession
import br.com.sentinel.game.session.NpcId
import br.com.sentinel.game.session.NpcStatus
import org.springframework.stereotype.Component

@Component
class LoreVisibilityFilter {
    fun isVisible(chunk: LoreChunk, session: GameSession, npcId: NpcId): Boolean {
        val npc = session.npcs[npcId] ?: return false
        if (npc.status == NpcStatus.DEAD) return false

        val allowedNpcIds = chunk.metadata.npcIds.ifEmpty {
            listOfNotNull(chunk.metadata.npcId)
        }
        if (allowedNpcIds.isNotEmpty() && npcId.value !in allowedNpcIds) return false

        val trust = session.trust[npcId]?.value ?: 0
        return trust >= chunk.metadata.minTrust
    }
}
