package br.com.sentinel.game.trade

import br.com.sentinel.game.equipment.EquipmentCatalog
import br.com.sentinel.game.equipment.EquipmentId
import br.com.sentinel.game.equipment.EquipmentLoadout
import br.com.sentinel.game.session.CharacterAttributes
import br.com.sentinel.game.session.GameSession
import br.com.sentinel.game.session.GoldCoins
import br.com.sentinel.game.session.Life
import br.com.sentinel.game.session.NpcId
import br.com.sentinel.game.session.NpcState
import br.com.sentinel.game.session.NpcStatus
import br.com.sentinel.game.session.PlayerCharacter
import br.com.sentinel.game.session.SessionId
import br.com.sentinel.game.session.SessionLifecycle
import br.com.sentinel.npc.NpcCatalog
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

class MerchantTradeEngineTest {
    private val catalog = EquipmentCatalog()
    private val engine = MerchantTradeEngine(catalog)
    private val merchant = NpcCatalog().find(NpcId("perigous"))

    @Test
    fun `offer uses catalog value and remembers equipped source`() {
        val result = engine.offer(
            session().copy(playerEquipment = EquipmentLoadout(handWeapon = EquipmentId("giant_sword"))),
            merchant,
            EquipmentId("giant_sword"),
        )

        assertEquals(MerchantTradeStatus.OFFERED, result.status)
        assertEquals(TradeItemSource.EQUIPPED, result.offer?.source)
        assertEquals(1650, result.offer?.goldValue)
        assertEquals(result.offer, result.updatedSession.pendingTradeOffer)
        assertEquals(0, result.updatedSession.goldCoins.value)
    }

    @Test
    fun `accept transfers equipped item to merchant and credits gold once`() {
        val offered = engine.offer(
            session().copy(playerEquipment = EquipmentLoadout(handWeapon = EquipmentId("giant_sword"))),
            merchant,
            EquipmentId("giant_sword"),
        ).updatedSession

        val sold = engine.accept(offered, merchant)

        assertEquals(MerchantTradeStatus.SOLD, sold.status)
        assertNull(sold.updatedSession.playerEquipment.handWeapon)
        assertEquals(1650, sold.updatedSession.goldCoins.value)
        assertEquals(listOf(EquipmentId("giant_sword")), sold.updatedSession.merchantInventories[merchant.id])
        assertNull(sold.updatedSession.pendingTradeOffer)
        assertFailsWith<IllegalArgumentException> { engine.accept(sold.updatedSession, merchant) }
    }

    @Test
    fun `accept removes only one matching inventory item`() {
        val initial = session().copy(
            playerInventory = listOf(EquipmentId("bone_axe"), EquipmentId("bone_axe")),
        )
        val offered = engine.offer(initial, merchant, EquipmentId("bone_axe")).updatedSession

        val sold = engine.accept(offered, merchant)

        assertEquals(listOf(EquipmentId("bone_axe")), sold.updatedSession.playerInventory)
        assertEquals(780, sold.updatedSession.goldCoins.value)
    }

    @Test
    fun `explicit inventory source sells stored copy when identical item is equipped`() {
        val itemId = EquipmentId("bone_axe")
        val initial = session().copy(
            playerEquipment = EquipmentLoadout(handWeapon = itemId),
            playerInventory = listOf(itemId),
        )
        val offered = engine.offer(initial, merchant, itemId, TradeItemSource.INVENTORY).updatedSession

        val sold = engine.accept(offered, merchant)

        assertEquals(itemId, sold.updatedSession.playerEquipment.handWeapon)
        assertEquals(emptyList(), sold.updatedSession.playerInventory)
        assertEquals(780, sold.updatedSession.goldCoins.value)
    }

    @Test
    fun `decline preserves ownership and clears proposal`() {
        val initial = session().copy(playerInventory = listOf(EquipmentId("royal_shield")))
        val offered = engine.offer(initial, merchant, EquipmentId("royal_shield")).updatedSession

        val declined = engine.decline(offered, merchant)

        assertEquals(MerchantTradeStatus.DECLINED, declined.status)
        assertEquals(initial.playerInventory, declined.updatedSession.playerInventory)
        assertEquals(0, declined.updatedSession.goldCoins.value)
        assertNull(declined.updatedSession.pendingTradeOffer)
    }

    @Test
    fun `textual ok accepts a pending offer`() {
        val offered = engine.offer(
            session().copy(playerInventory = listOf(EquipmentId("green_feather_hat"))),
            merchant,
            EquipmentId("green_feather_hat"),
        ).updatedSession

        val result = engine.resolveReply(offered, merchant, "OK!")

        assertEquals(MerchantTradeStatus.SOLD, result?.status)
        assertEquals(110, result?.updatedSession?.goldCoins?.value)
    }

    @Test
    fun `cannot offer equipment the player does not own`() {
        assertFailsWith<IllegalArgumentException> {
            engine.offer(session(), merchant, EquipmentId("giant_sword"))
        }
    }

    @Test
    fun `purchase offer uses merchant stock without exposing personal equipment`() {
        val initial = session().copy(
            merchantInventories = mapOf(merchant.id to listOf(EquipmentId("fire_sword"))),
        )

        val result = engine.offerPurchase(initial, merchant, EquipmentId("fire_sword"))

        assertEquals(MerchantTradeStatus.OFFERED, result.status)
        assertEquals(TradeDirection.BUY_FROM_MERCHANT, result.offer?.direction)
        assertEquals(TradeItemSource.MERCHANT_INVENTORY, result.offer?.source)
        assertEquals(3200, result.offer?.goldValue)
        assertFailsWith<IllegalArgumentException> {
            engine.offerPurchase(initial, merchant, EquipmentId("gilded_merchant_dagger"))
        }
    }

    @Test
    fun `accept purchase debits gold removes one stock unit and stores item in player bag`() {
        val itemId = EquipmentId("brute_axe")
        val initial = session().copy(
            goldCoins = GoldCoins(3000),
            merchantInventories = mapOf(merchant.id to listOf(itemId, itemId)),
        )
        val offered = engine.offerPurchase(initial, merchant, itemId).updatedSession

        val purchased = engine.accept(offered, merchant)

        assertEquals(MerchantTradeStatus.PURCHASED, purchased.status)
        assertEquals(900, purchased.updatedSession.goldCoins.value)
        assertEquals(listOf(itemId), purchased.updatedSession.merchantInventories[merchant.id])
        assertEquals(listOf(itemId), purchased.updatedSession.playerInventory)
        assertNull(purchased.updatedSession.pendingTradeOffer)
    }

    @Test
    fun `purchase cannot complete without enough gold and keeps original session unchanged`() {
        val itemId = EquipmentId("holy_spear")
        val initial = session().copy(
            goldCoins = GoldCoins(100),
            merchantInventories = mapOf(merchant.id to listOf(itemId)),
        )
        val offered = engine.offerPurchase(initial, merchant, itemId).updatedSession

        assertFailsWith<IllegalArgumentException> { engine.accept(offered, merchant) }
        assertEquals(100, offered.goldCoins.value)
        assertEquals(listOf(itemId), offered.merchantInventories[merchant.id])
        assertEquals(emptyList(), offered.playerInventory)
    }

    @Test
    fun `textual ok accepts purchase and decline preserves merchant stock`() {
        val itemId = EquipmentId("magician_club")
        val initial = session().copy(
            goldCoins = GoldCoins(3000),
            merchantInventories = mapOf(merchant.id to listOf(itemId)),
        )
        val declinedOffer = engine.offerPurchase(initial, merchant, itemId).updatedSession
        val declined = engine.decline(declinedOffer, merchant)

        assertEquals(MerchantTradeStatus.DECLINED, declined.status)
        assertEquals(listOf(itemId), declined.updatedSession.merchantInventories[merchant.id])
        assertEquals(3000, declined.updatedSession.goldCoins.value)

        val acceptedOffer = engine.offerPurchase(declined.updatedSession, merchant, itemId).updatedSession
        val purchased = engine.resolveReply(acceptedOffer, merchant, "OK!")

        assertEquals(MerchantTradeStatus.PURCHASED, purchased?.status)
        assertEquals(400, purchased?.updatedSession?.goldCoins?.value)
        assertEquals(listOf(itemId), purchased?.updatedSession?.playerInventory)
    }

    private fun session(): GameSession =
        GameSession(
            id = SessionId("session"),
            player = PlayerCharacter("Ayla", Life(60), CharacterAttributes(3, 2, 1, 4)),
            npcs = mapOf(
                merchant.id to NpcState(merchant.id, Life(merchant.life), merchant.attributes, NpcStatus.ALIVE),
            ),
            memories = emptyMap(),
            trust = emptyMap(),
            worldFlags = emptySet(),
            lifecycle = SessionLifecycle.CONVERSATION,
        )
}
