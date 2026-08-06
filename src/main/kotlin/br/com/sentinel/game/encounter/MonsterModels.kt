package br.com.sentinel.game.encounter

import br.com.sentinel.game.session.CharacterAttributes
import br.com.sentinel.game.session.Life
import br.com.sentinel.world.WorldRegion

@JvmInline
value class MonsterId(val value: String)

data class MonsterDefinition(
    val id: MonsterId,
    val name: String,
    val description: String,
    val life: Int,
    val experienceReward: Int,
    val attributes: CharacterAttributes,
    val avatar: String,
    val combatImage: String,
    val regions: Set<WorldRegion>,
    val movementSpawnChance: Double,
    val idleSpawnChance: Double,
    val fleeChance: Double,
    val lootTable: List<MonsterLootEntry>,
    val regionSpawnChances: Map<WorldRegion, MonsterRegionSpawnChances> = emptyMap(),
)

enum class MonsterLootKind {
    ITEM,
    EQUIPMENT,
}

data class MonsterLootEntry(
    val kind: MonsterLootKind,
    val itemId: String,
    val dropChance: Double,
    val minQuantity: Int = 1,
    val maxQuantity: Int = 1,
)

data class MonsterLootDrop(
    val kind: MonsterLootKind,
    val itemId: String,
    val quantity: Int,
)

data class MonsterRegionSpawnChances(
    val movementSpawnChance: Double,
    val idleSpawnChance: Double,
)

enum class EncounterAttemptSource {
    MOVEMENT,
    IDLE,
}

fun MonsterDefinition.spawnChance(region: WorldRegion, source: EncounterAttemptSource): Double {
    val regionalChance = regionSpawnChances[region]
    return when (source) {
        EncounterAttemptSource.MOVEMENT -> regionalChance?.movementSpawnChance ?: movementSpawnChance
        EncounterAttemptSource.IDLE -> regionalChance?.idleSpawnChance ?: idleSpawnChance
    }
}

enum class EncounterAction {
    ATTACK,
    DEFEND,
    FLEE,
}

enum class EncounterOutcome {
    ACTIVE,
    VICTORY,
    FLED,
    DEFEAT,
}

enum class EncounterLogTone {
    NEUTRAL,
    DAMAGE,
    SUCCESS,
    WARNING,
}

data class EncounterLogEntry(
    val message: String,
    val tone: EncounterLogTone = EncounterLogTone.NEUTRAL,
)

data class ActiveMonsterEncounter(
    val monsterId: MonsterId,
    val region: WorldRegion,
    val monsterLife: Life,
    val monsterMaxLife: Life,
    val log: List<EncounterLogEntry>,
    val outcome: EncounterOutcome = EncounterOutcome.ACTIVE,
    val experienceGained: Int = 0,
    val levelsGained: Int = 0,
    val loot: List<MonsterLootDrop> = emptyList(),
)

enum class MonsterLootChoice {
    COLLECT,
    LEAVE,
}

data class MonsterLootResolution(
    val encounter: RandomEncounterSnapshot,
    val choice: MonsterLootChoice,
)

data class RandomEncounterSnapshot(
    val monster: MonsterDefinition,
    val region: WorldRegion,
    val monsterLife: Life,
    val monsterMaxLife: Life,
    val playerLife: Life,
    val playerMaxLife: Life,
    val playerName: String,
    val playerAvatar: String,
    val log: List<EncounterLogEntry>,
    val outcome: EncounterOutcome,
    val experienceGained: Int = 0,
    val levelsGained: Int = 0,
    val loot: List<MonsterLootDrop> = emptyList(),
)

data class RandomEncounterAttemptResult(
    val encounter: RandomEncounterSnapshot?,
    val cooldownRemainingMillis: Long = 0,
)
