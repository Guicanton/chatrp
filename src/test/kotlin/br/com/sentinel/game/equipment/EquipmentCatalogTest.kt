package br.com.sentinel.game.equipment

import kotlin.io.path.Path
import kotlin.io.path.readBytes
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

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

    @Test
    fun `accepts lute as hand weapon`() {
        val catalog = EquipmentCatalog(
            listOf(
                giantSword().copy(
                    id = EquipmentId("violence_lute"),
                    name = "Violence",
                    category = EquipmentCategory.LUTE,
                ),
            ),
        )

        assertEquals(EquipmentCategory.LUTE, catalog.find(EquipmentId("violence_lute")).category)
    }

    @Test
    fun `loads kampola royal equipment from resources`() {
        val catalog = EquipmentCatalog()
        val sword = catalog.find(EquipmentId("warlord_sword"))
        val shield = catalog.find(EquipmentId("royal_shield"))
        val armor = catalog.find(EquipmentId("noble_armor"))
        val legs = catalog.find(EquipmentId("crown_legs"))
        val helmet = catalog.find(EquipmentId("imperial_helmet"))

        assertEquals("Warlord Sword", sword.name)
        assertEquals(EquipmentSlot.HAND_WEAPON, sword.slot)
        assertEquals(EquipmentCategory.SWORD, sword.category)
        assertEquals(EquipmentRarity.EPIC, sword.rarity)
        assertEquals(8, sword.attackBonus)
        assertEquals("/images/equipment/warlord-sword.webp", sword.icon)
        assertEquals("Royal Shield", shield.name)
        assertEquals(EquipmentSlot.SHIELD, shield.slot)
        assertEquals(5, shield.defenseBonus)
        assertEquals("Noble Armor", armor.name)
        assertEquals(EquipmentSlot.ARMOR, armor.slot)
        assertEquals("/images/equipment/noble-armor.png", armor.icon)
        assertEquals("Crown Legs", legs.name)
        assertEquals(EquipmentSlot.LEGS, legs.slot)
        assertEquals("/images/equipment/crown-legs.png", legs.icon)
        assertEquals("Imperial Helmet", helmet.name)
        assertEquals(EquipmentSlot.HELMET, helmet.slot)
        assertEquals("/images/equipment/imperial-helmet.webp", helmet.icon)
    }

    @Test
    fun `loads felicio undead jester equipment from resources`() {
        val catalog = EquipmentCatalog()
        val axe = catalog.find(EquipmentId("bone_axe"))
        val shield = catalog.find(EquipmentId("undead_shield"))
        val legs = catalog.find(EquipmentId("jester_legs"))
        val helmet = catalog.find(EquipmentId("jester_helmet"))

        assertEquals("Bone Axe", axe.name)
        assertEquals(EquipmentSlot.HAND_WEAPON, axe.slot)
        assertEquals(EquipmentCategory.AXE, axe.category)
        assertEquals(EquipmentRarity.RARE, axe.rarity)
        assertEquals(3, axe.attackBonus)
        assertEquals("/images/equipment/bone-axe.webp", axe.icon)
        assertEquals("Undead Shield", shield.name)
        assertEquals(EquipmentSlot.SHIELD, shield.slot)
        assertEquals(2, shield.defenseBonus)
        assertEquals("/images/equipment/undead-shield.webp", shield.icon)
        assertEquals("Jester Legs", legs.name)
        assertEquals(EquipmentSlot.LEGS, legs.slot)
        assertEquals(EquipmentCategory.LEGS, legs.category)
        assertEquals("/images/equipment/jester-legs.webp", legs.icon)
        assertEquals("Jester Helmet", helmet.name)
        assertEquals(EquipmentSlot.HELMET, helmet.slot)
        assertEquals("/images/equipment/jester-helmet.webp", helmet.icon)
    }

    @Test
    fun `loads Athoz wolf equipment from resources`() {
        val catalog = EquipmentCatalog()
        val sword = catalog.find(EquipmentId("bright_sword"))
        val shield = catalog.find(EquipmentId("wolf_sigil_shield"))
        val mantle = catalog.find(EquipmentId("wolf_pelt_mantle"))
        val eyepatch = catalog.find(EquipmentId("wolf_vigil_eyepatch"))

        assertEquals(EquipmentCategory.SWORD, sword.category)
        assertEquals(4, sword.attackBonus)
        assertEquals("/images/equipment/bright-sword.webp", sword.icon)
        assertEquals(EquipmentSlot.SHIELD, shield.slot)
        assertEquals(4, shield.defenseBonus)
        assertEquals("/images/equipment/wolf-sigil-shield.webp", shield.icon)
        assertEquals(EquipmentSlot.ARMOR, mantle.slot)
        assertEquals(4, mantle.defenseBonus)
        assertEquals("/images/equipment/wolf-pelt-mantle.webp", mantle.icon)
        assertEquals(EquipmentSlot.HELMET, eyepatch.slot)
        assertEquals(2, eyepatch.defenseBonus)
        assertEquals("/images/equipment/wolf-vigil-eyepatch.webp", eyepatch.icon)
    }

    @Test
    fun `loads Shawbler druid equipment from resources`() {
        val catalog = EquipmentCatalog()
        val staff = catalog.find(EquipmentId("emerald_heart_staff"))
        val mantle = catalog.find(EquipmentId("verdant_druid_mantle"))
        val skirts = catalog.find(EquipmentId("elder_mage_skirts"))
        val circlet = catalog.find(EquipmentId("silver_grove_circlet"))

        assertEquals(EquipmentSlot.HAND_WEAPON, staff.slot)
        assertEquals(EquipmentCategory.STAFF, staff.category)
        assertEquals(EquipmentRarity.EPIC, staff.rarity)
        assertEquals(6, staff.attackBonus)
        assertEquals("/images/equipment/emerald-heart-staff.webp", staff.icon)
        assertEquals(EquipmentSlot.ARMOR, mantle.slot)
        assertEquals(3, mantle.defenseBonus)
        assertEquals("/images/equipment/verdant-druid-mantle.webp", mantle.icon)
        assertEquals(EquipmentSlot.LEGS, skirts.slot)
        assertEquals(1, skirts.agilityBonus)
        assertEquals("/images/equipment/elder-mage-skirts.webp", skirts.icon)
        assertEquals(EquipmentSlot.HELMET, circlet.slot)
        assertEquals(1, circlet.defenseBonus)
        assertEquals("/images/equipment/silver-grove-circlet.webp", circlet.icon)
    }

    @Test
    fun `loads old weapon and shield dropped by skeletons`() {
        val catalog = EquipmentCatalog()
        val sword = catalog.find(EquipmentId("old_simple_sword"))
        val shield = catalog.find(EquipmentId("old_simple_shield"))

        assertEquals(EquipmentSlot.HAND_WEAPON, sword.slot)
        assertEquals(1, sword.attackBonus)
        assertEquals(15, sword.goldValue)
        assertEquals("/images/equipment/old-simple-sword.png", sword.icon)
        assertEquals(EquipmentSlot.SHIELD, shield.slot)
        assertEquals(1, shield.defenseBonus)
        assertEquals(20, shield.goldValue)
        assertEquals("/images/equipment/old-simple-shield.png", shield.icon)
    }

    @Test
    fun `loads Eye Helmet dropped by the beholder`() {
        val helmet = EquipmentCatalog().find(EquipmentId("eye_helmet"))

        assertEquals(EquipmentSlot.HELMET, helmet.slot)
        assertEquals(EquipmentRarity.UNCOMMON, helmet.rarity)
        assertEquals(2, helmet.defenseBonus)
        assertEquals(80, helmet.goldValue)
        assertEquals("/images/equipment/eye-helmet.png", helmet.icon)
    }

    @Test
    fun `loads Bear Coat dropped by the rare Triplex bear`() {
        val coat = EquipmentCatalog().find(EquipmentId("bear_coat"))

        assertEquals(EquipmentSlot.ARMOR, coat.slot)
        assertEquals(EquipmentCategory.ARMOR, coat.category)
        assertEquals(EquipmentRarity.UNCOMMON, coat.rarity)
        assertEquals(1, coat.defenseBonus)
        assertEquals(45, coat.goldValue)
        assertEquals("/images/equipment/bear-coat.webp", coat.icon)
    }

    @Test
    fun `loads Elden Crossbow from the Darax Village chest`() {
        val crossbow = EquipmentCatalog().find(EquipmentId("elden_crossbow"))

        assertEquals(EquipmentSlot.HAND_WEAPON, crossbow.slot)
        assertEquals(EquipmentCategory.CROSSBOW, crossbow.category)
        assertEquals(EquipmentRarity.RARE, crossbow.rarity)
        assertEquals(1, crossbow.attackBonus)
        assertEquals(3, crossbow.agilityBonus)
        assertEquals("/images/equipment/elden-crossbow.png", crossbow.icon)
    }

    @Test
    fun `loads Guard Legs dropped by Minotaur Guard and Odious Cyclops`() {
        val legs = EquipmentCatalog().find(EquipmentId("guard_legs"))

        assertEquals(EquipmentSlot.LEGS, legs.slot)
        assertEquals(EquipmentCategory.LEGS, legs.category)
        assertEquals(EquipmentRarity.UNCOMMON, legs.rarity)
        assertEquals(2, legs.defenseBonus)
        assertEquals(260, legs.goldValue)
        assertEquals("/images/equipment/guard-legs.png", legs.icon)
    }

    @Test
    fun `loads Kawe rebel equipment from resources`() {
        val catalog = EquipmentCatalog()
        val scythe = catalog.find(EquipmentId("crimson_knot_scythe"))
        val mantle = catalog.find(EquipmentId("red_vanguard_mantle"))
        val skirts = catalog.find(EquipmentId("dune_pilgrim_skirts"))
        val turban = catalog.find(EquipmentId("sunseal_turban"))

        assertEquals(EquipmentSlot.HAND_WEAPON, scythe.slot)
        assertEquals(EquipmentCategory.SCYTHE, scythe.category)
        assertEquals(EquipmentRarity.RARE, scythe.rarity)
        assertEquals(5, scythe.attackBonus)
        assertEquals("/images/equipment/crimson-knot-scythe.webp", scythe.icon)
        assertEquals(EquipmentSlot.ARMOR, mantle.slot)
        assertEquals(3, mantle.defenseBonus)
        assertEquals("/images/equipment/red-vanguard-mantle.webp", mantle.icon)
        assertEquals(EquipmentSlot.LEGS, skirts.slot)
        assertEquals(1, skirts.agilityBonus)
        assertEquals("/images/equipment/dune-pilgrim-skirts.webp", skirts.icon)
        assertEquals(EquipmentSlot.HELMET, turban.slot)
        assertEquals(1, turban.defenseBonus)
        assertEquals("/images/equipment/sunseal-turban.webp", turban.icon)
    }

    @Test
    fun `Elden Crossbow sprite is committed as a production png`() {
        val bytes = Path("src/main/resources/static/images/equipment/elden-crossbow.png").readBytes()

        assertTrue(bytes.size > 10_000)
        assertEquals(byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47).toList(), bytes.copyOfRange(0, 4).toList())
    }

    @Test
    fun `Guard Legs sprite is committed as a production png`() {
        val bytes = Path("src/main/resources/static/images/equipment/guard-legs.png").readBytes()

        assertTrue(bytes.size > 10_000)
        assertEquals(byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47).toList(), bytes.copyOfRange(0, 4).toList())
    }

    @Test
    fun `Eye Helmet sprite is committed as a production png`() {
        val bytes = Path("src/main/resources/static/images/equipment/eye-helmet.png").readBytes()

        assertTrue(bytes.size > 10_000)
        assertEquals(byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47).toList(), bytes.copyOfRange(0, 4).toList())
    }

    @Test
    fun `Bear Coat sprite is committed as a production webp`() {
        val bytes = Path("src/main/resources/static/images/equipment/bear-coat.webp").readBytes()

        assertTrue(bytes.size > 10_000)
        assertEquals("RIFF", bytes.copyOfRange(0, 4).decodeToString())
        assertEquals("WEBP", bytes.copyOfRange(8, 12).decodeToString())
    }

    @Test
    fun `Kawe equipment sprites are committed as production webp files`() {
        listOf(
            "crimson-knot-scythe.webp",
            "red-vanguard-mantle.webp",
            "dune-pilgrim-skirts.webp",
            "sunseal-turban.webp",
        ).forEach { fileName ->
            val bytes = Path("src/main/resources/static/images/equipment/$fileName").readBytes()

            assertTrue(bytes.size > 1_000)
            assertEquals("RIFF", bytes.copyOfRange(0, 4).decodeToString())
            assertEquals("WEBP", bytes.copyOfRange(8, 12).decodeToString())
        }
    }

    @Test
    fun `all resource equipment has a valid hidden gold value`() {
        val equipment = EquipmentCatalog().all()

        assertEquals(true, equipment.isNotEmpty())
        assertEquals(true, equipment.all { it.goldValue in 1..10_000 })
    }

    @Test
    fun `loads merchant dagger as a hand weapon`() {
        val dagger = EquipmentCatalog().find(EquipmentId("gilded_merchant_dagger"))

        assertEquals(EquipmentCategory.DAGGER, dagger.category)
        assertEquals(EquipmentSlot.HAND_WEAPON, dagger.slot)
        assertEquals(650, dagger.goldValue)
    }

    @Test
    fun `loads Perigous merchant stock with combat stats and prices`() {
        val catalog = EquipmentCatalog()
        val fireSword = catalog.find(EquipmentId("fire_sword"))
        val bruteAxe = catalog.find(EquipmentId("brute_axe"))
        val magicianClub = catalog.find(EquipmentId("magician_club"))
        val holySpear = catalog.find(EquipmentId("holy_spear"))
        val doubleKnife = catalog.find(EquipmentId("double_knife"))
        val wandOfDecay = catalog.find(EquipmentId("wand_of_decay"))
        val dragonArmor = catalog.find(EquipmentId("dragon_armor"))
        val simbyanLegs = catalog.find(EquipmentId("simbyan_legs"))

        assertEquals(EquipmentCategory.SWORD, fireSword.category)
        assertEquals(5, fireSword.attackBonus)
        assertEquals(3200, fireSword.goldValue)
        assertEquals("/images/equipment/fire-sword.webp", fireSword.icon)
        assertEquals(EquipmentCategory.AXE, bruteAxe.category)
        assertEquals(4, bruteAxe.attackBonus)
        assertEquals(2100, bruteAxe.goldValue)
        assertEquals(EquipmentCategory.CLUB, magicianClub.category)
        assertEquals(2, magicianClub.defenseBonus)
        assertEquals(2600, magicianClub.goldValue)
        assertEquals(EquipmentCategory.SPEAR, holySpear.category)
        assertEquals(EquipmentRarity.LEGENDARY, holySpear.rarity)
        assertEquals(4800, holySpear.goldValue)
        assertEquals(EquipmentCategory.DAGGER, doubleKnife.category)
        assertEquals(5, doubleKnife.attackBonus)
        assertEquals(3000, doubleKnife.goldValue)
        assertEquals(EquipmentCategory.WAND, wandOfDecay.category)
        assertEquals(2, wandOfDecay.defenseBonus)
        assertEquals(3800, wandOfDecay.goldValue)
        assertEquals(EquipmentSlot.ARMOR, dragonArmor.slot)
        assertEquals(EquipmentRarity.LEGENDARY, dragonArmor.rarity)
        assertEquals(6, dragonArmor.defenseBonus)
        assertEquals(7200, dragonArmor.goldValue)
        assertEquals(EquipmentSlot.LEGS, simbyanLegs.slot)
        assertEquals(3, simbyanLegs.defenseBonus)
        assertEquals(2300, simbyanLegs.goldValue)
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
