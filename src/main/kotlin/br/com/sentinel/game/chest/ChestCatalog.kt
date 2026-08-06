package br.com.sentinel.game.chest

import br.com.sentinel.game.equipment.EquipmentCatalog
import br.com.sentinel.game.equipment.EquipmentId
import br.com.sentinel.world.WorldRegion
import org.springframework.stereotype.Component

@Component
class ChestCatalog(
    private val equipmentCatalog: EquipmentCatalog = EquipmentCatalog(),
) {
    private val chests = listOf(
        ChestDefinition(
            id = ChestId("blue-fire-rane-blade"),
            name = "Baú das Chamas Azuis",
            region = WorldRegion.BLUE_FIRE_CAVE,
            itemId = EquipmentId("rane_blade"),
            mapPosition = ChestMapPosition(left = 59, top = 74),
        ),
        ChestDefinition(
            id = ChestId("darax-elden-crossbow"),
            name = "Baú da Vigília Rubra",
            region = WorldRegion.DARAX_VILLAGE,
            itemId = EquipmentId("elden_crossbow"),
            mapPosition = ChestMapPosition(left = 35, top = 88),
        ),
    )
    private val byId = chests.associateBy { it.id }

    init {
        require(byId.size == chests.size) { "Chest ids must be unique." }
        chests.forEach { chest -> equipmentCatalog.find(chest.itemId) }
    }

    fun all(): List<ChestDefinition> = chests

    fun inRegion(region: WorldRegion): List<ChestDefinition> =
        chests.filter { it.region == region }

    fun find(id: ChestId): ChestDefinition =
        byId[id] ?: throw ChestRuleException("Baú não encontrado: ${id.value}.")
}
