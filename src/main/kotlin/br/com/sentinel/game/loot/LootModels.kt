package br.com.sentinel.game.loot

import br.com.sentinel.game.equipment.EquipmentDefinition
import br.com.sentinel.game.equipment.EquipmentSlot
import br.com.sentinel.game.session.GameSession
import br.com.sentinel.game.theft.EquipmentTransferConfirmation

data class LootResult(
    val updatedSession: GameSession,
    val slot: EquipmentSlot,
    val claimedItem: EquipmentDefinition?,
    val confirmation: EquipmentTransferConfirmation? = null,
)
