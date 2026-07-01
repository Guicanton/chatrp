package br.com.sentinel.npc

import br.com.sentinel.game.equipment.EquipmentCatalog
import br.com.sentinel.game.equipment.EquipmentCategory
import br.com.sentinel.game.equipment.EquipmentDefinition
import br.com.sentinel.game.equipment.EquipmentId
import br.com.sentinel.game.equipment.EquipmentLoadout
import br.com.sentinel.game.equipment.EquipmentRarity
import br.com.sentinel.game.equipment.EquipmentSlot
import br.com.sentinel.game.session.CharacterAttributes
import br.com.sentinel.game.session.NpcId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class NpcCatalogTest {
    @Test
    fun `finds npc by content id`() {
        val catalog = NpcCatalog(listOf(sentinel()), equipmentCatalog())

        assertEquals("The Sentinel", catalog.find(NpcId("sentinel")).name)
    }

    @Test
    fun `rejects duplicate npc ids`() {
        val error = assertFailsWith<IllegalArgumentException> {
            NpcCatalog(listOf(sentinel(), sentinel()), equipmentCatalog())
        }

        assertEquals("NPC ids must be unique.", error.message)
    }

    @Test
    fun `rejects npc attention outside zero to fifty`() {
        val error = assertFailsWith<IllegalArgumentException> {
            NpcCatalog(listOf(sentinel().copy(attention = 51)), equipmentCatalog())
        }

        assertEquals("NPC attention must be between 0 and 50.", error.message)
    }

    @Test
    fun `rejects npc equipment that does not exist`() {
        val error = assertFailsWith<IllegalArgumentException> {
            NpcCatalog(
                listOf(sentinel().copy(equipment = EquipmentLoadout(handWeapon = EquipmentId("missing")))),
                equipmentCatalog(),
            )
        }

        assertEquals("NPC sentinel references unknown equipment missing.", error.message)
    }

    @Test
    fun `rejects npc equipment in wrong slot`() {
        val error = assertFailsWith<IllegalArgumentException> {
            NpcCatalog(
                listOf(sentinel().copy(equipment = EquipmentLoadout(helmet = EquipmentId("giant_sword")))),
                equipmentCatalog(),
            )
        }

        assertEquals("NPC sentinel equips giant_sword in HELMET but item slot is HAND_WEAPON.", error.message)
    }

    @Test
    fun `rejects repeated equipment between npcs`() {
        val error = assertFailsWith<IllegalArgumentException> {
            NpcCatalog(
                listOf(sentinel(), sentinel().copy(id = NpcId("warden"))),
                equipmentCatalog(),
            )
        }

        assertEquals("Equipment giant_sword is assigned to more than one NPC.", error.message)
    }

    private fun sentinel() = NpcDefinition(
        id = NpcId("sentinel"),
        name = "The Sentinel",
        portrait = "/images/npcs/sentinel.png",
        location = "gate",
        initialTrust = 30,
        attention = 40,
        attributes = CharacterAttributes(attack = 5, defense = 1, agility = 0, wisdom = 4),
        equipment = EquipmentLoadout(handWeapon = EquipmentId("giant_sword")),
    )

    private fun equipmentCatalog() = EquipmentCatalog(
        listOf(
            EquipmentDefinition(
                id = EquipmentId("giant_sword"),
                name = "Giant Sword",
                slot = EquipmentSlot.HAND_WEAPON,
                category = EquipmentCategory.SWORD,
                rarity = EquipmentRarity.RARE,
                attackBonus = 7,
                defenseBonus = 0,
                description = "A blade too large for ordinary hands.",
                loreRef = "items.giant_sword",
            ),
        ),
    )
}
