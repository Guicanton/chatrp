package br.com.sentinel.game.inventory

import br.com.sentinel.game.equipment.EquipmentCatalog
import br.com.sentinel.game.equipment.EquipmentId
import br.com.sentinel.game.session.GameSession
import org.springframework.stereotype.Component

@Component
class InventoryEngine(
    private val equipmentCatalog: EquipmentCatalog = EquipmentCatalog(),
) {
    fun equipObtainedItem(session: GameSession, equipmentId: EquipmentId): GameSession {
        requireNotNull(session.player) { "A player character is required before obtaining equipment." }
        val incomingItem = equipmentCatalog.find(equipmentId)
        val displacedItem = session.playerEquipment.get(incomingItem.slot)

        return session.copy(
            playerEquipment = session.playerEquipment.equip(incomingItem.slot, equipmentId),
            playerInventory = displacedItem?.let(session.playerInventory::plus) ?: session.playerInventory,
        )
    }

    fun equipStoredItem(session: GameSession, equipmentId: EquipmentId): GameSession {
        requireNotNull(session.player) { "A player character is required before equipping inventory items." }
        val storedItemIndex = session.playerInventory.indexOf(equipmentId)
        check(storedItemIndex >= 0) { "Equipment is not in the player inventory: ${equipmentId.value}." }

        val storedItem = equipmentCatalog.find(equipmentId)
        val displacedItem = session.playerEquipment.get(storedItem.slot)
        val updatedInventory = session.playerInventory.toMutableList().apply {
            removeAt(storedItemIndex)
            displacedItem?.let(::add)
        }

        return session.copy(
            playerEquipment = session.playerEquipment.equip(storedItem.slot, equipmentId),
            playerInventory = updatedInventory,
        )
    }
}
