package br.com.sentinel.game.world

import br.com.sentinel.game.session.CharacterAttributes
import br.com.sentinel.game.session.GameSession
import br.com.sentinel.game.session.Life
import br.com.sentinel.game.session.MemoryMessage
import br.com.sentinel.game.session.NpcId
import br.com.sentinel.game.session.NpcState
import br.com.sentinel.game.session.NpcStatus
import br.com.sentinel.game.session.PlayerCharacter
import br.com.sentinel.game.session.SessionId
import br.com.sentinel.game.session.SessionLifecycle
import br.com.sentinel.game.session.TrustLevel
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class WorldStateEngineTest {
    private val engine = WorldStateEngine()
    private val npcId = NpcId("sentinel")

    @Test
    fun `selects alive npc and moves session to conversation`() {
        val selected = engine.selectNpc(session(), npcId)

        assertEquals(SessionLifecycle.CONVERSATION, selected.lifecycle)
    }

    @Test
    fun `rejects conversation with dead npc`() {
        val dead = session().copy(
            npcs = mapOf(npcId to npc().copy(status = NpcStatus.DEAD, life = Life(0))),
        )

        val error = assertFailsWith<IllegalStateException> {
            engine.selectNpc(dead, npcId)
        }

        assertEquals("Dead NPCs cannot be selected for conversation.", error.message)
    }

    @Test
    fun `stores memory only for selected npc`() {
        val otherNpc = NpcId("oracle")
        val updated = engine.appendMemory(
            session(),
            npcId,
            MemoryMessage(speaker = "player", content = "Hello"),
        )

        assertEquals(1, updated.memories.getValue(npcId).messages.size)
        assertEquals(null, updated.memories[otherNpc])
    }

    @Test
    fun `trust is clamped between zero and one hundred`() {
        val high = engine.changeTrust(session(), npcId, 200)
        val low = engine.changeTrust(high, npcId, -300)

        assertEquals(100, high.trust.getValue(npcId).value)
        assertEquals(0, low.trust.getValue(npcId).value)
    }

    private fun session() = GameSession(
        id = SessionId("s1"),
        player = PlayerCharacter("Ayla", Life(20), CharacterAttributes(3, 2, 1, 4)),
        npcs = mapOf(npcId to npc()),
        memories = emptyMap(),
        trust = mapOf(npcId to TrustLevel(30)),
        worldFlags = emptySet(),
        lifecycle = SessionLifecycle.NPC_SELECTION,
    )

    private fun npc() = NpcState(npcId, Life(100), CharacterAttributes(5, 1, 0, 0), NpcStatus.ALIVE)
}
