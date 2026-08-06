package br.com.sentinel.game.journey

import br.com.sentinel.game.equipment.EquipmentCatalog
import br.com.sentinel.game.equipment.EquipmentCategory
import br.com.sentinel.game.equipment.EquipmentDefinition
import br.com.sentinel.game.equipment.EquipmentId
import br.com.sentinel.game.equipment.EquipmentLoadout
import br.com.sentinel.game.equipment.EquipmentRarity
import br.com.sentinel.game.equipment.EquipmentSlot
import br.com.sentinel.game.progression.PlayerProgressionService
import br.com.sentinel.game.house.Citizenship
import br.com.sentinel.game.session.CharacterAttributes
import br.com.sentinel.game.session.Experience
import br.com.sentinel.game.session.GameSession
import br.com.sentinel.game.session.GoldCoins
import br.com.sentinel.game.session.Life
import br.com.sentinel.game.session.NpcId
import br.com.sentinel.game.session.NpcState
import br.com.sentinel.game.session.NpcStatus
import br.com.sentinel.game.session.PlayerCharacter
import br.com.sentinel.game.session.PlayerProgression
import br.com.sentinel.game.session.SessionId
import br.com.sentinel.game.session.SessionLifecycle
import kotlin.test.Test
import kotlin.test.assertEquals

class JourneySummaryServiceTest {
    private val service = JourneySummaryService(
        EquipmentCatalog(
            listOf(
                EquipmentDefinition(
                    id = EquipmentId("test_sword"),
                    name = "Test Sword",
                    slot = EquipmentSlot.HAND_WEAPON,
                    category = EquipmentCategory.SWORD,
                    rarity = EquipmentRarity.COMMON,
                    attackBonus = 2,
                    defenseBonus = 0,
                    description = "A reliable blade.",
                    goldValue = 10,
                ),
                EquipmentDefinition(
                    id = EquipmentId("stored_shield"),
                    name = "Stored Shield",
                    slot = EquipmentSlot.SHIELD,
                    category = EquipmentCategory.SHIELD,
                    rarity = EquipmentRarity.COMMON,
                    attackBonus = 0,
                    defenseBonus = 1,
                    description = "A stored shield.",
                    goldValue = 10,
                ),
            ),
        ),
        PlayerProgressionService(),
    )

    @Test
    fun `summarizes the final state and produces a deterministic journey mark`() {
        val summary = service.summarize(
            GameSession(
                id = SessionId("journey"),
                player = PlayerCharacter(
                    name = "Ayla",
                    life = Life(0),
                    maxLife = Life(60),
                    attributes = CharacterAttributes(attack = 3, defense = 2, agility = 1, wisdom = 4),
                ),
                progression = PlayerProgression(experience = Experience(130), level = 2),
                npcs = mapOf(
                    NpcId("fallen") to NpcState(
                        id = NpcId("fallen"),
                        life = Life(0),
                        attributes = CharacterAttributes(1, 1, 1, 1),
                        status = NpcStatus.DEAD,
                    ),
                    NpcId("standing") to NpcState(
                        id = NpcId("standing"),
                        life = Life(20),
                        attributes = CharacterAttributes(1, 1, 1, 1),
                        status = NpcStatus.ALIVE,
                    ),
                ),
                memories = emptyMap(),
                trust = emptyMap(),
                worldFlags = emptySet(),
                lifecycle = SessionLifecycle.ENDED,
                playerEquipment = EquipmentLoadout(handWeapon = EquipmentId("test_sword")),
                playerInventory = listOf(EquipmentId("stored_shield")),
                goldCoins = GoldCoins(35),
                citizenship = Citizenship("capital-omnis", "Capital Omnis"),
            ),
        )

        assertEquals("Ayla", summary.playerName)
        assertEquals(0, summary.life)
        assertEquals(5, summary.attack)
        assertEquals(1, summary.defeatedNpcs)
        assertEquals(1, summary.equippedItems)
        assertEquals(EquipmentId("test_sword"), summary.equipment.get(EquipmentSlot.HAND_WEAPON))
        assertEquals(1, summary.storedItems)
        assertEquals(865, summary.score)
        assertEquals("Capital Omnis", summary.citizenship)
    }
}
