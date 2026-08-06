package br.com.sentinel.game.theft

import br.com.sentinel.game.equipment.EquipmentCatalog
import br.com.sentinel.game.equipment.EquipmentSlot
import br.com.sentinel.game.inventory.InventoryEngine
import br.com.sentinel.game.rpg.DiceRoller
import br.com.sentinel.game.rpg.RandomDiceRoller
import br.com.sentinel.game.rpg.RpgEngine
import br.com.sentinel.game.session.GameSession
import br.com.sentinel.game.session.NpcId
import br.com.sentinel.game.session.NpcStatus
import org.springframework.stereotype.Component

@Component
class TheftEngine(
    private val diceRoller: DiceRoller = RandomDiceRoller(),
    private val rpgEngine: RpgEngine = RpgEngine(diceRoller),
    private val equipmentCatalog: EquipmentCatalog = EquipmentCatalog(),
    private val inventoryEngine: InventoryEngine = InventoryEngine(equipmentCatalog),
) {
    fun attemptSteal(session: GameSession, npcId: NpcId, slot: EquipmentSlot, confirmed: Boolean = false): TheftResult {
        val player = requireNotNull(session.player) { "A player character is required before theft." }
        val npc = session.npcs[npcId] ?: error("Unknown NPC: ${npcId.value}.")
        check(npc.status == NpcStatus.ALIVE) { "Dead NPCs cannot be stolen from." }

        val npcLoadout = session.npcEquipment[npcId] ?: error("NPC equipment not found: ${npcId.value}.")
        val equipmentId = npcLoadout.get(slot) ?: error("NPC ${npcId.value} has no equipment in slot $slot.")
        val incomingItem = equipmentCatalog.find(equipmentId)
        val currentItem = session.playerEquipment.get(slot)?.let(equipmentCatalog::find)
        if (currentItem != null && !confirmed) {
            return TheftResult(
                success = false,
                updatedSession = session,
                slot = slot,
                stolenItem = null,
                damageTaken = 0,
                playerLife = player.life.value,
                playerDied = false,
                confirmation = EquipmentTransferConfirmation(
                    slot = slot,
                    currentItem = currentItem,
                    incomingItem = incomingItem,
                ),
            )
        }

        val attention = session.npcAttention[npcId] ?: 0
        val roll = diceRoller.rollD20().also { value ->
            require(value in 1..20) { "D20 roll must be between 1 and 20." }
        }

        if (roll + player.attributes.agility + player.attributes.wisdom >= attention) {
            val updatedSession = inventoryEngine.equipObtainedItem(session, equipmentId).copy(
                npcEquipment = session.npcEquipment + (npcId to npcLoadout.equip(slot, null)),
            )

            return TheftResult(
                success = true,
                updatedSession = updatedSession,
                slot = slot,
                stolenItem = incomingItem,
                damageTaken = 0,
                playerLife = player.life.value,
                playerDied = false,
            )
        }

        val playerAttributes = equipmentCatalog.effectiveAttributes(player.attributes, session.playerEquipment)
        val npcAttributes = equipmentCatalog.effectiveAttributes(npc.attributes, npcLoadout)
        val counterattack = rpgEngine.resolveAttack(
            attacker = npcAttributes,
            defender = playerAttributes,
            defenderLife = player.life,
        )
        val updatedPlayer = player.copy(life = counterattack.remainingLife)
        val updatedSession = session.copy(player = updatedPlayer)

        return TheftResult(
            success = false,
            updatedSession = updatedSession,
            slot = slot,
            stolenItem = null,
            damageTaken = counterattack.damage,
            playerLife = updatedPlayer.life.value,
            playerDied = updatedPlayer.life.value <= 0,
        )
    }
}
