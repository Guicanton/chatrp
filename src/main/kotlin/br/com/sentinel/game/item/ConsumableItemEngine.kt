package br.com.sentinel.game.item

import br.com.sentinel.game.session.GameSession
import br.com.sentinel.game.session.Life
import br.com.sentinel.game.session.SessionLifecycle
import kotlin.random.Random

fun interface HealingRandom {
    fun nextInt(from: Int, until: Int): Int
}

data class ItemConsumptionResult(
    val updatedSession: GameSession,
    val item: ItemDefinition,
    val restoredHitPoints: Int,
    val remainingQuantity: Int,
)

class ItemConsumptionRuleException(message: String) : IllegalStateException(message)

class ConsumableItemEngine(
    private val itemCatalog: ItemCatalog = ItemCatalog(),
    private val random: HealingRandom = HealingRandom { from, until -> Random.nextInt(from, until) },
) {
    fun consume(session: GameSession, itemId: ItemId): ItemConsumptionResult {
        val player = session.player
            ?: throw ItemConsumptionRuleException("Crie um personagem antes de consumir itens.")
        if (session.lifecycle == SessionLifecycle.ENDED || player.life.value <= 0) {
            throw ItemConsumptionRuleException("Um personagem derrotado não pode consumir itens.")
        }

        val quantity = session.playerItems[itemId] ?: 0
        if (quantity <= 0) {
            throw ItemConsumptionRuleException("Este item não está disponível em seu inventário.")
        }

        val item = itemCatalog.find(itemId)
        val healing = item.healing
            ?: throw ItemConsumptionRuleException("${item.name} não é um item consumível.")
        if (player.life.value >= player.maxLife.value) {
            throw ItemConsumptionRuleException("Sua vida já está completa.")
        }

        val rolledHealing = random.nextInt(healing.minHitPoints, healing.maxHitPoints + 1)
        val restoredHitPoints = minOf(rolledHealing, player.maxLife.value - player.life.value)
        val remainingQuantity = quantity - 1
        val updatedItems = if (remainingQuantity == 0) {
            session.playerItems - itemId
        } else {
            session.playerItems + (itemId to remainingQuantity)
        }
        val updatedPlayer = player.copy(life = Life(player.life.value + restoredHitPoints))
        val updatedSession = session.copy(player = updatedPlayer, playerItems = updatedItems)

        return ItemConsumptionResult(
            updatedSession = updatedSession,
            item = item,
            restoredHitPoints = restoredHitPoints,
            remainingQuantity = remainingQuantity,
        )
    }
}
