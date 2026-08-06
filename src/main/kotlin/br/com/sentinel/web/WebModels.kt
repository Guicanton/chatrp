package br.com.sentinel.web

data class CreateSessionRequest(
    val name: String,
    val attack: Int,
    val defense: Int,
    val agility: Int,
    val wisdom: Int,
    val avatar: String? = null,
)

data class CreateSessionResponse(
    val sessionId: String,
)

data class ConversationRequest(
    val message: String,
)

data class AttackRequest(
    val flavor: String,
)

data class StealRequest(
    val slot: String,
    val message: String? = null,
    val confirmed: Boolean? = false,
)

data class LootRequest(
    val slot: String,
    val confirmed: Boolean? = false,
)

data class InventoryEquipRequest(
    val itemId: String,
)

data class ItemConsumptionResponse(
    val success: Boolean,
    val message: String,
    val healedHitPoints: Int = 0,
    val remainingQuantity: Int = 0,
    val profile: PlayerProfileResponse? = null,
)

data class MerchantOfferRequest(
    val itemId: String,
    val source: String? = null,
)

data class AttributeIncreaseRequest(
    val attribute: String,
)

data class HouseUpgradeRequest(
    val targetStage: Int,
)

data class RandomEncounterAttemptRequest(
    val source: String,
)

data class RandomEncounterActionRequest(
    val action: String,
)

data class RandomEncounterLootRequest(
    val choice: String,
)

data class RandomEncounterLogResponse(
    val message: String,
    val tone: String,
)

data class RandomEncounterCombatResponse(
    val monsterId: String,
    val monsterName: String,
    val description: String,
    val avatar: String,
    val combatImage: String,
    val region: String,
    val playerName: String,
    val playerAvatar: String,
    val playerLife: Int,
    val playerMaxLife: Int,
    val monsterLife: Int,
    val monsterMaxLife: Int,
    val experienceReward: Int,
    val fleeChancePercent: Int,
    val outcome: String,
    val experienceGained: Int,
    val levelsGained: Int,
    val loot: List<InventoryItemResponse>,
    val log: List<RandomEncounterLogResponse>,
)

data class RandomEncounterResponse(
    val triggered: Boolean,
    val cooldownRemainingMillis: Long = 0,
    val encounter: RandomEncounterCombatResponse? = null,
    val playerProgression: PlayerProgressionResponse? = null,
    val inventory: List<EquipmentItemResponse> = emptyList(),
    val itemInventory: List<InventoryItemResponse> = emptyList(),
    val journeySummary: JourneySummaryResponse? = null,
)

data class RandomEncounterLootResponse(
    val success: Boolean,
    val choice: String? = null,
    val message: String,
    val loot: List<InventoryItemResponse> = emptyList(),
    val inventory: List<EquipmentItemResponse> = emptyList(),
    val itemInventory: List<InventoryItemResponse> = emptyList(),
)

data class CombatSummaryResponse(
    val damageDealt: Int,
    val damageTaken: Int,
    val playerLife: Int,
    val npcLife: Int,
    val experienceGained: Int,
    val levelsGained: Int,
    val playerAttackDodged: Boolean,
    val npcCounterattackDodged: Boolean,
    val npcDied: Boolean,
    val playerDied: Boolean,
)

data class ConversationResponse(
    val answer: String,
    val sessionEnded: Boolean,
    val combatSummary: CombatSummaryResponse? = null,
    val theftSummary: TheftSummaryResponse? = null,
    val equipment: EquipmentStateResponse? = null,
    val equipmentConfirmation: EquipmentTransferConfirmationResponse? = null,
    val playerProgression: PlayerProgressionResponse? = null,
    val merchantTrade: MerchantTradeStateResponse? = null,
    val journeySummary: JourneySummaryResponse? = null,
)

data class MonsterEncounterResponse(
    val triggered: Boolean,
    val conversation: ConversationResponse? = null,
)

data class ConversationHistoryMessageResponse(
    val role: String,
    val content: String,
)

data class ConversationHistoryResponse(
    val messages: List<ConversationHistoryMessageResponse>,
)

data class EquipmentItemResponse(
    val id: String,
    val name: String,
    val slot: String,
    val category: String,
    val rarity: String,
    val description: String,
    val icon: String? = null,
    val attackBonus: Int? = null,
    val defenseBonus: Int? = null,
    val agilityBonus: Int? = null,
)

data class InventoryItemResponse(
    val id: String,
    val name: String,
    val category: String,
    val rarity: String,
    val description: String,
    val icon: String? = null,
    val quantity: Int = 1,
    val equippable: Boolean,
    val slot: String? = null,
    val attackBonus: Int? = null,
    val defenseBonus: Int? = null,
    val agilityBonus: Int? = null,
    val goldValue: Int = 0,
    val consumable: Boolean = false,
    val minHealing: Int? = null,
    val maxHealing: Int? = null,
)

data class EquipmentSlotResponse(
    val slot: String,
    val item: EquipmentItemResponse?,
    val broken: Boolean = false,
)

data class PlayerStatusResponse(
    val life: Int,
    val maxLife: Int,
    val attack: Int,
    val defense: Int,
    val agility: Int,
    val wisdom: Int,
)

data class PlayerProgressionResponse(
    val level: Int,
    val experience: Int,
    val currentLevelExperience: Int,
    val nextLevelExperience: Int?,
    val experienceIntoLevel: Int,
    val experienceToNextLevel: Int?,
    val progressPercent: Int,
    val unspentAttributePoints: Int,
    val maxLevel: Int,
)

data class EquipmentStateResponse(
    val npc: List<EquipmentSlotResponse>,
    val player: List<EquipmentSlotResponse>,
    val inventory: List<EquipmentItemResponse>,
    val itemInventory: List<InventoryItemResponse> = emptyList(),
    val playerName: String,
    val playerAvatar: String,
    val playerStatus: PlayerStatusResponse,
    val playerProgression: PlayerProgressionResponse,
    val npcAttention: Int,
    val npcDead: Boolean,
    val goldCoins: Int,
    val merchant: Boolean,
    val merchantInventory: List<EquipmentItemResponse> = emptyList(),
    val pendingTradeOffer: MerchantTradeOfferResponse? = null,
)

data class PlayerProfileResponse(
    val name: String,
    val avatar: String,
    val status: PlayerStatusResponse,
    val progression: PlayerProgressionResponse,
    val equipment: List<EquipmentSlotResponse>,
    val inventory: List<EquipmentItemResponse>,
    val itemInventory: List<InventoryItemResponse> = emptyList(),
    val goldCoins: Int,
    val citizenship: String? = null,
)

data class JourneySummaryResponse(
    val name: String,
    val avatar: String,
    val status: PlayerStatusResponse,
    val progression: PlayerProgressionResponse,
    val goldCoins: Int,
    val defeatedNpcs: Int,
    val equippedItems: Int,
    val equipment: List<EquipmentSlotResponse>,
    val storedItems: Int,
    val score: Int,
    val citizenship: String? = null,
)

data class HouseResourceResponse(
    val resourceType: String,
    val name: String,
    val quantity: Int,
)

data class HouseUpgradeResponse(
    val targetStage: Int,
    val requirements: List<HouseResourceResponse>,
    val canAfford: Boolean,
)

data class HouseStateResponse(
    val id: String,
    val name: String,
    val subregionId: String,
    val subregion: String,
    val location: String,
    val purchasePrice: Int,
    val available: Boolean,
    val ownedByPlayer: Boolean,
    val accessible: Boolean,
    val canPurchase: Boolean,
    val purchaseBlockReason: String? = null,
    val currentStage: Int,
    val stageImage: String,
    val citizenship: String? = null,
    val goldCoins: Int,
    val resources: List<HouseResourceResponse>,
    val nextUpgrade: HouseUpgradeResponse? = null,
)

data class HouseActionResponse(
    val success: Boolean,
    val changed: Boolean,
    val message: String,
    val house: HouseStateResponse? = null,
)

data class ChestStateResponse(
    val id: String,
    val name: String,
    val regionId: String,
    val region: String,
    val opened: Boolean,
)

data class ChestActionResponse(
    val success: Boolean,
    val changed: Boolean,
    val message: String,
    val chest: ChestStateResponse? = null,
    val item: EquipmentItemResponse? = null,
)

data class AdventurerJourneyResponse(
    val journeyId: String,
    val name: String,
    val avatar: String,
    val level: Int,
    val experience: Int,
    val journeyScore: Int,
    val gold: Int,
    val journeyEndedAt: String,
)

data class MerchantTradeOfferResponse(
    val item: EquipmentItemResponse,
    val direction: String,
    val source: String,
    val slot: String,
    val goldValue: Int,
    val merchantName: String,
    val canAfford: Boolean,
)

data class MerchantTradeStateResponse(
    val status: String,
    val message: String,
    val goldCoins: Int,
    val offer: MerchantTradeOfferResponse? = null,
)

data class MerchantTradeResponse(
    val trade: MerchantTradeStateResponse,
    val equipment: EquipmentStateResponse,
)

data class TheftSummaryResponse(
    val success: Boolean,
    val slot: String,
    val stolenItem: EquipmentItemResponse?,
    val damageTaken: Int,
    val playerLife: Int,
    val playerDied: Boolean,
)

data class EquipmentTransferConfirmationResponse(
    val slot: String,
    val currentItem: EquipmentItemResponse,
    val incomingItem: EquipmentItemResponse,
)

data class LootResponse(
    val claimedItem: EquipmentItemResponse? = null,
    val equipment: EquipmentStateResponse,
    val equipmentConfirmation: EquipmentTransferConfirmationResponse? = null,
)
