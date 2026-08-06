package br.com.sentinel.game.trade

import br.com.sentinel.game.equipment.EquipmentId
import br.com.sentinel.game.equipment.EquipmentSlot
import br.com.sentinel.game.session.GameSession
import br.com.sentinel.game.session.NpcId

enum class TradeItemSource {
    EQUIPPED,
    INVENTORY,
    MERCHANT_INVENTORY,
}

enum class TradeDirection {
    SELL_TO_MERCHANT,
    BUY_FROM_MERCHANT,
}

data class PendingTradeOffer(
    val merchantId: NpcId,
    val itemId: EquipmentId,
    val direction: TradeDirection,
    val source: TradeItemSource,
    val slot: EquipmentSlot,
    val goldValue: Int,
)

enum class MerchantTradeStatus {
    OFFERED,
    SOLD,
    PURCHASED,
    DECLINED,
}

data class MerchantTradeResult(
    val updatedSession: GameSession,
    val status: MerchantTradeStatus,
    val offer: PendingTradeOffer?,
    val message: String,
)

data class MerchantTradeSummary(
    val status: MerchantTradeStatus,
    val offer: PendingTradeOffer?,
    val message: String,
    val goldCoins: Int,
)

fun MerchantTradeResult.toSummary(): MerchantTradeSummary =
    MerchantTradeSummary(
        status = status,
        offer = offer,
        message = message,
        goldCoins = updatedSession.goldCoins.value,
    )
