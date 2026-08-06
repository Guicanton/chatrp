package br.com.sentinel.game.chest

import br.com.sentinel.game.equipment.EquipmentCatalog
import br.com.sentinel.game.equipment.EquipmentId
import br.com.sentinel.game.session.CaffeineGameSessionRepository
import br.com.sentinel.game.session.CharacterAttributes
import br.com.sentinel.game.session.GameSession
import br.com.sentinel.game.session.Life
import br.com.sentinel.game.session.PlayerCharacter
import br.com.sentinel.game.session.SessionId
import br.com.sentinel.game.session.SessionLifecycle
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ChestServiceTest {
    private val repository = CaffeineGameSessionRepository()
    private val equipmentCatalog = EquipmentCatalog()
    private val catalog = ChestCatalog(equipmentCatalog)
    private val service = ChestService(repository, catalog, equipmentCatalog)

    @Test
    fun `opening a chest stores its item only once per session`() {
        val session = session()
        val chestId = ChestId("blue-fire-rane-blade")
        repository.save(session)

        val first = service.open(session.id, chestId)
        val second = service.open(session.id, chestId)
        val stored = requireNotNull(repository.findById(session.id))

        assertTrue(first.changed)
        assertFalse(second.changed)
        assertEquals(listOf(EquipmentId("rane_blade")), stored.playerInventory)
        assertEquals(setOf(chestId), stored.openedChestIds)
        assertTrue(service.status(session.id, chestId).opened)
    }

    @Test
    fun `different sessions can claim the same chest independently`() {
        val firstSession = session("first")
        val secondSession = session("second")
        val chestId = ChestId("blue-fire-rane-blade")
        repository.save(firstSession)
        repository.save(secondSession)

        assertTrue(service.open(firstSession.id, chestId).changed)
        assertTrue(service.open(secondSession.id, chestId).changed)
        assertEquals(listOf(EquipmentId("rane_blade")), repository.findById(firstSession.id)?.playerInventory)
        assertEquals(listOf(EquipmentId("rane_blade")), repository.findById(secondSession.id)?.playerInventory)
    }

    @Test
    fun `Darax Village chest stores Elden Crossbow only once per session`() {
        val session = session("darax-chest-session")
        val chestId = ChestId("darax-elden-crossbow")
        repository.save(session)

        assertTrue(service.open(session.id, chestId).changed)
        assertFalse(service.open(session.id, chestId).changed)
        assertEquals(listOf(EquipmentId("elden_crossbow")), repository.findById(session.id)?.playerInventory)
    }

    private fun session(id: String = "chest-session") =
        GameSession(
            id = SessionId(id),
            player = PlayerCharacter(
                name = "Raine",
                life = Life(60),
                attributes = CharacterAttributes(attack = 3, defense = 2, agility = 3, wisdom = 2),
            ),
            npcs = emptyMap(),
            memories = emptyMap(),
            trust = emptyMap(),
            worldFlags = emptySet(),
            lifecycle = SessionLifecycle.NPC_SELECTION,
        )
}
