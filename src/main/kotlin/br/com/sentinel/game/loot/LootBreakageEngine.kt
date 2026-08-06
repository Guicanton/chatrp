package br.com.sentinel.game.loot

import br.com.sentinel.game.session.GameSession
import br.com.sentinel.game.session.NpcId
import kotlin.random.Random

class LootBreakageEngine(
    private val roller: LootBreakRoller = RandomLootBreakRoller(),
) {
    fun applyToDefeatedNpc(session: GameSession, npcId: NpcId): GameSession {
        val loadout = session.npcEquipment[npcId] ?: return session
        val initialBrokenItems = session.brokenNpcEquipment[npcId].orEmpty()
        val (survivingLoadout, brokenItems) = loadout.entries().fold(loadout to initialBrokenItems) { state, entry ->
            val (currentLoadout, currentBrokenItems) = state
            val (slot, equipmentId) = entry
            if (roller.breaks()) {
                currentLoadout.equip(slot, null) to (currentBrokenItems + (slot to equipmentId))
            } else {
                state
            }
        }

        return session.copy(
            npcEquipment = session.npcEquipment + (npcId to survivingLoadout),
            brokenNpcEquipment = session.brokenNpcEquipment + (npcId to brokenItems),
        )
    }
}

fun interface LootBreakRoller {
    /** Returns true when the currently evaluated item is destroyed. */
    fun breaks(): Boolean
}

class RandomLootBreakRoller : LootBreakRoller {
    override fun breaks(): Boolean = Random.nextBoolean()
}
