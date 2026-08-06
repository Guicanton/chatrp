package br.com.sentinel.game.loot

import br.com.sentinel.game.equipment.EquipmentCatalog
import br.com.sentinel.game.equipment.EquipmentCategory
import br.com.sentinel.game.equipment.EquipmentDefinition
import br.com.sentinel.game.equipment.EquipmentId
import br.com.sentinel.game.equipment.EquipmentLoadout
import br.com.sentinel.game.equipment.EquipmentRarity
import br.com.sentinel.game.equipment.EquipmentSlot
import br.com.sentinel.game.session.CharacterAttributes
import br.com.sentinel.game.session.ConversationMemory
import br.com.sentinel.game.session.GameSession
import br.com.sentinel.game.session.Life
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
import kotlin.test.assertNull

class LootEngineTest {
    private val npcId = NpcId("sentinel")
    private val engine = LootEngine(equipmentCatalog())

    @Test
    fun `dead npc loot moves item to player without theft roll`() {
        val result = engine.claim(session(), npcId, EquipmentSlot.HAND_WEAPON)

        assertEquals("giant_sword", result.claimedItem?.id?.value)
        assertEquals("giant_sword", result.updatedSession.playerEquipment.handWeapon?.value)
        assertNull(result.updatedSession.npcEquipment.getValue(npcId).handWeapon)
    }

    @Test
    fun `loot asks confirmation before replacing player item`() {
        val initial = session().copy(
            playerEquipment = EquipmentLoadout(handWeapon = EquipmentId("old_sword")),
        )

        val result = engine.claim(initial, npcId, EquipmentSlot.HAND_WEAPON)

        assertEquals("old_sword", result.updatedSession.playerEquipment.handWeapon?.value)
        assertEquals("giant_sword", result.updatedSession.npcEquipment.getValue(npcId).handWeapon?.value)
        assertEquals("old_sword", result.confirmation?.currentItem?.id?.value)
        assertEquals("giant_sword", result.confirmation?.incomingItem?.id?.value)
    }

    @Test
    fun `confirmed loot replaces player item stores displaced item and removes npc item`() {
        val initial = session().copy(
            playerEquipment = EquipmentLoadout(handWeapon = EquipmentId("old_sword")),
        )

        val result = engine.claim(initial, npcId, EquipmentSlot.HAND_WEAPON, confirmed = true)

        assertEquals("giant_sword", result.updatedSession.playerEquipment.handWeapon?.value)
        assertEquals(listOf("old_sword"), result.updatedSession.playerInventory.map { it.value })
        assertNull(result.updatedSession.npcEquipment.getValue(npcId).handWeapon)
    }

    @Test
    fun `alive npc cannot be looted without theft`() {
        val alive = session().copy(
            npcs = mapOf(npcId to npc(NpcStatus.ALIVE)),
        )

        val error = assertFailsWith<IllegalStateException> {
            engine.claim(alive, npcId, EquipmentSlot.HAND_WEAPON)
        }

        assertEquals("Only dead NPCs can be looted without theft.", error.message)
    }

    @Test
    fun `broken npc equipment cannot be claimed`() {
        val broken = session().copy(
            npcEquipment = mapOf(npcId to EquipmentLoadout()),
            brokenNpcEquipment = mapOf(
                npcId to mapOf(EquipmentSlot.HAND_WEAPON to EquipmentId("giant_sword")),
            ),
        )

        val error = assertFailsWith<IllegalStateException> {
            engine.claim(broken, npcId, EquipmentSlot.HAND_WEAPON)
        }

        assertEquals("Broken equipment cannot be claimed.", error.message)
        assertNull(broken.playerEquipment.handWeapon)
    }

    private fun session() = GameSession(
        id = SessionId("s1"),
        player = PlayerCharacter("Ayla", Life(20), CharacterAttributes(attack = 3, defense = 1, agility = 1, wisdom = 4)),
        npcs = mapOf(npcId to npc(NpcStatus.DEAD)),
        memories = mapOf(npcId to ConversationMemory()),
        trust = mapOf(npcId to TrustLevel(30)),
        worldFlags = emptySet(),
        lifecycle = SessionLifecycle.CONVERSATION,
        npcEquipment = mapOf(
            npcId to EquipmentLoadout(handWeapon = EquipmentId("giant_sword")),
        ),
    )

    private fun npc(status: NpcStatus) =
        NpcState(npcId, Life(if (status == NpcStatus.DEAD) 0 else 100), CharacterAttributes(5, 1, 0, 4), status)
}

private fun equipmentCatalog() = EquipmentCatalog(
    listOf(
        item("giant_sword", EquipmentSlot.HAND_WEAPON, EquipmentCategory.SWORD),
        item("old_sword", EquipmentSlot.HAND_WEAPON, EquipmentCategory.SWORD),
    ),
)

private fun item(id: String, slot: EquipmentSlot, category: EquipmentCategory) = EquipmentDefinition(
    id = EquipmentId(id),
    name = id,
    slot = slot,
    category = category,
    rarity = EquipmentRarity.RARE,
    attackBonus = 1,
    defenseBonus = 0,
    description = id,
)
