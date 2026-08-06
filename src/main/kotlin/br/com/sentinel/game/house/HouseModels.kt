package br.com.sentinel.game.house

import br.com.sentinel.world.WorldRegion

@JvmInline
value class HouseId(val value: String)

enum class ResourceType(val displayName: String) {
    WOOD("Madeira"),
    STONE("Pedra"),
    METAL("Metal"),
}

data class ResourceAmount(
    val resourceType: ResourceType,
    val quantity: Int,
) {
    init {
        require(quantity >= 0) { "Resource quantity cannot be negative." }
    }
}

enum class HouseStage(val value: Int) {
    STAGE_1(1),
    STAGE_2(2),
    STAGE_3(3),
    STAGE_4(4),
    ;

    fun next(): HouseStage? = entries.firstOrNull { it.value == value + 1 }

    companion object {
        fun fromValue(value: Int): HouseStage =
            entries.firstOrNull { it.value == value }
                ?: throw HouseRuleException("Estágio de casa inválido: $value.")
    }
}

data class HouseDefinition(
    val id: HouseId,
    val name: String,
    val subregion: WorldRegion,
    val location: String,
    val purchasePrice: Int,
    val stageImages: Map<HouseStage, String>,
    val upgradeRequirements: Map<HouseStage, List<ResourceAmount>>,
    val available: Boolean = true,
) {
    init {
        require(purchasePrice >= 0) { "House purchase price cannot be negative." }
        require(stageImages.keys == HouseStage.entries.toSet()) { "Every house stage must have an image." }
        require(upgradeRequirements.keys == setOf(HouseStage.STAGE_2, HouseStage.STAGE_3, HouseStage.STAGE_4)) {
            "Upgrade requirements must be configured for stages 2, 3 and 4."
        }
    }
}

data class PlayerHouse(
    val id: HouseId,
    val ownerPlayerId: String,
    val currentStage: HouseStage = HouseStage.STAGE_1,
)

data class Citizenship(
    val subregionId: String,
    val name: String,
)

data class HousePurchaseResult(
    val updatedSession: br.com.sentinel.game.session.GameSession,
    val purchased: Boolean,
)

data class HouseUpgradeResult(
    val updatedSession: br.com.sentinel.game.session.GameSession,
    val upgraded: Boolean,
)

class HouseRuleException(message: String) : IllegalStateException(message)
