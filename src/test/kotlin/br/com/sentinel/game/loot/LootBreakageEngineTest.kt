package br.com.sentinel.game.loot

import br.com.sentinel.game.equipment.EquipmentId
import br.com.sentinel.game.equipment.EquipmentLoadout
import br.com.sentinel.game.equipment.EquipmentSlot
import br.com.sentinel.game.session.GameSession
import br.com.sentinel.game.session.Life
import br.com.sentinel.game.session.NpcId
import br.com.sentinel.game.session.NpcState
import br.com.sentinel.game.session.NpcStatus
import br.com.sentinel.game.session.SessionId
import br.com.sentinel.game.session.SessionLifecycle
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class LootBreakageEngineTest {
    private val npcId = NpcId("fallen-npc")

    @Test
    fun `destroys each defeated npc item according to its own fifty percent roll`() {
        val rolls = ArrayDeque(listOf(true, false, true, false, false))
        val engine = LootBreakageEngine { rolls.removeFirst() }
        val session = GameSession(
            id = SessionId("session"), player = null, npcs = mapOf(npcId to NpcState(npcId, Life(0), br.com.sentinel.game.session.CharacterAttributes(0, 0, 0, 0), NpcStatus.DEAD)),
            memories = emptyMap(), trust = emptyMap(), worldFlags = emptySet(), lifecycle = SessionLifecycle.CONVERSATION,
            npcEquipment = mapOf(npcId to EquipmentLoadout(EquipmentId("club"), EquipmentId("shield"), EquipmentId("armor"), EquipmentId("legs"), EquipmentId("helmet"))),
        )

        val updated = engine.applyToDefeatedNpc(session, npcId)
        val loadout = updated.npcEquipment.getValue(npcId)

        assertNull(loadout.handWeapon)
        assertEquals(EquipmentId("shield"), loadout.shield)
        assertNull(loadout.armor)
        assertEquals(EquipmentId("legs"), loadout.legs)
        assertEquals(EquipmentId("helmet"), loadout.helmet)
        assertEquals(
            mapOf(
                EquipmentSlot.HAND_WEAPON to EquipmentId("club"),
                EquipmentSlot.ARMOR to EquipmentId("armor"),
            ),
            updated.brokenNpcEquipment.getValue(npcId),
        )
    }
}
