package br.com.sentinel.game.item

import br.com.sentinel.game.equipment.EquipmentRarity
import br.com.sentinel.game.session.CharacterAttributes
import br.com.sentinel.game.session.GameSession
import br.com.sentinel.game.session.Life
import br.com.sentinel.game.session.PlayerCharacter
import br.com.sentinel.game.session.SessionId
import br.com.sentinel.game.session.SessionLifecycle
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class ConsumableItemEngineTest {
    private val hamFood = ItemDefinition(
        id = ItemId("ham_food"),
        name = "Ham Food",
        category = ItemCategory.FOOD,
        rarity = EquipmentRarity.COMMON,
        description = "Restaura vida.",
        icon = "/images/items/ham-food.png",
        healing = HealingEffect(minHitPoints = 1, maxHitPoints = 4),
    )

    @Test
    fun `consumes one ham and restores a deterministic amount of life`() {
        val engine = ConsumableItemEngine(ItemCatalog(listOf(hamFood))) { from, until ->
            assertEquals(1, from)
            assertEquals(5, until)
            4
        }

        val result = engine.consume(session(life = 40, quantity = 2), hamFood.id)

        assertEquals(44, result.updatedSession.player?.life?.value)
        assertEquals(1, result.updatedSession.playerItems[hamFood.id])
        assertEquals(4, result.restoredHitPoints)
        assertEquals(1, result.remainingQuantity)
    }

    @Test
    fun `healing never exceeds maximum life and removes the last ham`() {
        val engine = ConsumableItemEngine(ItemCatalog(listOf(hamFood))) { _, _ -> 4 }

        val result = engine.consume(session(life = 59, quantity = 1), hamFood.id)

        assertEquals(60, result.updatedSession.player?.life?.value)
        assertEquals(1, result.restoredHitPoints)
        assertEquals(0, result.remainingQuantity)
        assertEquals(null, result.updatedSession.playerItems[hamFood.id])
    }

    @Test
    fun `full life preserves the ham`() {
        val engine = ConsumableItemEngine(ItemCatalog(listOf(hamFood))) { _, _ -> 4 }
        val initial = session(life = 60, quantity = 2)

        val error = assertFailsWith<ItemConsumptionRuleException> {
            engine.consume(initial, hamFood.id)
        }

        assertEquals("Sua vida já está completa.", error.message)
        assertEquals(2, initial.playerItems[hamFood.id])
    }

    private fun session(life: Int, quantity: Int): GameSession =
        GameSession(
            id = SessionId("session"),
            player = PlayerCharacter(
                name = "Ayla",
                life = Life(life),
                attributes = CharacterAttributes(attack = 3, defense = 2, agility = 1, wisdom = 4),
                maxLife = Life(60),
            ),
            npcs = emptyMap(),
            memories = emptyMap(),
            trust = emptyMap(),
            worldFlags = emptySet(),
            lifecycle = SessionLifecycle.NPC_SELECTION,
            playerItems = mapOf(hamFood.id to quantity),
        )
}
