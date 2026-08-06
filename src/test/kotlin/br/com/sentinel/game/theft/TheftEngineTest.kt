package br.com.sentinel.game.theft

import br.com.sentinel.game.equipment.EquipmentCatalog
import br.com.sentinel.game.equipment.EquipmentCategory
import br.com.sentinel.game.equipment.EquipmentDefinition
import br.com.sentinel.game.equipment.EquipmentId
import br.com.sentinel.game.equipment.EquipmentLoadout
import br.com.sentinel.game.equipment.EquipmentRarity
import br.com.sentinel.game.equipment.EquipmentSlot
import br.com.sentinel.game.rpg.DiceRoller
import br.com.sentinel.game.rpg.RpgEngine
import br.com.sentinel.game.session.CharacterAttributes
import br.com.sentinel.game.session.ConversationMemory
import br.com.sentinel.game.session.GameSession
import br.com.sentinel.game.session.Life
import br.com.sentinel.game.session.NpcId
import br.com.sentinel.game.session.NpcState
import br.com.sentinel.game.session.NpcStatus
import br.com.sentinel.game.session.PlayerCharacter
import br.com.sentinel.game.session.SessionId
import br.com.sentinel.game.session.SessionLifecycle
import br.com.sentinel.game.session.TrustLevel
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class TheftEngineTest {
    private val npcId = NpcId("sentinel")

    @Test
    fun `successful theft moves item from npc to player`() {
        val engine = engine(rolls = intArrayOf(20))

        val result = engine.attemptSteal(session(attention = 10), npcId, EquipmentSlot.HAND_WEAPON)

        assertTrue(result.success)
        assertEquals("giant_sword", result.stolenItem?.id?.value)
        assertEquals(null, result.updatedSession.npcEquipment.getValue(npcId).handWeapon)
        assertEquals("giant_sword", result.updatedSession.playerEquipment.handWeapon?.value)
        assertEquals(20, result.updatedSession.player?.life?.value)
    }

    @Test
    fun `successful theft asks confirmation before replacing current player item`() {
        val engine = engine(rolls = intArrayOf(20))
        val initial = session(attention = 10).copy(
            playerEquipment = EquipmentLoadout(handWeapon = EquipmentId("old_sword")),
        )

        val result = engine.attemptSteal(initial, npcId, EquipmentSlot.HAND_WEAPON)

        assertFalse(result.success)
        assertEquals("old_sword", result.updatedSession.playerEquipment.handWeapon?.value)
        assertEquals("giant_sword", result.updatedSession.npcEquipment.getValue(npcId).handWeapon?.value)
        assertEquals("old_sword", result.confirmation?.currentItem?.id?.value)
        assertEquals("giant_sword", result.confirmation?.incomingItem?.id?.value)
    }

    @Test
    fun `confirmed theft stores current player item in inventory`() {
        val engine = engine(rolls = intArrayOf(20))
        val initial = session(attention = 10).copy(
            playerEquipment = EquipmentLoadout(handWeapon = EquipmentId("old_sword")),
        )

        val result = engine.attemptSteal(initial, npcId, EquipmentSlot.HAND_WEAPON, confirmed = true)

        assertTrue(result.success)
        assertEquals("giant_sword", result.updatedSession.playerEquipment.handWeapon?.value)
        assertEquals(listOf("old_sword"), result.updatedSession.playerInventory.map { it.value })
        assertEquals(null, result.updatedSession.npcEquipment.getValue(npcId).handWeapon)
    }

    @Test
    fun `player wisdom improves theft chance`() {
        val engine = engine(rolls = intArrayOf(1))

        val result = engine.attemptSteal(session(attention = 6), npcId, EquipmentSlot.HAND_WEAPON)

        assertTrue(result.success)
        assertEquals("giant_sword", result.updatedSession.playerEquipment.handWeapon?.value)
    }

    @Test
    fun `failed theft applies immediate npc attack damage`() {
        val engine = engine(rolls = intArrayOf(1, 4))

        val result = engine.attemptSteal(session(attention = 40), npcId, EquipmentSlot.HAND_WEAPON)

        assertFalse(result.success)
        assertNull(result.stolenItem)
        assertEquals(15, result.damageTaken)
        assertEquals(5, result.updatedSession.player?.life?.value)
        assertEquals("giant_sword", result.updatedSession.npcEquipment.getValue(npcId).handWeapon?.value)
    }

    @Test
    fun `failed theft can kill player`() {
        val engine = engine(rolls = intArrayOf(1, 20))
        val initial = session(attention = 40).copy(
            player = PlayerCharacter("Ayla", Life(5), CharacterAttributes(attack = 3, defense = 0, agility = 1, wisdom = 4)),
        )

        val result = engine.attemptSteal(initial, npcId, EquipmentSlot.HAND_WEAPON)

        assertTrue(result.playerDied)
        assertEquals(0, result.updatedSession.player?.life?.value)
    }

    private fun engine(rolls: IntArray): TheftEngine {
        val diceRoller = FixedDiceRoller(*rolls)
        return TheftEngine(
            diceRoller = diceRoller,
            rpgEngine = RpgEngine(diceRoller),
            equipmentCatalog = equipmentCatalog(),
        )
    }

    private fun session(attention: Int) = GameSession(
        id = SessionId("s1"),
        player = PlayerCharacter("Ayla", Life(20), CharacterAttributes(attack = 3, defense = 1, agility = 1, wisdom = 4)),
        npcs = mapOf(
            npcId to NpcState(npcId, Life(100), CharacterAttributes(attack = 5, defense = 1, agility = 0, wisdom = 4), NpcStatus.ALIVE),
        ),
        memories = mapOf(npcId to ConversationMemory()),
        trust = mapOf(npcId to TrustLevel(30)),
        worldFlags = emptySet(),
        lifecycle = SessionLifecycle.CONVERSATION,
        npcEquipment = mapOf(
            npcId to EquipmentLoadout(
                handWeapon = EquipmentId("giant_sword"),
                shield = EquipmentId("blessed_shield"),
            ),
        ),
        npcAttention = mapOf(npcId to attention),
    )

    private fun equipmentCatalog() = EquipmentCatalog(
        listOf(
            item("giant_sword", EquipmentSlot.HAND_WEAPON, EquipmentCategory.SWORD, attack = 7, defense = 0),
            item("old_sword", EquipmentSlot.HAND_WEAPON, EquipmentCategory.SWORD, attack = 1, defense = 0),
            item("blessed_shield", EquipmentSlot.SHIELD, EquipmentCategory.SHIELD, attack = 0, defense = 5),
        ),
    )

    private fun item(
        id: String,
        slot: EquipmentSlot,
        category: EquipmentCategory,
        attack: Int,
        defense: Int,
    ) = EquipmentDefinition(
        id = EquipmentId(id),
        name = id,
        slot = slot,
        category = category,
        rarity = EquipmentRarity.RARE,
        attackBonus = attack,
        defenseBonus = defense,
        description = id,
    )

    private class FixedDiceRoller(private vararg val rolls: Int) : DiceRoller {
        private var index = 0

        override fun rollD20(): Int {
            val roll = rolls.getOrElse(index) { rolls.last() }
            index += 1
            return roll
        }
    }
}
