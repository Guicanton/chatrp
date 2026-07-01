package br.com.sentinel.game.world

import br.com.sentinel.game.session.ConversationMemory
import br.com.sentinel.game.session.GameSession
import br.com.sentinel.game.session.MemoryMessage
import br.com.sentinel.game.session.NpcId
import br.com.sentinel.game.session.NpcStatus
import br.com.sentinel.game.session.SessionLifecycle
import br.com.sentinel.game.session.TrustLevel
import org.springframework.stereotype.Component

@Component
class WorldStateEngine {
    fun selectNpc(session: GameSession, npcId: NpcId): GameSession {
        require(session.player != null) { "A player character is required before selecting an NPC." }

        val npc = session.npcs[npcId] ?: error("Unknown NPC: ${npcId.value}.")
        check(npc.status == NpcStatus.ALIVE) { "Dead NPCs cannot be selected for conversation." }

        return session.copy(lifecycle = SessionLifecycle.CONVERSATION)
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
