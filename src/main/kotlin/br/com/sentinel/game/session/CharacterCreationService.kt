package br.com.sentinel.game.session

import br.com.sentinel.npc.NpcCatalog
import org.springframework.stereotype.Service
import java.util.UUID

const val PLAYER_NAME_MAX_LENGTH = 24

private fun validatePlayerName(name: String) {
    require(name.isNotBlank()) { "Character name cannot be blank." }
    require(name.codePointCount(0, name.length) <= PLAYER_NAME_MAX_LENGTH) {
        "Character name must have at most $PLAYER_NAME_MAX_LENGTH characters."
    }
    require(name.first().isUpperCase()) { "Character name must start with an uppercase letter." }
    require(name.all { character -> character.isLetter() || character == ' ' || character == '-' }) {
        "Character name may contain only letters, one space, and hyphens."
    }
    require(name.count { character -> character == ' ' } <= 1) {
        "Character name may contain at most one space."
    }
    require(!name.lowercase().contains(Regex("""(.)\1{2,}"""))) {
        "Character name cannot repeat the same character three or more times in sequence."
    }
}

data class CharacterCreationRequest(
    val name: String,
    val attack: Int,
    val defense: Int,
    val agility: Int,
    val wisdom: Int,
    val avatar: PlayerAvatar = PlayerAvatar.MALE,
)

@Service
class CharacterCreationService(
    private val npcCatalog: NpcCatalog = NpcCatalog(),
) {
    fun createSession(request: CharacterCreationRequest): GameSession {
        val name = request.name.trim()
        validatePlayerName(name)

        val attributes = CharacterAttributes(
            attack = request.attack,
            defense = request.defense,
            agility = request.agility,
            wisdom = request.wisdom,
        )

        require(listOf(attributes.attack, attributes.defense, attributes.agility, attributes.wisdom).all { it in 0..10 }) {
            "Character attributes must be between 0 and 10."
        }
        require(attributes.total == 10) { "Character attributes must use exactly 10 points." }

        val npcs = npcCatalog.all().associate { definition ->
            definition.id to NpcState(
                id = definition.id,
                life = Life(definition.life),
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
        val merchantInventories = npcCatalog.all()
            .filter { definition -> definition.inventory.isNotEmpty() }
            .associate { definition -> definition.id to definition.inventory }

        return GameSession(
            id = SessionId(UUID.randomUUID().toString()),
            player = PlayerCharacter(
                name = name,
                life = Life(PLAYER_INITIAL_MAX_LIFE),
                attributes = attributes,
                maxLife = Life(PLAYER_INITIAL_MAX_LIFE),
                avatar = request.avatar,
            ),
            progression = PlayerProgression(),
            npcs = npcs,
            memories = emptyMap(),
            trust = trust,
            worldFlags = emptySet(),
            lifecycle = SessionLifecycle.NPC_SELECTION,
            npcEquipment = npcEquipment,
            npcAttention = npcAttention,
            merchantInventories = merchantInventories,
        )
    }
}
