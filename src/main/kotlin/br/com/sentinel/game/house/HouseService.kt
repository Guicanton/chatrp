package br.com.sentinel.game.house

import br.com.sentinel.game.session.GameSession
import br.com.sentinel.game.session.GameSessionRepository
import br.com.sentinel.game.session.SessionId
import org.springframework.stereotype.Service

@Service
class HouseService(
    private val repository: GameSessionRepository,
    private val catalog: HouseCatalog = HouseCatalog(),
    private val engine: HouseEngine = HouseEngine(),
) {
    fun status(sessionId: SessionId, houseId: HouseId): HouseStatus =
        status(session(sessionId), catalog.find(houseId))

    @Synchronized
    fun purchase(sessionId: SessionId, houseId: HouseId): HouseOperation {
        val house = catalog.find(houseId)
        val result = engine.purchase(session(sessionId), house)
        if (result.purchased) repository.save(result.updatedSession)
        return HouseOperation(
            status = status(result.updatedSession, house),
            changed = result.purchased,
            message = if (result.purchased) "Casa comprada. Você agora é cidadão de ${house.subregion.title}." else "Esta casa já pertence a você.",
        )
    }

    @Synchronized
    fun upgrade(sessionId: SessionId, houseId: HouseId, targetStage: Int): HouseOperation {
        val house = catalog.find(houseId)
        val result = engine.upgrade(session(sessionId), house, targetStage)
        if (result.upgraded) repository.save(result.updatedSession)
        return HouseOperation(
            status = status(result.updatedSession, house),
            changed = result.upgraded,
            message = if (result.upgraded) "Casa aprimorada para o Estágio $targetStage." else "Este upgrade já foi aplicado.",
        )
    }

    fun interior(sessionId: SessionId, houseId: HouseId): HouseStatus {
        val session = session(sessionId)
        val house = catalog.find(houseId)
        engine.requireAccess(session, house)
        return status(session, house)
    }

    private fun session(id: SessionId): GameSession =
        repository.findById(id) ?: throw HouseRuleException("Sessão não encontrada: ${id.value}.")

    private fun status(session: GameSession, house: HouseDefinition): HouseStatus =
        HouseStatus(session, house)
}

data class HouseStatus(
    val session: GameSession,
    val house: HouseDefinition,
)

data class HouseOperation(
    val status: HouseStatus,
    val changed: Boolean,
    val message: String,
)
