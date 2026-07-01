package br.com.sentinel.game.equipment

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class EquipmentCatalogTest {
    @Test
    fun `finds equipment by id`() {
        val catalog = EquipmentCatalog(listOf(giantSword()))

        assertEquals("Giant Sword", catalog.find(EquipmentId("giant_sword")).name)
    }

    @Test
    fun `rejects duplicate equipment ids`() {
        val error = assertFailsWith<IllegalArgumentException> {
            EquipmentCatalog(listOf(giantSword(), giantSword()))
        }

        assertEquals("Equipment ids must be unique.", error.message)
    }

    @Test
    fun `rejects category incompatible with slot`() {
        val error = assertFailsWith<IllegalArgumentException> {
            EquipmentCatalog(
                listOf(
                    giantSword().copy(slot = EquipmentSlot.HELMET),
                ),
            )
        }

        assertEquals("Equipment giant_sword category SWORD is not compatible with slot HELMET.", error.message)
    }

    private fun giantSword() = EquipmentDefinition(
        id = EquipmentId("giant_sword"),
        name = "Giant Sword",
        slot = EquipmentSlot.HAND_WEAPON,
        category = EquipmentCategory.SWORD,
        rarity = EquipmentRarity.RARE,
        attackBonus = 7,
        defenseBonus = 0,
        description = "A blade too large for ordinary hands.",
        loreRef = "items.giant_sword",
    )
}
