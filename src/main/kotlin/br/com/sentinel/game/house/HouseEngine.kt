package br.com.sentinel.game.house

import br.com.sentinel.game.session.GameSession
import br.com.sentinel.game.session.GoldCoins

class HouseEngine {
    fun purchase(session: GameSession, house: HouseDefinition): HousePurchaseResult {
        requireNotNull(session.player) { "A player character is required to purchase a house." }
        if (!house.available) throw HouseRuleException("Esta propriedade não está disponível para compra.")

        session.ownedHouse?.let { owned ->
            if (owned.id == house.id) return HousePurchaseResult(session, purchased = false)
            throw HouseRuleException("Você já possui uma residência e não pode comprar outra casa.")
        }

        if (session.goldCoins.value < house.purchasePrice) {
            throw HouseRuleException(
                "Saldo insuficiente: são necessárias ${house.purchasePrice} moedas de ouro para comprar esta casa.",
            )
        }

        return HousePurchaseResult(
            updatedSession = session.copy(
                goldCoins = GoldCoins(session.goldCoins.value - house.purchasePrice),
                ownedHouse = PlayerHouse(
                    id = house.id,
                    ownerPlayerId = session.id.value,
                    currentStage = HouseStage.STAGE_1,
                ),
                citizenship = Citizenship(house.subregion.slug, house.subregion.title),
            ),
            purchased = true,
        )
    }

    fun upgrade(session: GameSession, house: HouseDefinition, targetStageValue: Int): HouseUpgradeResult {
        val owned = requireOwnership(session, house)
        val targetStage = HouseStage.fromValue(targetStageValue)

        if (targetStage == owned.currentStage) return HouseUpgradeResult(session, upgraded = false)
        if (owned.currentStage == HouseStage.STAGE_4) {
            throw HouseRuleException("A casa já está no estágio máximo.")
        }

        val nextStage = requireNotNull(owned.currentStage.next())
        if (targetStage != nextStage) {
            throw HouseRuleException("Os upgrades devem avançar apenas para o próximo estágio.")
        }

        val requirements = house.upgradeRequirements.getValue(targetStage)
        val missing = requirements.filter { requirement ->
            session.resources[requirement.resourceType].orZero() < requirement.quantity
        }
        if (missing.isNotEmpty()) {
            val description = missing.joinToString { "${it.resourceType.displayName} ${it.quantity}" }
            throw HouseRuleException("Recursos insuficientes para o upgrade: $description.")
        }

        val updatedResources = requirements.fold(session.resources) { resources, requirement ->
            resources + (requirement.resourceType to (resources[requirement.resourceType].orZero() - requirement.quantity))
        }

        return HouseUpgradeResult(
            updatedSession = session.copy(
                ownedHouse = owned.copy(currentStage = targetStage),
                resources = updatedResources,
            ),
            upgraded = true,
        )
    }

    fun canAccess(session: GameSession, house: HouseDefinition): Boolean =
        session.ownedHouse?.let { it.id == house.id && it.ownerPlayerId == session.id.value } == true

    fun requireAccess(session: GameSession, house: HouseDefinition) {
        if (!canAccess(session, house)) throw HouseRuleException("Somente o proprietário pode acessar esta casa.")
    }

    fun abandon(session: GameSession, house: HouseDefinition): GameSession {
        requireOwnership(session, house)
        return session.copy(ownedHouse = null, citizenship = null)
    }

    private fun requireOwnership(session: GameSession, house: HouseDefinition): PlayerHouse {
        val owned = session.ownedHouse
            ?: throw HouseRuleException("Você precisa comprar esta casa antes de realizar esta ação.")
        if (owned.id != house.id || owned.ownerPlayerId != session.id.value) {
            throw HouseRuleException("Somente o proprietário pode alterar esta casa.")
        }
        return owned
    }

    private fun Int?.orZero(): Int = this ?: 0
}
