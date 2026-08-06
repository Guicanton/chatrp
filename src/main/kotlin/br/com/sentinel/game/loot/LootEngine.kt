package br.com.sentinel.game.loot

import br.com.sentinel.game.equipment.EquipmentCatalog
import br.com.sentinel.game.equipment.EquipmentSlot
import br.com.sentinel.game.inventory.InventoryEngine
import br.com.sentinel.game.session.GameSession
import br.com.sentinel.game.session.NpcId
import br.com.sentinel.game.session.NpcStatus
import br.com.sentinel.game.theft.EquipmentTransferConfirmation
import org.springframework.stereotype.Component

@Component
class LootEngine(
    private val equipmentCatalog: EquipmentCatalog = EquipmentCatalog(),
    private val inventoryEngine: InventoryEngine = InventoryEngine(equipmentCatalog),
) {
    fun claim(session: GameSession, npcId: NpcId, slot: EquipmentSlot, confirmed: Boolean = false): LootResult {
        requireNotNull(session.player) { "A player character is required before claiming loot." }
        val npc = session.npcs[npcId] ?: error("Unknown NPC: ${npcId.value}.")
        check(npc.status == NpcStatus.DEAD) { "Only dead NPCs can be looted without theft." }
        check(slot !in session.brokenNpcEquipment[npcId].orEmpty()) {
            "Broken equipment cannot be claimed."
        }

        val npcLoadout = session.npcEquipment[npcId] ?: error("NPC equipment not found: ${npcId.value}.")
        val equipmentId = npcLoadout.get(slot) ?: error("NPC ${npcId.value} has no loot in slot $slot.")
        val incomingItem = equipmentCatalog.find(equipmentId)
        val currentItem = session.playerEquipment.get(slot)?.let(equipmentCatalog::find)

        if (currentItem != null && !confirmed) {
            return LootResult(
                updatedSession = session,
                slot = slot,
                claimedItem = null,
                confirmation = EquipmentTransferConfirmation(
                    slot = slot,
                    currentItem = currentItem,
                    incomingItem = incomingItem,
                ),
            )
        }

        val updatedSession = inventoryEngine.equipObtainedItem(session, equipmentId).copy(
            npcEquipment = session.npcEquipment + (npcId to npcLoadout.equip(slot, null)),
        )

        return LootResult(
            updatedSession = updatedSession,
            slot = slot,
            claimedItem = incomingItem,
        )
    }
}
