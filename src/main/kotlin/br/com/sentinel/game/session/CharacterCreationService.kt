package br.com.sentinel.game.session

import java.util.UUID

data class CharacterCreationRequest(
    val name: String,
    val attack: Int,
    val defense: Int,
    val agility: Int,
    val wisdom: Int,
)

class CharacterCreationService {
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

        return GameSession(
            id = SessionId(UUID.randomUUID().toString()),
            player = PlayerCharacter(name = name, life = Life(20), attributes = attributes),
            npcs = emptyMap(),
            memories = emptyMap(),
            trust = emptyMap(),
            worldFlags = emptySet(),
            lifecycle = SessionLifecycle.NPC_SELECTION,
        )
    }
}
