package br.com.sentinel.game.journey

import br.com.sentinel.game.equipment.EquipmentCatalog
import br.com.sentinel.game.equipment.EquipmentLoadout
import br.com.sentinel.game.progression.PlayerProgressionService
import br.com.sentinel.game.progression.PlayerProgressionSnapshot
import br.com.sentinel.game.session.GameSession
import br.com.sentinel.game.session.NpcStatus
import br.com.sentinel.game.session.SessionLifecycle

data class JourneySummary(
    val playerName: String,
    val avatar: String,
    val life: Int,
    val maxLife: Int,
    val attack: Int,
    val defense: Int,
    val agility: Int,
    val wisdom: Int,
    val progression: PlayerProgressionSnapshot,
    val goldCoins: Int,
    val defeatedNpcs: Int,
    val equippedItems: Int,
    val equipment: EquipmentLoadout,
    val storedItems: Int,
    val score: Int,
    val citizenship: String?,
)

class JourneySummaryService(
    private val equipmentCatalog: EquipmentCatalog,
    private val progressionService: PlayerProgressionService,
) {
    fun summarize(session: GameSession): JourneySummary {
        require(session.lifecycle == SessionLifecycle.ENDED) { "A journey summary is only available after the timeline ends." }
        val player = requireNotNull(session.player) { "A player character is required to summarize a journey." }
        val attributes = equipmentCatalog.effectiveAttributes(player.attributes, session.playerEquipment)
        val progression = progressionService.snapshot(session.progression)
        val defeatedNpcs = session.npcs.values.count { it.status == NpcStatus.DEAD }
        val equippedItems = session.playerEquipment.entries().size
        val storedItems = session.playerInventory.size + session.playerItems.values.sum()
        val score = progression.experience + session.goldCoins.value + defeatedNpcs * DEFEATED_NPC_SCORE +
            (equippedItems + storedItems) * COLLECTED_ITEM_SCORE

        return JourneySummary(
            playerName = player.name,
            avatar = player.avatar.imagePath,
            life = player.life.value,
            maxLife = player.maxLife.value,
            attack = attributes.attack,
            defense = attributes.defense,
            agility = attributes.agility,
            wisdom = attributes.wisdom,
            progression = progression,
            goldCoins = session.goldCoins.value,
            defeatedNpcs = defeatedNpcs,
            equippedItems = equippedItems,
            equipment = session.playerEquipment,
            storedItems = storedItems,
            score = score,
            citizenship = session.citizenship?.name,
        )
    }

    private companion object {
        const val DEFEATED_NPC_SCORE = 500
        const val COLLECTED_ITEM_SCORE = 100
    }
}
