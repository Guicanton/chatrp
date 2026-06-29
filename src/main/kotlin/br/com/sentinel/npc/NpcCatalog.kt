package br.com.sentinel.npc

import br.com.sentinel.game.session.CharacterAttributes
import br.com.sentinel.game.session.NpcId
import org.springframework.stereotype.Component

@Component
class NpcCatalog(
    definitions: List<NpcDefinition> = listOf(
        NpcDefinition(
            id = NpcId("sentinel"),
            name = "The Sentinel",
            portrait = "/images/npcs/sentinel.png",
            location = "gate",
            initialTrust = 30,
            attributes = CharacterAttributes(attack = 5, defense = 1, agility = 0, wisdom = 4),
        ),
    ),
) {
    private val byId = definitions.associateBy { it.id }

    init {
        require(byId.size == definitions.size) { "NPC ids must be unique." }
    }

    fun all(): List<NpcDefinition> = byId.values.sortedBy { it.name }

    fun find(id: NpcId): NpcDefinition =
        byId[id] ?: error("Unknown NPC: ${id.value}.")
}
