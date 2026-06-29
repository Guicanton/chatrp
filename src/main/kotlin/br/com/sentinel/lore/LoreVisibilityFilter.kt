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

        val metadataNpcId = chunk.metadata.npcId
        if (metadataNpcId != null && metadataNpcId != npcId.value) return false

        val trust = session.trust[npcId]?.value ?: 0
        return trust >= chunk.metadata.minTrust
    }
}
