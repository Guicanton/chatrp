package br.com.sentinel.game.chest

import br.com.sentinel.game.equipment.EquipmentDefinition
import br.com.sentinel.game.equipment.EquipmentId
import br.com.sentinel.game.session.GameSession
import br.com.sentinel.world.WorldRegion

@JvmInline
value class ChestId(val value: String)

data class ChestMapPosition(
    val left: Int,
    val top: Int,
) {
    init {
        require(left in 0..100) { "Chest map left position must be between 0 and 100." }
        require(top in 0..200) { "Chest map top position must be between 0 and 200." }
    }
}

data class ChestDefinition(
    val id: ChestId,
    val name: String,
    val region: WorldRegion,
    val itemId: EquipmentId,
    val mapPosition: ChestMapPosition,
)

data class ChestStatus(
    val chest: ChestDefinition,
    val item: EquipmentDefinition,
    val opened: Boolean,
)

data class ChestOpenResult(
    val updatedSession: GameSession,
    val changed: Boolean,
)

data class ChestOperation(
    val status: ChestStatus,
    val changed: Boolean,
    val message: String,
)

class ChestRuleException(message: String) : IllegalStateException(message)
