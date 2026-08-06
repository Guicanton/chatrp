package br.com.sentinel.game.theft

import br.com.sentinel.game.equipment.EquipmentDefinition
import br.com.sentinel.game.equipment.EquipmentSlot
import br.com.sentinel.game.session.GameSession

data class TheftResult(
    val success: Boolean,
    val updatedSession: GameSession,
    val slot: EquipmentSlot,
    val stolenItem: EquipmentDefinition?,
    val damageTaken: Int,
    val playerLife: Int,
    val playerDied: Boolean,
    val confirmation: EquipmentTransferConfirmation? = null,
)

data class EquipmentTransferConfirmation(
    val slot: EquipmentSlot,
    val currentItem: EquipmentDefinition,
    val incomingItem: EquipmentDefinition,
)
