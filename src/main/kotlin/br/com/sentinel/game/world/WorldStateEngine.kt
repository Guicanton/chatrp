package br.com.sentinel.game.world

import br.com.sentinel.game.session.ConversationMemory
import br.com.sentinel.game.session.GameSession
import br.com.sentinel.game.session.MemoryMessage
import br.com.sentinel.game.session.NpcId
import br.com.sentinel.game.session.SessionLifecycle
import br.com.sentinel.game.session.TrustLevel
import org.springframework.stereotype.Component

@Component
class WorldStateEngine {
    fun selectNpc(session: GameSession, npcId: NpcId): GameSession {
        require(session.player != null) { "A player character is required before selecting an NPC." }
        require(session.activeMonsterEncounter == null) {
            "A wild encounter must end before selecting an NPC."
        }

        session.npcs[npcId] ?: error("Unknown NPC: ${npcId.value}.")

        return session.copy(
            lifecycle = SessionLifecycle.CONVERSATION,
            pendingTradeOffer = null,
        )
    }

    fun appendMemory(session: GameSession, npcId: NpcId, message: MemoryMessage): GameSession {
        val current = session.memories[npcId] ?: ConversationMemory()
        val trimmed = (current.messages + message).takeLast(20)

        return session.copy(memories = session.memories + (npcId to current.copy(messages = trimmed)))
    }

    fun changeTrust(session: GameSession, npcId: NpcId, delta: Int): GameSession {
        val current = session.trust[npcId]?.value ?: 0

        return session.copy(
            trust = session.trust + (npcId to TrustLevel((current + delta).coerceIn(0, 100))),
        )
    }

    fun reduceNpcAttention(session: GameSession, npcId: NpcId, amount: Int = 1): GameSession {
        val current = session.npcAttention[npcId] ?: return session

        return session.copy(
            npcAttention = session.npcAttention + (npcId to (current - amount).coerceAtLeast(0)),
        )
    }

    fun endTimeline(session: GameSession): GameSession =
        session.copy(lifecycle = SessionLifecycle.ENDED)
}
