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
    private val engine = RpgEngine()

    @Test
    fun `damage is attack minus defense with zero minimum`() {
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
    fun `defender dodges when agility is greater than incoming attack`() {
        val result = engine.resolveAttack(
            attacker = attributes(attack = 3, defense = 0, agility = 0, wisdom = 0),
            defender = attributes(attack = 0, defense = 0, agility = 4, wisdom = 0),
            defenderLife = Life(100),
        )

        assertTrue(result.dodged)
        assertEquals(0, result.damage)
        assertEquals(100, result.remainingLife.value)
    }

    @Test
    fun `surviving npc counterattacks automatically`() {
        val player = PlayerCharacter("Ayla", Life(20), attributes(attack = 5, defense = 1, agility = 0, wisdom = 4))
        val npc = npc(life = 100, attributes = attributes(attack = 6, defense = 2, agility = 0, wisdom = 0))

        val result = engine.playerAttacks(player, npc, "Sword slash")

        assertEquals(3, result.playerAttack.damage)
        assertEquals(97, result.updatedNpc.life.value)
        assertEquals(5, result.npcCounterattack?.damage)
        assertEquals(15, result.updatedPlayer.life.value)
        assertFalse(result.npcDied)
        assertFalse(result.playerDied)
    }

    @Test
    fun `dead npc does not counterattack`() {
        val player = PlayerCharacter("Ayla", Life(20), attributes(attack = 120, defense = 0, agility = 0, wisdom = 4))
        val npc = npc(life = 100, attributes = attributes(attack = 6, defense = 0, agility = 0, wisdom = 0))

        val result = engine.playerAttacks(player, npc, "Fireball")

        assertTrue(result.npcDied)
        assertEquals(NpcStatus.DEAD, result.updatedNpc.status)
        assertNull(result.npcCounterattack)
    }

    @Test
    fun `player death is reported after counterattack`() {
        val player = PlayerCharacter("Ayla", Life(4), attributes(attack = 1, defense = 0, agility = 0, wisdom = 20))
        val npc = npc(life = 100, attributes = attributes(attack = 10, defense = 0, agility = 0, wisdom = 0))

        val result = engine.playerAttacks(player, npc, "Punch")

        assertTrue(result.playerDied)
        assertEquals(0, result.updatedPlayer.life.value)
    }

    private fun attributes(attack: Int, defense: Int, agility: Int, wisdom: Int) =
        CharacterAttributes(attack, defense, agility, wisdom)

    private fun npc(life: Int, attributes: CharacterAttributes) =
        NpcState(NpcId("sentinel"), Life(life), attributes, NpcStatus.ALIVE)
}
