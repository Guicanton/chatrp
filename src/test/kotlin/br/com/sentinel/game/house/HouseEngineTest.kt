package br.com.sentinel.game.house

import br.com.sentinel.game.session.CharacterAttributes
import br.com.sentinel.game.session.GameSession
import br.com.sentinel.game.session.GoldCoins
import br.com.sentinel.game.session.Life
import br.com.sentinel.game.session.PlayerCharacter
import br.com.sentinel.game.session.SessionId
import br.com.sentinel.game.session.SessionLifecycle
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue

class HouseEngineTest {
    private val engine = HouseEngine()
    private val house = HouseCatalog().find(HouseId("casa-do-viajante"))

    @Test
    fun `purchase discounts 500 gold starts at stage one and grants citizenship`() {
        val result = engine.purchase(session(gold = 750), house)

        assertTrue(result.purchased)
        assertEquals(250, result.updatedSession.goldCoins.value)
        assertEquals(HouseStage.STAGE_1, result.updatedSession.ownedHouse?.currentStage)
        assertEquals("s1", result.updatedSession.ownedHouse?.ownerPlayerId)
        assertEquals("Capital Omnis", result.updatedSession.citizenship?.name)
    }

    @Test
    fun `purchase is refused without enough gold`() {
        val error = assertFailsWith<HouseRuleException> { engine.purchase(session(gold = 499), house) }
        assertTrue(error.message.orEmpty().contains("Saldo insuficiente"))
    }

    @Test
    fun `purchase is refused when player already owns another house`() {
        val current = session(gold = 900).copy(
            ownedHouse = PlayerHouse(HouseId("outra-casa"), "s1"),
        )

        assertFailsWith<HouseRuleException> { engine.purchase(current, house) }
    }

    @Test
    fun `repeated purchase is idempotent and never charges twice`() {
        val purchased = engine.purchase(session(gold = 700), house).updatedSession
        val repeated = engine.purchase(purchased, house)

        assertFalse(repeated.purchased)
        assertEquals(200, repeated.updatedSession.goldCoins.value)
        assertEquals(HouseStage.STAGE_1, repeated.updatedSession.ownedHouse?.currentStage)
    }

    @Test
    fun `only the owner can access the interior`() {
        val owner = engine.purchase(session(gold = 500), house).updatedSession
        val forgedOwner = owner.copy(ownedHouse = owner.ownedHouse?.copy(ownerPlayerId = "other-player"))

        assertTrue(engine.canAccess(owner, house))
        assertFalse(engine.canAccess(session(gold = 500), house))
        assertFailsWith<HouseRuleException> { engine.requireAccess(forgedOwner, house) }
    }

    @Test
    fun `catalog exposes the required costs for every upgrade`() {
        assertEquals(mapOf(ResourceType.WOOD to 30, ResourceType.STONE to 20), requirements(HouseStage.STAGE_2))
        assertEquals(
            mapOf(ResourceType.WOOD to 60, ResourceType.STONE to 50, ResourceType.METAL to 20),
            requirements(HouseStage.STAGE_3),
        )
        assertEquals(
            mapOf(ResourceType.WOOD to 100, ResourceType.STONE to 100, ResourceType.METAL to 50),
            requirements(HouseStage.STAGE_4),
        )
    }

    @Test
    fun `upgrade is refused without resources`() {
        val owner = engine.purchase(session(gold = 500), house).updatedSession

        assertFailsWith<HouseRuleException> { engine.upgrade(owner, house, targetStageValue = 2) }
    }

    @Test
    fun `upgrade advances one stage and discounts exactly the required resources`() {
        val owner = engine.purchase(session(gold = 500), house).updatedSession.copy(
            resources = mapOf(ResourceType.WOOD to 45, ResourceType.STONE to 24, ResourceType.METAL to 7),
        )
        val result = engine.upgrade(owner, house, targetStageValue = 2)

        assertTrue(result.upgraded)
        assertEquals(HouseStage.STAGE_2, result.updatedSession.ownedHouse?.currentStage)
        assertEquals(15, result.updatedSession.resources[ResourceType.WOOD])
        assertEquals(4, result.updatedSession.resources[ResourceType.STONE])
        assertEquals(7, result.updatedSession.resources[ResourceType.METAL])
    }

    @Test
    fun `upgrade cannot skip stages`() {
        val owner = engine.purchase(session(gold = 500), house).updatedSession.copy(
            resources = ResourceType.entries.associateWith { 1_000 },
        )

        assertFailsWith<HouseRuleException> { engine.upgrade(owner, house, targetStageValue = 3) }
    }

    @Test
    fun `repeated upgrade target is idempotent and does not consume resources twice`() {
        val owner = engine.purchase(session(gold = 500), house).updatedSession.copy(
            resources = mapOf(ResourceType.WOOD to 60, ResourceType.STONE to 40),
        )
        val upgraded = engine.upgrade(owner, house, targetStageValue = 2).updatedSession
        val repeated = engine.upgrade(upgraded, house, targetStageValue = 2)

        assertFalse(repeated.upgraded)
        assertEquals(HouseStage.STAGE_2, repeated.updatedSession.ownedHouse?.currentStage)
        assertEquals(30, repeated.updatedSession.resources[ResourceType.WOOD])
        assertEquals(20, repeated.updatedSession.resources[ResourceType.STONE])
    }

    @Test
    fun `upgrade beyond stage four is refused`() {
        val maximum = engine.purchase(session(gold = 500), house).updatedSession.copy(
            ownedHouse = PlayerHouse(house.id, "s1", HouseStage.STAGE_4),
            resources = ResourceType.entries.associateWith { 1_000 },
        )

        assertFailsWith<HouseRuleException> { engine.upgrade(maximum, house, targetStageValue = 5) }
    }

    @Test
    fun `abandoning the house also removes property citizenship`() {
        val owner = engine.purchase(session(gold = 500), house).updatedSession
        val abandoned = engine.abandon(owner, house)

        assertNull(abandoned.ownedHouse)
        assertNull(abandoned.citizenship)
    }

    private fun requirements(stage: HouseStage): Map<ResourceType, Int> =
        house.upgradeRequirements.getValue(stage).associate { it.resourceType to it.quantity }

    private fun session(gold: Int) = GameSession(
        id = SessionId("s1"),
        player = PlayerCharacter("Ayla", Life(60), CharacterAttributes(3, 2, 1, 4)),
        npcs = emptyMap(),
        memories = emptyMap(),
        trust = emptyMap(),
        worldFlags = emptySet(),
        lifecycle = SessionLifecycle.NPC_SELECTION,
        goldCoins = GoldCoins(gold),
    )
}
