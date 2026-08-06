package br.com.sentinel.lore

import br.com.sentinel.game.session.CharacterAttributes
import br.com.sentinel.game.session.GameSession
import br.com.sentinel.game.session.Life
import br.com.sentinel.game.session.NpcId
import br.com.sentinel.game.session.NpcState
import br.com.sentinel.game.session.NpcStatus
import br.com.sentinel.game.session.PlayerCharacter
import br.com.sentinel.game.session.SessionId
import br.com.sentinel.game.session.SessionLifecycle
import br.com.sentinel.game.session.TrustLevel
import kotlin.io.path.Path
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class LoreVisibilityFilterTest {
    private val filter = LoreVisibilityFilter()
    private val npcId = NpcId("sentinel")

    @Test
    fun `allows public lore when trust is high enough`() {
        assertTrue(filter.isVisible(chunk(minTrust = 30), session(trust = 30), npcId))
    }

    @Test
    fun `hides trust gated lore when trust is too low`() {
        assertFalse(filter.isVisible(chunk(minTrust = 80), session(trust = 30), npcId))
    }

    @Test
    fun `allows lore when current npc is listed in npc ids`() {
        assertTrue(filter.isVisible(chunk(npcIds = listOf("sentinel", "king")), session(trust = 30), npcId))
    }

    @Test
    fun `hides lore when current npc is not listed in npc ids`() {
        assertFalse(filter.isVisible(chunk(npcIds = listOf("king")), session(trust = 30), npcId))
    }

    @Test
    fun `allows global lore without npc restriction`() {
        assertTrue(filter.isVisible(chunk(npcId = null), session(trust = 30), npcId))
    }

    @Test
    fun `dead npc reveals no lore`() {
        assertFalse(filter.isVisible(chunk(minTrust = 0), session(trust = 100, status = NpcStatus.DEAD), npcId))
    }

    private fun chunk(
        minTrust: Int = 0,
        npcId: String? = "sentinel",
        npcIds: List<String> = emptyList(),
    ) = LoreChunk(
        id = "sentinel#1",
        title = "Sentinel",
        sourcePath = Path("sentinel.md"),
        content = "gate oath",
        ordinal = 1,
        metadata = LoreMetadata(
            "lore",
            "sentinel-oath",
            "Sentinel",
            npcId,
            "public",
            minTrust,
            listOf("gate"),
            npcIds,
        ),
    )

    private fun session(trust: Int, status: NpcStatus = NpcStatus.ALIVE) = GameSession(
        id = SessionId("s1"),
        player = PlayerCharacter("Ayla", Life(20), CharacterAttributes(3, 2, 1, 4)),
        npcs = mapOf(npcId to NpcState(npcId, Life(100), CharacterAttributes(5, 1, 0, 0), status)),
        memories = emptyMap(),
        trust = mapOf(npcId to TrustLevel(trust)),
        worldFlags = emptySet(),
        lifecycle = SessionLifecycle.CONVERSATION,
    )
}
