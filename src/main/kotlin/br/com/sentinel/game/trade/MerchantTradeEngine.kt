package br.com.sentinel.game.trade

import br.com.sentinel.game.equipment.EquipmentCatalog
import br.com.sentinel.game.equipment.EquipmentId
import br.com.sentinel.game.session.GameSession
import br.com.sentinel.game.session.GoldCoins
import br.com.sentinel.game.session.NpcId
import br.com.sentinel.game.session.NpcStatus
import br.com.sentinel.npc.NpcDefinition
import br.com.sentinel.npc.NpcKind
import org.springframework.stereotype.Component
import java.text.Normalizer

@Component
class MerchantTradeEngine(
    private val equipmentCatalog: EquipmentCatalog = EquipmentCatalog(),
) {
    fun offer(
        session: GameSession,
        merchant: NpcDefinition,
        itemId: EquipmentId,
        preferredSource: TradeItemSource? = null,
    ): MerchantTradeResult {
        validateMerchant(session, merchant)
        val definition = equipmentCatalog.find(itemId)
        val equippedSlot = session.playerEquipment.entries().firstOrNull { (_, id) -> id == itemId }?.first
        val inInventory = itemId in session.playerInventory
        val source = preferredSource ?: if (equippedSlot != null) TradeItemSource.EQUIPPED else TradeItemSource.INVENTORY
        when (source) {
            TradeItemSource.EQUIPPED -> require(equippedSlot != null) {
                "Equipment is not equipped: ${itemId.value}."
            }
            TradeItemSource.INVENTORY -> require(inInventory) {
                "Equipment is not in the player inventory: ${itemId.value}."
            }
            TradeItemSource.MERCHANT_INVENTORY -> error("Use offerPurchase for merchant inventory items.")
        }
        val offer = PendingTradeOffer(
            merchantId = merchant.id,
            itemId = itemId,
            direction = TradeDirection.SELL_TO_MERCHANT,
            source = source,
            slot = if (source == TradeItemSource.EQUIPPED) requireNotNull(equippedSlot) else definition.slot,
            goldValue = definition.goldValue,
        )
        val updated = session.copy(pendingTradeOffer = offer)
        return MerchantTradeResult(
            updatedSession = updated,
            status = MerchantTradeStatus.OFFERED,
            offer = offer,
            message = "${definition.name}. Boa peca. Posso pagar ${definition.goldValue} moedas de ouro por ela.",
        )
    }

    fun offerPurchase(
        session: GameSession,
        merchant: NpcDefinition,
        itemId: EquipmentId,
    ): MerchantTradeResult {
        validateMerchant(session, merchant)
        val definition = equipmentCatalog.find(itemId)
        require(itemId in session.merchantInventories[merchant.id].orEmpty()) {
            "Equipment is not available in the merchant inventory: ${itemId.value}."
        }
        val offer = PendingTradeOffer(
            merchantId = merchant.id,
            itemId = itemId,
            direction = TradeDirection.BUY_FROM_MERCHANT,
            source = TradeItemSource.MERCHANT_INVENTORY,
            slot = definition.slot,
            goldValue = definition.goldValue,
        )
        val updated = session.copy(pendingTradeOffer = offer)
        return MerchantTradeResult(
            updatedSession = updated,
            status = MerchantTradeStatus.OFFERED,
            offer = offer,
            message = "${definition.name}. Uma arma de boa procedencia. Posso entrega-la por ${definition.goldValue} moedas de ouro.",
        )
    }

    fun accept(session: GameSession, merchant: NpcDefinition): MerchantTradeResult {
        validateMerchant(session, merchant)
        val offer = requirePendingOffer(session, merchant.id)
        return when (offer.direction) {
            TradeDirection.SELL_TO_MERCHANT -> acceptSale(session, merchant, offer)
            TradeDirection.BUY_FROM_MERCHANT -> acceptPurchase(session, merchant, offer)
        }
    }

    private fun acceptSale(
        session: GameSession,
        merchant: NpcDefinition,
        offer: PendingTradeOffer,
    ): MerchantTradeResult {
        val definition = equipmentCatalog.find(offer.itemId)
        val updatedEquipment = when (offer.source) {
            TradeItemSource.EQUIPPED -> {
                require(session.playerEquipment.get(offer.slot) == offer.itemId) {
                    "The offered equipment is no longer equipped."
                }
                session.playerEquipment.equip(offer.slot, null)
            }
            TradeItemSource.INVENTORY -> session.playerEquipment
            TradeItemSource.MERCHANT_INVENTORY -> error("A merchant item cannot be accepted as a player sale.")
        }
        val updatedInventory = when (offer.source) {
            TradeItemSource.EQUIPPED -> session.playerInventory
            TradeItemSource.INVENTORY -> session.playerInventory.removeFirst(offer.itemId)
            TradeItemSource.MERCHANT_INVENTORY -> error("A merchant item cannot be removed from the player inventory.")
        }
        val merchantInventory = session.merchantInventories[merchant.id].orEmpty() + offer.itemId
        val updated = session.copy(
            playerEquipment = updatedEquipment,
            playerInventory = updatedInventory,
            merchantInventories = session.merchantInventories + (merchant.id to merchantInventory),
            goldCoins = GoldCoins(session.goldCoins.value + offer.goldValue),
            pendingTradeOffer = null,
        )
        return MerchantTradeResult(
            updatedSession = updated,
            status = MerchantTradeStatus.SOLD,
            offer = offer,
            message = "Negocio fechado. ${offer.goldValue} moedas por ${definition.name}; uma troca justa em Capital Omnis.",
        )
    }

    private fun acceptPurchase(
        session: GameSession,
        merchant: NpcDefinition,
        offer: PendingTradeOffer,
    ): MerchantTradeResult {
        require(offer.source == TradeItemSource.MERCHANT_INVENTORY) {
            "A purchase offer must come from the merchant inventory."
        }
        require(session.goldCoins.value >= offer.goldValue) {
            "The player does not have enough gold coins for ${offer.itemId.value}."
        }
        val definition = equipmentCatalog.find(offer.itemId)
        val merchantInventory = session.merchantInventories[merchant.id].orEmpty().removeFirst(offer.itemId)
        val updated = session.copy(
            playerInventory = session.playerInventory + offer.itemId,
            merchantInventories = session.merchantInventories + (merchant.id to merchantInventory),
            goldCoins = GoldCoins(session.goldCoins.value - offer.goldValue),
            pendingTradeOffer = null,
        )
        return MerchantTradeResult(
            updatedSession = updated,
            status = MerchantTradeStatus.PURCHASED,
            offer = offer,
            message = "Negocio fechado. ${definition.name} agora esta em sua bolsa; ${offer.goldValue} moedas mudaram de maos.",
        )
    }

    fun decline(session: GameSession, merchant: NpcDefinition): MerchantTradeResult {
        validateMerchant(session, merchant)
        val offer = requirePendingOffer(session, merchant.id)
        val definition = equipmentCatalog.find(offer.itemId)
        val message = when (offer.direction) {
            TradeDirection.SELL_TO_MERCHANT -> "Sem acordo, entao. ${definition.name} continua com voce."
            TradeDirection.BUY_FROM_MERCHANT -> "Sem acordo, entao. ${definition.name} continua na minha banca."
        }
        return MerchantTradeResult(
            updatedSession = session.copy(pendingTradeOffer = null),
            status = MerchantTradeStatus.DECLINED,
            offer = offer,
            message = message,
        )
    }

    fun resolveReply(session: GameSession, merchant: NpcDefinition, reply: String): MerchantTradeResult? {
        if (session.pendingTradeOffer?.merchantId != merchant.id) return null
        return when (reply.normalizedTradeReply()) {
            in ACCEPTED_REPLIES -> accept(session, merchant)
            in DECLINED_REPLIES -> decline(session, merchant)
            else -> null
        }
    }

    fun clearPendingOfferFor(session: GameSession, npcId: NpcId): GameSession =
        if (session.pendingTradeOffer?.merchantId == npcId) session.copy(pendingTradeOffer = null) else session

    private fun validateMerchant(session: GameSession, merchant: NpcDefinition) {
        require(session.player != null) { "A player character is required before trading." }
        require(merchant.kind == NpcKind.MERCHANT) { "NPC ${merchant.id.value} is not a merchant." }
        require(session.npcs[merchant.id]?.status == NpcStatus.ALIVE) { "A dead merchant cannot trade." }
    }

    private fun requirePendingOffer(session: GameSession, merchantId: NpcId): PendingTradeOffer =
        requireNotNull(session.pendingTradeOffer?.takeIf { it.merchantId == merchantId }) {
            "There is no pending offer for merchant ${merchantId.value}."
        }

    private fun List<EquipmentId>.removeFirst(itemId: EquipmentId): List<EquipmentId> {
        val index = indexOf(itemId)
        require(index >= 0) { "The offered equipment is no longer in the inventory." }
        return filterIndexed { currentIndex, _ -> currentIndex != index }
    }

    private fun String.normalizedTradeReply(): String =
        Normalizer.normalize(trim().lowercase(), Normalizer.Form.NFD)
            .replace("\\p{M}+".toRegex(), "")
            .replace("[^a-z ]".toRegex(), "")
            .replace("\\s+".toRegex(), " ")

    private companion object {
        val ACCEPTED_REPLIES = setOf("sim", "ok", "okay", "aceito", "fechado")
        val DECLINED_REPLIES = setOf("nao", "recuso", "cancelar", "recusar")
    }
}
