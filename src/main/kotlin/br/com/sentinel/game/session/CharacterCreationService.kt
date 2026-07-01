package br.com.sentinel.game.session

import br.com.sentinel.npc.NpcCatalog
import org.springframework.stereotype.Service
import java.util.UUID

data class CharacterCreationRequest(
    val name: String,
    val attack: Int,
    val defense: Int,
    val agility: Int,
    val wisdom: Int,
)

@Service
class CharacterCreationService(
    private val npcCatalog: NpcCatalog = NpcCatalog(),
) {
    fun createSession(request: CharacterCreationRequest): GameSession {
        val name = request.name.trim()
        require(name.isNotBlank()) { "Character name cannot be blank." }

        val attributes = CharacterAttributes(
            attack = request.attack,
            defense = request.defense,
            agility = request.agility,
            wisdom = request.wisdom,
        )

        require(listOf(attributes.attack, attributes.defense, attributes.agility, attributes.wisdom).all { it in 0..20 }) {
            "Character attributes must be between 0 and 20."
        }
        require(attributes.total == 10) { "Character attributes must use exactly 10 points." }

        val npcs = npcCatalog.all().associate { definition ->
            definition.id to NpcState(
                id = definition.id,
                life = Life(100),
                attributes = definition.attributes,
                status = NpcStatus.ALIVE,
            )
        }
        val trust = npcCatalog.all().associate { definition ->
            definition.id to TrustLevel(definition.initialTrust.coerceIn(0, 100))
        }
        val npcEquipment = npcCatalog.all().associate { definition ->
            definition.id to definition.equipment
        }
        val npcAttention = npcCatalog.all().associate { definition ->
            definition.id to definition.attention
        }

        return GameSession(
            id = SessionId(UUID.randomUUID().toString()),
            player = PlayerCharacter(name = name, life = Life(20), attributes = attributes),
            npcs = npcs,
            memories = emptyMap(),
            trust = trust,
            worldFlags = emptySet(),
            lifecycle = SessionLifecycle.NPC_SELECTION,
            npcEquipment = npcEquipment,
            npcAttention = npcAttention,
        )
    }
}
