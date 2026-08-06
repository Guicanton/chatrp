package br.com.sentinel.game.inventory

import br.com.sentinel.game.equipment.EquipmentCatalog
import br.com.sentinel.game.equipment.EquipmentCategory
import br.com.sentinel.game.equipment.EquipmentDefinition
import br.com.sentinel.game.equipment.EquipmentId
import br.com.sentinel.game.equipment.EquipmentLoadout
import br.com.sentinel.game.equipment.EquipmentRarity
import br.com.sentinel.game.equipment.EquipmentSlot
import br.com.sentinel.game.session.CharacterAttributes
import br.com.sentinel.game.session.GameSession
import br.com.sentinel.game.session.Life
import br.com.sentinel.game.session.PlayerCharacter
import br.com.sentinel.game.session.SessionId
import br.com.sentinel.game.session.SessionLifecycle
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

class InventoryEngineTest {
    private val engine = InventoryEngine(equipmentCatalog())

    @Test
    fun `obtained item equips and stores displaced equipment`() {
        val session = session().copy(
            playerEquipment = EquipmentLoadout(handWeapon = EquipmentId("old_sword")),
        )

        val updated = engine.equipObtainedItem(session, EquipmentId("giant_sword"))

        assertEquals("giant_sword", updated.playerEquipment.handWeapon?.value)
        assertEquals(listOf("old_sword"), updated.playerInventory.map { it.value })
    }

    @Test
    fun `stored item swaps atomically with equipped item in the same slot`() {
        val session = session().copy(
            playerEquipment = EquipmentLoadout(handWeapon = EquipmentId("giant_sword")),
            playerInventory = listOf(EquipmentId("old_sword"), EquipmentId("shield")),
        )

        val updated = engine.equipStoredItem(session, EquipmentId("old_sword"))

        assertEquals("old_sword", updated.playerEquipment.handWeapon?.value)
        assertEquals(listOf("shield", "giant_sword"), updated.playerInventory.map { it.value })
    }

    @Test
    fun `stored item equips into an empty slot without creating an extra item`() {
        val session = session().copy(playerInventory = listOf(EquipmentId("shield")))

        val updated = engine.equipStoredItem(session, EquipmentId("shield"))

        assertEquals("shield", updated.playerEquipment.shield?.value)
        assertEquals(emptyList(), updated.playerInventory)
    }

    @Test
    fun `item outside inventory cannot be equipped through inventory action`() {
        val error = assertFailsWith<IllegalStateException> {
            engine.equipStoredItem(session(), EquipmentId("giant_sword"))
        }

        assertEquals("Equipment is not in the player inventory: giant_sword.", error.message)
        assertNull(session().playerEquipment.handWeapon)
    }

    private fun session() = GameSession(
        id = SessionId("s1"),
        player = PlayerCharacter("Ayla", Life(60), CharacterAttributes(3, 2, 1, 4)),
        npcs = emptyMap(),
        memories = emptyMap(),
        trust = emptyMap(),
        worldFlags = emptySet(),
        lifecycle = SessionLifecycle.CONVERSATION,
    )
}

private fun equipmentCatalog() = EquipmentCatalog(
    listOf(
        item("giant_sword", EquipmentSlot.HAND_WEAPON, EquipmentCategory.SWORD),
        item("old_sword", EquipmentSlot.HAND_WEAPON, EquipmentCategory.SWORD),
        item("shield", EquipmentSlot.SHIELD, EquipmentCategory.SHIELD),
    ),
)

private fun item(id: String, slot: EquipmentSlot, category: EquipmentCategory) = EquipmentDefinition(
    id = EquipmentId(id),
    name = id,
    slot = slot,
    category = category,
    rarity = EquipmentRarity.RARE,
    attackBonus = 1,
    defenseBonus = 1,
    description = id,
)
