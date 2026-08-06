package br.com.sentinel.game.progression

import br.com.sentinel.game.session.CharacterAttributes
import br.com.sentinel.game.session.Experience
import br.com.sentinel.game.session.GameSession
import br.com.sentinel.game.session.Life
import br.com.sentinel.game.session.PLAYER_ATTRIBUTE_LIFE_BONUS
import br.com.sentinel.game.session.PlayerCharacter
import br.com.sentinel.game.session.PlayerProgression

enum class PlayerAttribute {
    ATTACK,
    DEFENSE,
    AGILITY,
    WISDOM,
}

data class ProgressionGrantResult(
    val updatedSession: GameSession,
    val experienceGained: Int,
    val levelsGained: Int,
)

data class PlayerProgressionSnapshot(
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

class PlayerProgressionService(
    private val table: ExperienceTable = ExperienceTable.default(),
) {
    private companion object {
        const val ATTRIBUTE_POINTS_PER_LEVEL = 2
        const val MAX_ATTRIBUTE_VALUE = 20
    }

    fun grantExperience(session: GameSession, amount: Int): ProgressionGrantResult {
        require(amount >= 0) { "Experience reward must not be negative." }
        if (amount == 0) {
            return ProgressionGrantResult(session, experienceGained = 0, levelsGained = 0)
        }

        val current = session.progression
        val nextExperience = current.experience.value + amount
        val nextLevel = table.levelFor(nextExperience)
        val levelsGained = (nextLevel - current.level).coerceAtLeast(0)
        val nextProgression = current.copy(
            experience = Experience(nextExperience),
            level = nextLevel,
            unspentAttributePoints = current.unspentAttributePoints + levelsGained * ATTRIBUTE_POINTS_PER_LEVEL,
        )

        return ProgressionGrantResult(
            updatedSession = session.copy(progression = nextProgression),
            experienceGained = amount,
            levelsGained = levelsGained,
        )
    }

    fun spendAttributePoint(session: GameSession, attribute: PlayerAttribute): GameSession {
        val player = requireNotNull(session.player) { "A player character is required before spending attribute points." }
        val progression = session.progression
        require(progression.unspentAttributePoints > 0) { "No attribute points available." }

        val updatedAttributes = player.attributes.increase(attribute)
        val updatedPlayer = player.copy(
            life = player.life.increasedByAttributePoint(),
            maxLife = player.maxLife.increasedByAttributePoint(),
            attributes = updatedAttributes,
        )

        return session.copy(
            player = updatedPlayer,
            progression = progression.copy(unspentAttributePoints = progression.unspentAttributePoints - 1),
        )
    }

    fun snapshot(progression: PlayerProgression): PlayerProgressionSnapshot {
        val currentLevelExperience = table.experienceFor(progression.level)
        val nextLevelExperience = table.nextExperienceFor(progression.level)
        val experienceIntoLevel = progression.experience.value - currentLevelExperience
        val experienceToNextLevel = nextLevelExperience?.let { it - progression.experience.value }
        val progressPercent = if (nextLevelExperience == null) {
            100
        } else {
            val levelRange = nextLevelExperience - currentLevelExperience
            ((experienceIntoLevel.coerceAtLeast(0).toDouble() / levelRange) * 100).toInt().coerceIn(0, 100)
        }

        return PlayerProgressionSnapshot(
            level = progression.level,
            experience = progression.experience.value,
            currentLevelExperience = currentLevelExperience,
            nextLevelExperience = nextLevelExperience,
            experienceIntoLevel = experienceIntoLevel.coerceAtLeast(0),
            experienceToNextLevel = experienceToNextLevel?.coerceAtLeast(0),
            progressPercent = progressPercent,
            unspentAttributePoints = progression.unspentAttributePoints,
            maxLevel = table.maxLevel,
        )
    }

    private fun CharacterAttributes.increase(attribute: PlayerAttribute): CharacterAttributes =
        when (attribute) {
            PlayerAttribute.ATTACK -> copy(attack = attack.increasedAttribute("Attack"))
            PlayerAttribute.DEFENSE -> copy(defense = defense.increasedAttribute("Defense"))
            PlayerAttribute.AGILITY -> copy(agility = agility.increasedAttribute("Agility"))
            PlayerAttribute.WISDOM -> copy(wisdom = wisdom.increasedAttribute("Wisdom"))
        }

    private fun Int.increasedAttribute(name: String): Int {
        require(this < MAX_ATTRIBUTE_VALUE) { "$name attribute cannot exceed $MAX_ATTRIBUTE_VALUE." }
        return this + 1
    }

    private fun Life.increasedByAttributePoint(): Life =
        Life(value + PLAYER_ATTRIBUTE_LIFE_BONUS)
}

class ExperienceTable private constructor(
    private val experienceByLevel: Map<Int, Int>,
) {
    val maxLevel: Int = experienceByLevel.keys.max()

    init {
        require(experienceByLevel.getValue(1) == 0) { "Level 1 experience must be zero." }
        require(experienceByLevel.keys == (1..maxLevel).toSet()) { "Experience table levels must be contiguous." }
        experienceByLevel.toSortedMap().values.zipWithNext().forEach { (current, next) ->
            require(next > current) { "Experience thresholds must be progressive." }
        }
    }

    fun levelFor(experience: Int): Int {
        require(experience >= 0) { "Experience must not be negative." }
        return experienceByLevel
            .toSortedMap()
            .filterValues { threshold -> experience >= threshold }
            .keys
            .last()
    }

    fun experienceFor(level: Int): Int =
        experienceByLevel[level] ?: error("Unknown level: $level.")

    fun nextExperienceFor(level: Int): Int? =
        experienceByLevel[level + 1]

    companion object {
        fun default(): ExperienceTable =
            ExperienceTable(
                mapOf(
                    1 to 0,
                    2 to 100,
                    3 to 200,
                    4 to 400,
                    5 to 800,
                    6 to 1_500,
                    7 to 2_600,
                    8 to 4_200,
                    9 to 6_400,
                    10 to 9_300,
                    11 to 13_000,
                    12 to 17_600,
                    13 to 23_200,
                    14 to 29_900,
                    15 to 37_800,
                    16 to 47_000,
                    17 to 57_600,
                    18 to 69_700,
                    19 to 83_400,
                    20 to 98_800,
                    21 to 116_000,
                    22 to 135_100,
                    23 to 156_200,
                    24 to 179_400,
                    25 to 204_800,
                    26 to 232_500,
                    27 to 262_600,
                    28 to 295_200,
                    29 to 330_400,
                    30 to 368_300,
                ),
            )
    }
}
