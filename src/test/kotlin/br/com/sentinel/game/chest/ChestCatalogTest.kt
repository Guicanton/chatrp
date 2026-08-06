package br.com.sentinel.game.chest

import br.com.sentinel.game.equipment.EquipmentCatalog
import br.com.sentinel.game.equipment.EquipmentId
import br.com.sentinel.game.equipment.EquipmentLoadout
import br.com.sentinel.game.equipment.EquipmentRarity
import br.com.sentinel.game.session.CharacterAttributes
import br.com.sentinel.world.WorldRegion
import kotlin.test.Test
import kotlin.test.assertEquals

class ChestCatalogTest {
    private val equipmentCatalog = EquipmentCatalog()
    private val catalog = ChestCatalog(equipmentCatalog)

    @Test
    fun `blue fire cave chest has its fixed rare reward`() {
        val chest = catalog.find(ChestId("blue-fire-rane-blade"))
        val item = equipmentCatalog.find(EquipmentId("rane_blade"))

        assertEquals(WorldRegion.BLUE_FIRE_CAVE, chest.region)
        assertEquals(item.id, chest.itemId)
        assertEquals(EquipmentRarity.RARE, item.rarity)
        assertEquals(2, item.attackBonus)
        assertEquals(1, item.agilityBonus)
        assertEquals("/images/equipment/rane-blade.png", item.icon)

        val attributes = equipmentCatalog.effectiveAttributes(
            CharacterAttributes(attack = 3, defense = 2, agility = 1, wisdom = 4),
            EquipmentLoadout(handWeapon = item.id),
        )
        assertEquals(5, attributes.attack)
        assertEquals(2, attributes.agility)
    }

    @Test
    fun `Darax Village chest has its fixed Elden Crossbow reward`() {
        val chest = catalog.find(ChestId("darax-elden-crossbow"))
        val item = equipmentCatalog.find(EquipmentId("elden_crossbow"))

        assertEquals(WorldRegion.DARAX_VILLAGE, chest.region)
        assertEquals(item.id, chest.itemId)
        assertEquals(ChestMapPosition(left = 35, top = 88), chest.mapPosition)
        assertEquals(EquipmentRarity.RARE, item.rarity)
        assertEquals(1, item.attackBonus)
        assertEquals(3, item.agilityBonus)
        assertEquals("/images/equipment/elden-crossbow.png", item.icon)
    }
}
