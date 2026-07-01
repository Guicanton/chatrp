package br.com.sentinel.game.session

import br.com.sentinel.game.equipment.EquipmentLoadout

@JvmInline
value class SessionId(val value: String)

@JvmInline
value class NpcId(val value: String)

@JvmInline
value class Life(val value: Int)

@JvmInline
value class TrustLevel(val value: Int)

@JvmInline
value class WorldFlag(val value: String)

enum class SessionLifecycle {
    CHARACTER_CREATION,
    NPC_SELECTION,
    CONVERSATION,
    ENDED,
}

data class CharacterAttributes(
    val attack: Int,
    val defense: Int,
    val agility: Int,
    val wisdom: Int,
) {
    val total: Int = attack + defense + agility + wisdom
}

data class PlayerCharacter(
    val name: String,
    val life: Life,
    val attributes: CharacterAttributes,
)

enum class NpcStatus {
    ALIVE,
    DEAD,
}

data class NpcState(
    val id: NpcId,
    val life: Life,
    val attributes: CharacterAttributes,
    val status: NpcStatus,
)

data class ConversationMemory(
    val messages: List<MemoryMessage> = emptyList(),
)

data class MemoryMessage(
    val speaker: String,
    val content: String,
)

data class GameSession(
    val id: SessionId,
    val player: PlayerCharacter?,
    val npcs: Map<NpcId, NpcState>,
    val memories: Map<NpcId, ConversationMemory>,
    val trust: Map<NpcId, TrustLevel>,
    val worldFlags: Set<WorldFlag>,
    val lifecycle: SessionLifecycle,
    val playerEquipment: EquipmentLoadout = EquipmentLoadout(),
    val npcEquipment: Map<NpcId, EquipmentLoadout> = emptyMap(),
    val npcAttention: Map<NpcId, Int> = emptyMap(),
)
