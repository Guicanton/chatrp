package br.com.sentinel.game.house

import br.com.sentinel.world.WorldRegion
import org.springframework.stereotype.Component

@Component
class HouseCatalog {
    private val houses = listOf(
        HouseDefinition(
            id = HouseId("casa-do-viajante"),
            name = "Casa do Viajante",
            subregion = WorldRegion.CAPITAL_OMNIS,
            location = "Distrito das Colinas, Capital Omnis",
            purchasePrice = 500,
            stageImages = mapOf(
                HouseStage.STAGE_1 to "/images/houses/casa-do-viajante-stage-1.png",
                HouseStage.STAGE_2 to "/images/houses/casa-do-viajante-stage-2.png",
                HouseStage.STAGE_3 to "/images/houses/casa-do-viajante-stage-3.png",
                HouseStage.STAGE_4 to "/images/houses/casa-do-viajante-stage-4.png",
            ),
            upgradeRequirements = mapOf(
                HouseStage.STAGE_2 to listOf(
                    ResourceAmount(ResourceType.WOOD, 30),
                    ResourceAmount(ResourceType.STONE, 20),
                ),
                HouseStage.STAGE_3 to listOf(
                    ResourceAmount(ResourceType.WOOD, 60),
                    ResourceAmount(ResourceType.STONE, 50),
                    ResourceAmount(ResourceType.METAL, 20),
                ),
                HouseStage.STAGE_4 to listOf(
                    ResourceAmount(ResourceType.WOOD, 100),
                    ResourceAmount(ResourceType.STONE, 100),
                    ResourceAmount(ResourceType.METAL, 50),
                ),
            ),
        ),
    )

    fun all(): List<HouseDefinition> = houses

    fun inRegion(region: WorldRegion): List<HouseDefinition> = houses.filter { it.subregion == region }

    fun find(id: HouseId): HouseDefinition =
        houses.firstOrNull { it.id == id } ?: throw HouseRuleException("Casa não encontrada: ${id.value}.")
}
