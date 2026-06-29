package br.com.sentinel.game.session

interface GameSessionRepository {
    fun findById(id: SessionId): GameSession?
    fun save(session: GameSession): GameSession
    fun delete(id: SessionId)
}
