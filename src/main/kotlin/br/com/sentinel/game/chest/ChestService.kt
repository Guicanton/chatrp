package br.com.sentinel.game.chest

import br.com.sentinel.game.equipment.EquipmentCatalog
import br.com.sentinel.game.session.GameSession
import br.com.sentinel.game.session.GameSessionRepository
import br.com.sentinel.game.session.SessionId
import org.springframework.stereotype.Service

@Service
class ChestService(
    private val repository: GameSessionRepository,
    private val catalog: ChestCatalog = ChestCatalog(),
    private val equipmentCatalog: EquipmentCatalog = EquipmentCatalog(),
    private val engine: ChestEngine = ChestEngine(),
) {
    fun status(sessionId: SessionId, chestId: ChestId): ChestStatus =
        status(session(sessionId), catalog.find(chestId))

    @Synchronized
    fun open(sessionId: SessionId, chestId: ChestId): ChestOperation {
        val chest = catalog.find(chestId)
        val result = engine.open(session(sessionId), chest)
        if (result.changed) repository.save(result.updatedSession)

        return ChestOperation(
            status = status(result.updatedSession, chest),
            changed = result.changed,
            message = if (result.changed) {
                "${equipmentCatalog.find(chest.itemId).name} foi guardada no inventário."
            } else {
                "Este baú já foi aberto nesta jornada."
            },
        )
    }

    private fun session(id: SessionId): GameSession =
        repository.findById(id) ?: throw ChestRuleException("Sessão não encontrada: ${id.value}.")

    private fun status(session: GameSession, chest: ChestDefinition): ChestStatus =
        ChestStatus(
            chest = chest,
            item = equipmentCatalog.find(chest.itemId),
            opened = chest.id in session.openedChestIds,
        )
}
