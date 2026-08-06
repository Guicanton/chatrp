package br.com.sentinel.game.item

import br.com.sentinel.game.equipment.EquipmentRarity
import kotlin.io.path.Path
import kotlin.io.path.readBytes
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ItemCatalogTest {
    @Test
    fun `loads ham food as a common non equipment item`() {
        val item = ItemCatalog().find(ItemId("ham_food"))

        assertEquals("Ham Food", item.name)
        assertEquals(ItemCategory.FOOD, item.category)
        assertEquals(EquipmentRarity.COMMON, item.rarity)
        assertEquals("/images/items/ham-food.png", item.icon)
        assertEquals(1, item.healing?.minHitPoints)
        assertEquals(4, item.healing?.maxHitPoints)
    }

    @Test
    fun `loads ruby loot materials with their configured values`() {
        val catalog = ItemCatalog()
        val ruby = catalog.find(ItemId("raw_red_ruby"))
        val greaterRuby = catalog.find(ItemId("greater_red_ruby"))

        assertEquals(ItemCategory.MATERIAL, ruby.category)
        assertEquals(20, ruby.goldValue)
        assertEquals("/images/items/raw-red-ruby.png", ruby.icon)
        assertEquals(ItemCategory.MATERIAL, greaterRuby.category)
        assertEquals(50, greaterRuby.goldValue)
        assertEquals("/images/items/greater-red-ruby.png", greaterRuby.icon)
    }

    @Test
    fun `ham food sprite is committed as a production png`() {
        val bytes = Path("src/main/resources/static/images/items/ham-food.png").readBytes()

        assertTrue(bytes.size > 10_000)
        assertEquals(byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47).toList(), bytes.copyOfRange(0, 4).toList())
    }

    @Test
    fun `ruby loot sprites are committed as production pngs`() {
        listOf("raw-red-ruby.png", "greater-red-ruby.png").forEach { fileName ->
            val bytes = Path("src/main/resources/static/images/items/$fileName").readBytes()

            assertTrue(bytes.size > 10_000, "$fileName must contain a production asset.")
            assertEquals(byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47).toList(), bytes.copyOfRange(0, 4).toList())
        }
    }
}
