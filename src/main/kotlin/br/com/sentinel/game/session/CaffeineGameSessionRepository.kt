package br.com.sentinel.game.session

import com.github.benmanes.caffeine.cache.Caffeine
import org.springframework.stereotype.Repository
import java.time.Duration

@Repository
class CaffeineGameSessionRepository : GameSessionRepository {
    private val cache = Caffeine.newBuilder()
        .expireAfterAccess(Duration.ofHours(6))
        .maximumSize(1_000)
        .build<SessionId, GameSession>()

    override fun findById(id: SessionId): GameSession? = cache.getIfPresent(id)

    override fun save(session: GameSession): GameSession {
        cache.put(session.id, session)
        return session
    }

    override fun delete(id: SessionId) {
        cache.invalidate(id)
    }
}
