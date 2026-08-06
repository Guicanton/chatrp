package br.com.sentinel.game.session

import br.com.sentinel.game.equipment.EquipmentId
import br.com.sentinel.game.equipment.EquipmentLoadout
import br.com.sentinel.game.equipment.EquipmentSlot
import br.com.sentinel.game.chest.ChestId
import br.com.sentinel.game.encounter.ActiveMonsterEncounter
import br.com.sentinel.game.house.Citizenship
import br.com.sentinel.game.house.PlayerHouse
import br.com.sentinel.game.house.ResourceType
import br.com.sentinel.game.item.ItemId
import br.com.sentinel.game.trade.PendingTradeOffer

const val PLAYER_INITIAL_MAX_LIFE = 60
const val PLAYER_ATTRIBUTE_LIFE_BONUS = 5

@JvmInline
value class SessionId(val value: String)

@JvmInline
value class NpcId(val value: String)

@JvmInline
value class Life(val value: Int)

@JvmInline
value class TrustLevel(val value: Int)

@JvmInline
value class Experience(val value: Int)

@JvmInline
value class GoldCoins(val value: Int) {
    init {
        require(value >= 0) { "Gold coins cannot be negative." }
    }
}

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
    val maxLife: Life = Life(PLAYER_INITIAL_MAX_LIFE),
    val avatar: PlayerAvatar = PlayerAvatar.MALE,
)

enum class PlayerAvatar(val imagePath: String) {
    MALE("/images/players/male-default-character.png"),
    FEMALE("/images/players/female-default-character.png"),
    MALE_2("/images/players/male-default-character-2.png"),
    FEMALE_2("/images/players/female-default-character-2.png"),
}

data class PlayerProgression(
    val experience: Experience = Experience(0),
    val level: Int = 1,
    val unspentAttributePoints: Int = 0,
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
    val progression: PlayerProgression = PlayerProgression(),
    val npcs: Map<NpcId, NpcState>,
    val memories: Map<NpcId, ConversationMemory>,
    val trust: Map<NpcId, TrustLevel>,
    val worldFlags: Set<WorldFlag>,
    val lifecycle: SessionLifecycle,
    val playerEquipment: EquipmentLoadout = EquipmentLoadout(),
    val playerInventory: List<EquipmentId> = emptyList(),
    val playerItems: Map<ItemId, Int> = emptyMap(),
    val npcEquipment: Map<NpcId, EquipmentLoadout> = emptyMap(),
    val brokenNpcEquipment: Map<NpcId, Map<EquipmentSlot, EquipmentId>> = emptyMap(),
    val npcAttention: Map<NpcId, Int> = emptyMap(),
    val goldCoins: GoldCoins = GoldCoins(0),
    val ownedHouse: PlayerHouse? = null,
    val citizenship: Citizenship? = null,
    val resources: Map<ResourceType, Int> = emptyMap(),
    val merchantInventories: Map<NpcId, List<EquipmentId>> = emptyMap(),
    val pendingTradeOffer: PendingTradeOffer? = null,
    val activeMonsterEncounter: ActiveMonsterEncounter? = null,
    val encounterCooldownUntilEpochMillis: Long = 0,
    val openedChestIds: Set<ChestId> = emptySet(),
) {
    init {
        require(resources.values.all { it >= 0 }) { "Player resources cannot be negative." }
        require(playerItems.values.all { it > 0 }) { "Player item quantities must be greater than zero." }
    }
}
