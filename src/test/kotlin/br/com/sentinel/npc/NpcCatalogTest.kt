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
import br.com.sentinel.world.WorldRegion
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
    fun `loads npc region from structured npc json`() {
        val catalog = NpcCatalog()

        assertEquals(WorldRegion.THE_GATE, catalog.find(NpcId("sentinel")).region)
    }

    @Test
    fun `loads npc avatar from structured npc json`() {
        val catalog = NpcCatalog()

        assertEquals("/images/npcs/sentinel-avatar.png", catalog.find(NpcId("sentinel")).avatar)
    }

    @Test
    fun `loads npc summaries from structured npc json`() {
        val catalog = NpcCatalog()

        assertEquals(
            "Uma vigia antiga entre mundos, imovel por dever e pesada pelo silencio do portao.",
            catalog.find(NpcId("sentinel")).summary,
        )
        assertEquals(
            "Um bardo de sorriso facil e alma ferida, carregando musica onde a arena so espera sangue.",
            catalog.find(NpcId("ivann")).summary,
        )
        assertEquals(
            "Um rei cercado por ouro e distancia, tentando mudar Mondeos sem aprender a se aproximar do povo.",
            catalog.find(NpcId("kampola")).summary,
        )
        assertEquals(
            "Um anfitriao morto-vivo de riso quebrado, ainda preso a piada que lhe tomou a corte e a vida.",
            catalog.find(NpcId("felicio")).summary,
        )
    }

    @Test
    fun `loads npc life from structured npc json`() {
        val catalog = NpcCatalog()

        assertEquals(100, catalog.find(NpcId("sentinel")).life)
        assertEquals(60, catalog.find(NpcId("ivann")).life)
        assertEquals(120, catalog.find(NpcId("kampola")).life)
        assertEquals(50, catalog.find(NpcId("felicio")).life)
        assertEquals(40, catalog.find(NpcId("orc_shakam")).life)
        assertEquals(NpcKind.MONSTER, catalog.find(NpcId("orc_shakam")).kind)
    }

    @Test
    fun `loads npc experience rewards from structured npc json`() {
        val catalog = NpcCatalog()

        assertEquals(800, catalog.find(NpcId("sentinel")).experienceReward)
        assertEquals(400, catalog.find(NpcId("ivann")).experienceReward)
        assertEquals(1500, catalog.find(NpcId("kampola")).experienceReward)
        assertEquals(200, catalog.find(NpcId("felicio")).experienceReward)
    }

    @Test
    fun `loads independent npc map positions from structured npc json`() {
        val catalog = NpcCatalog()

        assertEquals(NpcMapPosition(left = 52, top = 88), catalog.find(NpcId("sentinel")).mapPosition)
        assertEquals(NpcMapPosition(left = 60, top = 190), catalog.find(NpcId("ivann")).mapPosition)
        assertEquals(NpcMapPosition(left = 54, top = 48), catalog.find(NpcId("kampola")).mapPosition)
        assertEquals(NpcMapPosition(left = 58, top = 56), catalog.find(NpcId("felicio")).mapPosition)
    }

    @Test
    fun `loads ivann in mortem selium with bard equipment`() {
        val catalog = NpcCatalog()
        val ivann = catalog.find(NpcId("ivann"))

        assertEquals("Ivann, o Bardo", ivann.name)
        assertEquals(WorldRegion.MORTEM_SELIUM, ivann.region)
        assertEquals("/images/npcs/ivann-avatar.png", ivann.avatar)
        assertEquals(EquipmentId("violence_lute"), ivann.equipment.handWeapon)
        assertEquals(EquipmentId("scratched_leather_shield"), ivann.equipment.shield)
    }

    @Test
    fun `loads Athoz in Triplex Pharum with wolf equipment`() {
        val athoz = NpcCatalog().find(NpcId("athoz"))

        assertEquals("Athoz, Senhor dos Lobos", athoz.name)
        assertEquals(WorldRegion.TRIPLE_LIGHTHOUSE, athoz.region)
        assertEquals("/images/npcs/athoz-avatar.png", athoz.avatar)
        assertEquals(130, athoz.life)
        assertEquals(1050, athoz.experienceReward)
        assertEquals(12, athoz.initialTrust)
        assertEquals(42, athoz.attention)
        assertEquals(CharacterAttributes(attack = 4, defense = 4, agility = 3, wisdom = 4), athoz.attributes)
        assertEquals(EquipmentId("bright_sword"), athoz.equipment.handWeapon)
        assertEquals(EquipmentId("wolf_sigil_shield"), athoz.equipment.shield)
        assertEquals(EquipmentId("wolf_pelt_mantle"), athoz.equipment.armor)
        assertEquals(EquipmentId("wolf_vigil_eyepatch"), athoz.equipment.helmet)
        assertEquals(NpcMapPosition(left = 68, top = 126), athoz.mapPosition)
    }

    @Test
    fun `loads Shawbler in Misty Forest with druid equipment`() {
        val shawbler = NpcCatalog().find(NpcId("shawbler"))

        assertEquals("Shawbler, Senhor da Floresta", shawbler.name)
        assertEquals(WorldRegion.MISTY_FOREST, shawbler.region)
        assertEquals("/images/npcs/shawbler-avatar.png", shawbler.avatar)
        assertEquals("Floresta Nevoeira", shawbler.location)
        assertEquals(70, shawbler.life)
        assertEquals(650, shawbler.experienceReward)
        assertEquals(16, shawbler.initialTrust)
        assertEquals(36, shawbler.attention)
        assertEquals(CharacterAttributes(attack = 4, defense = 2, agility = 3, wisdom = 9), shawbler.attributes)
        assertEquals(EquipmentId("emerald_heart_staff"), shawbler.equipment.handWeapon)
        assertEquals(EquipmentId("verdant_druid_mantle"), shawbler.equipment.armor)
        assertEquals(EquipmentId("elder_mage_skirts"), shawbler.equipment.legs)
        assertEquals(EquipmentId("silver_grove_circlet"), shawbler.equipment.helmet)
        assertEquals(NpcMapPosition(left = 50, top = 48), shawbler.mapPosition)
    }

    @Test
    fun `loads Kawe in Darax Village with rebel equipment`() {
        val kawe = NpcCatalog().find(NpcId("kawe"))

        assertEquals("Kawe, o Propagador", kawe.name)
        assertEquals(WorldRegion.DARAX_VILLAGE, kawe.region)
        assertEquals("/images/npcs/kawe-avatar.png", kawe.avatar)
        assertEquals("Darax Village", kawe.location)
        assertEquals(80, kawe.life)
        assertEquals(750, kawe.experienceReward)
        assertEquals(20, kawe.initialTrust)
        assertEquals(35, kawe.attention)
        assertEquals(CharacterAttributes(attack = 5, defense = 2, agility = 3, wisdom = 7), kawe.attributes)
        assertEquals(EquipmentId("crimson_knot_scythe"), kawe.equipment.handWeapon)
        assertEquals(EquipmentId("red_vanguard_mantle"), kawe.equipment.armor)
        assertEquals(EquipmentId("dune_pilgrim_skirts"), kawe.equipment.legs)
        assertEquals(EquipmentId("sunseal_turban"), kawe.equipment.helmet)
        assertEquals(NpcMapPosition(left = 46, top = 96), kawe.mapPosition)
    }

    @Test
    fun `loads rei kampola in capital omnis with royal equipment`() {
        val catalog = NpcCatalog()
        val kampola = catalog.find(NpcId("kampola"))

        assertEquals("Rei Kampola", kampola.name)
        assertEquals(WorldRegion.CAPITAL_OMNIS, kampola.region)
        assertEquals("/images/npcs/kampola-avatar.png", kampola.avatar)
        assertEquals("Capital Omnis", kampola.location)
        assertEquals(18, kampola.initialTrust)
        assertEquals(46, kampola.attention)
        assertEquals(CharacterAttributes(attack = 6, defense = 4, agility = 2, wisdom = 8), kampola.attributes)
        assertEquals(EquipmentId("warlord_sword"), kampola.equipment.handWeapon)
        assertEquals(EquipmentId("royal_shield"), kampola.equipment.shield)
        assertEquals(EquipmentId("crown_legs"), kampola.equipment.legs)
        assertEquals(EquipmentId("imperial_helmet"), kampola.equipment.helmet)
    }

    @Test
    fun `loads jester felicio in cemyther with undead jester equipment`() {
        val catalog = NpcCatalog()
        val felicio = catalog.find(NpcId("felicio"))

        assertEquals("Jester Felicio", felicio.name)
        assertEquals(WorldRegion.CEMYTHER, felicio.region)
        assertEquals("/images/npcs/felicio-avatar.png", felicio.avatar)
        assertEquals("Cemyther", felicio.location)
        assertEquals(38, felicio.initialTrust)
        assertEquals(29, felicio.attention)
        assertEquals(CharacterAttributes(attack = 2, defense = 2, agility = 3, wisdom = 5), felicio.attributes)
        assertEquals(EquipmentId("bone_axe"), felicio.equipment.handWeapon)
        assertEquals(EquipmentId("undead_shield"), felicio.equipment.shield)
        assertEquals(EquipmentId("jester_legs"), felicio.equipment.legs)
        assertEquals(EquipmentId("jester_helmet"), felicio.equipment.helmet)
    }

    @Test
    fun `loads Perigous as Capital Omnis merchant with personal equipment`() {
        val perigous = NpcCatalog().find(NpcId("perigous"))

        assertEquals(NpcKind.MERCHANT, perigous.kind)
        assertEquals(WorldRegion.CAPITAL_OMNIS, perigous.region)
        assertEquals("/images/npcs/perigous-avatar.png", perigous.avatar)
        assertEquals(EquipmentId("gilded_merchant_dagger"), perigous.equipment.handWeapon)
        assertEquals(EquipmentId("coinbound_buckler"), perigous.equipment.shield)
        assertEquals(EquipmentId("azure_brocade_coat"), perigous.equipment.armor)
        assertEquals(EquipmentId("ledgerkeeper_legs"), perigous.equipment.legs)
        assertEquals(
            listOf(
                "fire_sword",
                "brute_axe",
                "magician_club",
                "holy_spear",
                "double_knife",
                "wand_of_decay",
                "dragon_armor",
                "simbyan_legs",
            ),
            perigous.inventory.map { it.value },
        )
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
    fun `rejects npc life that is not positive`() {
        val error = assertFailsWith<IllegalArgumentException> {
            NpcCatalog(listOf(sentinel().copy(life = 0)), equipmentCatalog())
        }

        assertEquals("NPC sentinel life must be greater than zero.", error.message)
    }

    @Test
    fun `rejects negative npc experience reward`() {
        val error = assertFailsWith<IllegalArgumentException> {
            NpcCatalog(listOf(sentinel().copy(experienceReward = -1)), equipmentCatalog())
        }

        assertEquals("NPC sentinel experience reward must not be negative.", error.message)
    }

    @Test
    fun `rejects blank npc summary`() {
        val error = assertFailsWith<IllegalArgumentException> {
            NpcCatalog(listOf(sentinel().copy(summary = " ")), equipmentCatalog())
        }

        assertEquals("NPC sentinel summary must not be blank.", error.message)
    }

    @Test
    fun `rejects avatar outside npc images folder`() {
        val error = assertFailsWith<IllegalArgumentException> {
            NpcCatalog(listOf(sentinel().copy(avatar = "/images/other/sentinel.png")), equipmentCatalog())
        }

        assertEquals("NPC sentinel avatar must be stored under /images/npcs/.", error.message)
    }

    @Test
    fun `rejects npc map position outside map canvas range`() {
        val error = assertFailsWith<IllegalArgumentException> {
            NpcCatalog(listOf(sentinel().copy(mapPosition = NpcMapPosition(left = 42, top = 221))), equipmentCatalog())
        }

        assertEquals("NPC sentinel mapPosition.top must be between 0 and 220.", error.message)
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
        avatar = "/images/npcs/sentinel-avatar.png",
        location = "gate",
        summary = "Uma vigia antiga entre mundos.",
        region = WorldRegion.THE_GATE,
        life = 100,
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
