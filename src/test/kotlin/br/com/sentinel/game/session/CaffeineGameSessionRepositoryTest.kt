package br.com.sentinel.game.session

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class CaffeineGameSessionRepositoryTest {
    @Test
    fun `saves finds and deletes sessions`() {
        val repository = CaffeineGameSessionRepository()
        val session = GameSession(
            id = SessionId("s1"),
            player = null,
            npcs = emptyMap(),
            memories = emptyMap(),
            trust = emptyMap(),
            worldFlags = emptySet(),
            lifecycle = SessionLifecycle.CHARACTER_CREATION,
        )

        repository.save(session)

        assertEquals(session, repository.findById(SessionId("s1")))
        repository.delete(SessionId("s1"))
        assertNull(repository.findById(SessionId("s1")))
    }
}
