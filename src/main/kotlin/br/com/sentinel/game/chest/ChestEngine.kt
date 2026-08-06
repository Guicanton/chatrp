package br.com.sentinel.game.chest

import br.com.sentinel.game.session.GameSession
import br.com.sentinel.game.session.SessionLifecycle

class ChestEngine {
    fun open(session: GameSession, chest: ChestDefinition): ChestOpenResult {
        requireNotNull(session.player) { "A player character is required to open a chest." }
        if (session.lifecycle == SessionLifecycle.ENDED) {
            throw ChestRuleException("Esta jornada já foi encerrada.")
        }
        if (chest.id in session.openedChestIds) {
            return ChestOpenResult(session, changed = false)
        }

        return ChestOpenResult(
            updatedSession = session.copy(
                playerInventory = session.playerInventory + chest.itemId,
                openedChestIds = session.openedChestIds + chest.id,
            ),
            changed = true,
        )
    }
}
