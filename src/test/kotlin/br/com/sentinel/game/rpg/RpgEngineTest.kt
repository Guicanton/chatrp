package br.com.sentinel.game.rpg

import br.com.sentinel.game.session.CharacterAttributes
import br.com.sentinel.game.session.Life
import br.com.sentinel.game.session.NpcId
import br.com.sentinel.game.session.NpcState
import br.com.sentinel.game.session.NpcStatus
import br.com.sentinel.game.session.PlayerCharacter
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class RpgEngineTest {
    @Test
    fun `damage uses d20 plus attack minus defense with zero minimum`() {
        val engine = RpgEngine(FixedDiceRoller(4))

        val result = engine.resolveAttack(
            attacker = attributes(attack = 4, defense = 0, agility = 0, wisdom = 20),
            defender = attributes(attack = 0, defense = 9, agility = 0, wisdom = 0),
            defenderLife = Life(100),
        )

        assertEquals(0, result.damage)
        assertEquals(100, result.remainingLife.value)
        assertFalse(result.dodged)
    }

    @Test
    fun `defender dodges when agility is greater than rolled attack power`() {
        val engine = RpgEngine(FixedDiceRoller(2))

        val result = engine.resolveAttack(
            attacker = attributes(attack = 3, defense = 0, agility = 0, wisdom = 0),
            defender = attributes(attack = 0, defense = 0, agility = 6, wisdom = 0),
            defenderLife = Life(100),
        )

        assertTrue(result.dodged)
        assertEquals(0, result.damage)
        assertEquals(100, result.remainingLife.value)
    }

    @Test
    fun `surviving npc counterattacks automatically`() {
        val engine = RpgEngine(FixedDiceRoller(7, 4))
        val player = PlayerCharacter("Ayla", Life(20), attributes(attack = 5, defense = 1, agility = 0, wisdom = 4))
        val npc = npc(life = 100, attributes = attributes(attack = 6, defense = 2, agility = 0, wisdom = 0))

        val result = engine.playerAttacks(player, npc, "Sword slash")

        assertEquals(10, result.playerAttack.damage)
        assertEquals(90, result.updatedNpc.life.value)
        assertEquals(9, result.npcCounterattack?.damage)
        assertEquals(11, result.updatedPlayer.life.value)
        assertFalse(result.npcDied)
        assertFalse(result.playerDied)
    }

    @Test
    fun `dead npc does not counterattack`() {
        val engine = RpgEngine(FixedDiceRoller(20))
        val player = PlayerCharacter("Ayla", Life(20), attributes(attack = 120, defense = 0, agility = 0, wisdom = 4))
        val npc = npc(life = 100, attributes = attributes(attack = 6, defense = 0, agility = 0, wisdom = 0))

        val result = engine.playerAttacks(player, npc, "Fireball")

        assertTrue(result.npcDied)
        assertEquals(NpcStatus.DEAD, result.updatedNpc.status)
        assertNull(result.npcCounterattack)
    }

    @Test
    fun `player death is reported after counterattack`() {
        val engine = RpgEngine(FixedDiceRoller(1, 1))
        val player = PlayerCharacter("Ayla", Life(4), attributes(attack = 1, defense = 0, agility = 0, wisdom = 20))
        val npc = npc(life = 100, attributes = attributes(attack = 10, defense = 0, agility = 0, wisdom = 0))

        val result = engine.playerAttacks(player, npc, "Punch")

        assertTrue(result.playerDied)
        assertEquals(0, result.updatedPlayer.life.value)
    }

    @Test
    fun `combat can use effective attributes without replacing base character attributes`() {
        val engine = RpgEngine(FixedDiceRoller(10, 1))
        val player = PlayerCharacter("Ayla", Life(20), attributes(attack = 1, defense = 1, agility = 0, wisdom = 4))
        val npc = npc(life = 100, attributes = attributes(attack = 2, defense = 1, agility = 0, wisdom = 0))

        val result = engine.playerAttacks(
            player = player,
            npc = npc,
            flavor = "Equipped strike",
            playerAttributes = attributes(attack = 8, defense = 1, agility = 0, wisdom = 4),
            npcAttributes = attributes(attack = 2, defense = 6, agility = 0, wisdom = 0),
        )

        assertEquals(12, result.playerAttack.damage)
        assertEquals(1, result.updatedPlayer.attributes.attack)
        assertEquals(2, result.updatedNpc.attributes.attack)
    }

    private fun attributes(attack: Int, defense: Int, agility: Int, wisdom: Int) =
        CharacterAttributes(attack, defense, agility, wisdom)

    private fun npc(life: Int, attributes: CharacterAttributes) =
        NpcState(NpcId("sentinel"), Life(life), attributes, NpcStatus.ALIVE)

    private class FixedDiceRoller(private vararg val rolls: Int) : DiceRoller {
        private var index = 0

        override fun rollD20(): Int {
            val roll = rolls.getOrElse(index) { rolls.last() }
            index += 1
            return roll
        }
    }
}
