package br.com.sentinel.game.encounter

import br.com.sentinel.game.rpg.DiceRoller
import br.com.sentinel.game.rpg.RpgEngine
import br.com.sentinel.game.session.CaffeineGameSessionRepository
import br.com.sentinel.game.session.CharacterAttributes
import br.com.sentinel.game.session.GameSession
import br.com.sentinel.game.session.Life
import br.com.sentinel.game.session.PlayerAvatar
import br.com.sentinel.game.session.PlayerCharacter
import br.com.sentinel.game.session.SessionId
import br.com.sentinel.game.session.SessionLifecycle
import br.com.sentinel.game.item.ItemId
import br.com.sentinel.game.equipment.EquipmentId
import br.com.sentinel.world.WorldRegion
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class RandomEncounterServiceTest {
    @Test
    fun `monster attacks first and a second attempt reuses the active encounter`() {
        val repository = repositoryWithSession()
        val service = service(
            repository,
            dice = FixedDiceRoller(5),
            random = FixedEncounterRandom(ints = intArrayOf(2, 5_000)),
        )

        val first = service.attempt(SESSION_ID, WorldRegion.TRIPLE_LIGHTHOUSE, EncounterAttemptSource.MOVEMENT)
        val second = service.attempt(SESSION_ID, WorldRegion.TRIPLE_LIGHTHOUSE, EncounterAttemptSource.IDLE)

        val encounter = assertNotNull(first.encounter)
        assertEquals(55, encounter.playerLife.value)
        assertEquals(EncounterOutcome.ACTIVE, encounter.outcome)
        assertEquals(encounter, second.encounter)
        assertNotNull(repository.findById(SESSION_ID)?.activeMonsterEncounter)
    }

    @Test
    fun `defending halves the next monster damage`() {
        val repository = repositoryWithSession()
        val service = service(
            repository,
            dice = FixedDiceRoller(1, 9),
            random = FixedEncounterRandom(ints = intArrayOf(2, 5_000)),
        )
        service.attempt(SESSION_ID, WorldRegion.TRIPLE_LIGHTHOUSE, EncounterAttemptSource.MOVEMENT)

        val defended = service.act(SESSION_ID, EncounterAction.DEFEND)

        assertEquals(55, defended.playerLife.value)
        assertEquals(EncounterOutcome.ACTIVE, defended.outcome)
        assertTrue(defended.log.last().message.contains("4 de dano"))
    }

    @Test
    fun `victory grants experience while loot waits for the player to collect it`() {
        val repository = repositoryWithSession()
        val clock = MutableClock(1_000)
        val service = service(
            repository,
            dice = FixedDiceRoller(1, 20),
            random = FixedEncounterRandom(ints = intArrayOf(2, 5_000)),
            clock = clock,
        )
        service.attempt(SESSION_ID, WorldRegion.TRIPLE_LIGHTHOUSE, EncounterAttemptSource.MOVEMENT)

        val victory = service.act(SESSION_ID, EncounterAction.ATTACK)

        assertEquals(EncounterOutcome.VICTORY, victory.outcome)
        assertEquals(10, victory.experienceGained)
        assertEquals(10, repository.findById(SESSION_ID)?.progression?.experience?.value)
        assertEquals("ham_food", victory.loot.single().itemId)
        assertTrue(repository.findById(SESSION_ID)?.playerItems.orEmpty().isEmpty())
        assertEquals(EncounterOutcome.VICTORY, repository.findById(SESSION_ID)?.activeMonsterEncounter?.outcome)

        service.resolveLoot(SESSION_ID, MonsterLootChoice.COLLECT)

        assertEquals(1, repository.findById(SESSION_ID)?.playerItems?.get(ItemId("ham_food")))
        assertNull(repository.findById(SESSION_ID)?.activeMonsterEncounter)
        assertFailsWith<EncounterRuleException> {
            service.resolveLoot(SESSION_ID, MonsterLootChoice.COLLECT)
        }
        assertEquals(1, repository.findById(SESSION_ID)?.playerItems?.get(ItemId("ham_food")))
        val blocked = service.attempt(SESSION_ID, WorldRegion.TRIPLE_LIGHTHOUSE, EncounterAttemptSource.MOVEMENT)
        assertNull(blocked.encounter)
        assertEquals(5_000, blocked.cooldownRemainingMillis)
    }

    @Test
    fun `player can leave a monster loot behind`() {
        val repository = repositoryWithSession()
        val service = service(
            repository,
            dice = FixedDiceRoller(1, 20),
            random = FixedEncounterRandom(ints = intArrayOf(2, 5_000)),
        )
        service.attempt(SESSION_ID, WorldRegion.TRIPLE_LIGHTHOUSE, EncounterAttemptSource.MOVEMENT)
        service.act(SESSION_ID, EncounterAction.ATTACK)

        val resolution = service.resolveLoot(SESSION_ID, MonsterLootChoice.LEAVE)

        assertEquals(MonsterLootChoice.LEAVE, resolution.choice)
        assertTrue(repository.findById(SESSION_ID)?.playerItems.orEmpty().isEmpty())
        assertNull(repository.findById(SESSION_ID)?.activeMonsterEncounter)
    }

    @Test
    fun `victory can produce no loot when independent item roll fails`() {
        val repository = repositoryWithSession()
        val service = service(
            repository,
            dice = FixedDiceRoller(1, 20),
            random = FixedEncounterRandom(
                doubles = doubleArrayOf(0.0, 1.0, 0.99),
                ints = intArrayOf(0, 5_000),
            ),
        )
        service.attempt(SESSION_ID, WorldRegion.THE_GATE, EncounterAttemptSource.MOVEMENT)

        val victory = service.act(SESSION_ID, EncounterAction.ATTACK)

        assertEquals(EncounterOutcome.VICTORY, victory.outcome)
        assertTrue(victory.loot.isEmpty())
        assertTrue(repository.findById(SESSION_ID)?.playerItems.orEmpty().isEmpty())
        service.resolveLoot(SESSION_ID, MonsterLootChoice.LEAVE)
        assertNull(repository.findById(SESSION_ID)?.activeMonsterEncounter)
    }

    @Test
    fun `successful escape ends combat without experience`() {
        val repository = repositoryWithSession()
        val service = service(
            repository,
            dice = FixedDiceRoller(1),
            random = FixedEncounterRandom(
                doubles = doubleArrayOf(0.0, 0.0),
                ints = intArrayOf(2, 5_000),
            ),
        )
        service.attempt(SESSION_ID, WorldRegion.TRIPLE_LIGHTHOUSE, EncounterAttemptSource.IDLE)

        val escaped = service.act(SESSION_ID, EncounterAction.FLEE)

        assertEquals(EncounterOutcome.FLED, escaped.outcome)
        assertEquals(0, escaped.experienceGained)
        assertNull(repository.findById(SESSION_ID)?.activeMonsterEncounter)
    }

    @Test
    fun `The Gate triggers the brown boar`() {
        val repository = repositoryWithSession()
        val service = service(repository, dice = FixedDiceRoller(20), random = FixedEncounterRandom(ints = intArrayOf(0, 5_000)))

        val result = service.attempt(SESSION_ID, WorldRegion.THE_GATE, EncounterAttemptSource.MOVEMENT)

        val encounter = assertNotNull(result.encounter)
        assertEquals("brown-boar", encounter.monster.id.value)
        assertEquals("Javali Marrom", encounter.monster.name)
        assertNotNull(repository.findById(SESSION_ID)?.activeMonsterEncounter)
    }

    @Test
    fun `Cemyther triggers the more frequent spined rat`() {
        val repository = repositoryWithSession()
        val service = service(repository, dice = FixedDiceRoller(20), random = FixedEncounterRandom())

        val result = service.attempt(SESSION_ID, WorldRegion.CEMYTHER, EncounterAttemptSource.MOVEMENT)

        val encounter = assertNotNull(result.encounter)
        assertEquals("spined-rat", encounter.monster.id.value)
        assertEquals("Rato Esporado", encounter.monster.name)
        assertNotNull(repository.findById(SESSION_ID)?.activeMonsterEncounter)
    }

    @Test
    fun `Cemyther triggers the long wing bat with the same chance as the spined rat`() {
        val repository = repositoryWithSession()
        val service = service(
            repository,
            dice = FixedDiceRoller(20),
            random = FixedEncounterRandom(ints = intArrayOf(0, 5_000)),
        )

        val result = service.attempt(SESSION_ID, WorldRegion.CEMYTHER, EncounterAttemptSource.MOVEMENT)

        val encounter = assertNotNull(result.encounter)
        assertEquals("long-wing-bat", encounter.monster.id.value)
        assertEquals("Morcego Asa Longa", encounter.monster.name)
        assertEquals(5, encounter.monster.experienceReward)
        assertNotNull(repository.findById(SESSION_ID)?.activeMonsterEncounter)
    }

    @Test
    fun `Cemyther can trigger the rare smoghoul`() {
        val repository = repositoryWithSession()
        val service = service(
            repository,
            dice = FixedDiceRoller(20),
            random = FixedEncounterRandom(ints = intArrayOf(2, 5_000)),
        )

        val result = service.attempt(SESSION_ID, WorldRegion.CEMYTHER, EncounterAttemptSource.MOVEMENT)

        val encounter = assertNotNull(result.encounter)
        assertEquals("smoghoul", encounter.monster.id.value)
        assertEquals("Smoghoul", encounter.monster.name)
        assertEquals(24, encounter.monster.life)
        assertEquals(50, encounter.monster.experienceReward)
        assertNotNull(repository.findById(SESSION_ID)?.activeMonsterEncounter)
    }

    @Test
    fun `Mortem Selium triggers the odious cyclops`() {
        val repository = repositoryWithSession()
        val service = service(repository, dice = FixedDiceRoller(20), random = FixedEncounterRandom())

        val result = service.attempt(SESSION_ID, WorldRegion.MORTEM_SELIUM, EncounterAttemptSource.MOVEMENT)

        val encounter = assertNotNull(result.encounter)
        assertEquals("odious-cyclops", encounter.monster.id.value)
        assertEquals("Ciclope Odioso", encounter.monster.name)
        assertEquals(60, encounter.monster.life)
        assertEquals(75, encounter.monster.experienceReward)
        assertNotNull(repository.findById(SESSION_ID)?.activeMonsterEncounter)
    }

    @Test
    fun `Misty Forest skeleton takes initiative and grants its configured experience`() {
        val repository = repositoryWithSession()
        val service = service(
            repository,
            dice = FixedDiceRoller(20, 20, 20, 20),
            random = FixedEncounterRandom(ints = intArrayOf(0, 5_000)),
        )

        val started = service.attempt(SESSION_ID, WorldRegion.MISTY_FOREST, EncounterAttemptSource.MOVEMENT)
        val firstAttack = service.act(SESSION_ID, EncounterAction.ATTACK)
        val victory = service.act(SESSION_ID, EncounterAction.ATTACK)

        val encounter = assertNotNull(started.encounter)
        assertEquals("skeleton", encounter.monster.id.value)
        assertEquals("Skeleton", encounter.monster.name)
        assertEquals(30, encounter.monster.life)
        assertTrue(encounter.log.any { it.message == "Skeleton toma a iniciativa." })
        assertEquals(EncounterOutcome.ACTIVE, firstAttack.outcome)
        assertEquals(EncounterOutcome.VICTORY, victory.outcome)
        assertEquals(70, victory.experienceGained)
        assertEquals(70, repository.findById(SESSION_ID)?.progression?.experience?.value)
        assertEquals(setOf("raw_red_ruby", "old_simple_sword"), victory.loot.map { it.itemId }.toSet())
        assertEquals(EncounterOutcome.VICTORY, repository.findById(SESSION_ID)?.activeMonsterEncounter?.outcome)

        service.resolveLoot(SESSION_ID, MonsterLootChoice.COLLECT)

        assertEquals(1, repository.findById(SESSION_ID)?.playerItems?.get(ItemId("raw_red_ruby")))
        assertEquals(listOf(EquipmentId("old_simple_sword")), repository.findById(SESSION_ID)?.playerInventory)
    }

    @Test
    fun `Black Rock Valley soldier skeleton takes initiative and grants its configured experience`() {
        val repository = repositoryWithSession()
        val service = service(
            repository,
            dice = FixedDiceRoller(20, 20, 20, 20),
            random = FixedEncounterRandom(ints = intArrayOf(1, 5_000)),
        )

        val started = service.attempt(SESSION_ID, WorldRegion.BLACK_ROCK_VALLEY, EncounterAttemptSource.MOVEMENT)
        val firstAttack = service.act(SESSION_ID, EncounterAction.ATTACK)
        val victory = service.act(SESSION_ID, EncounterAction.ATTACK)

        val encounter = assertNotNull(started.encounter)
        assertEquals("soldier-skeleton", encounter.monster.id.value)
        assertEquals("Soldier Skeleton", encounter.monster.name)
        assertEquals(36, encounter.monster.life)
        assertTrue(encounter.log.any { it.message == "Soldier Skeleton toma a iniciativa." })
        assertEquals(EncounterOutcome.ACTIVE, firstAttack.outcome)
        assertEquals(EncounterOutcome.VICTORY, victory.outcome)
        assertEquals(85, victory.experienceGained)
        assertEquals(85, repository.findById(SESSION_ID)?.progression?.experience?.value)
        assertEquals("old_simple_shield", victory.loot.single().itemId)
        assertEquals(EncounterOutcome.VICTORY, repository.findById(SESSION_ID)?.activeMonsterEncounter?.outcome)
    }

    @Test
    fun `Black Rock Valley beholder takes initiative and grants its configured experience`() {
        val repository = repositoryWithSession()
        val session = requireNotNull(repository.findById(SESSION_ID))
        repository.save(
            session.copy(
                player = requireNotNull(session.player).copy(
                    life = Life(120),
                    maxLife = Life(120),
                ),
            ),
        )
        val service = service(
            repository,
            dice = FixedDiceRoller(20, 20, 20, 20, 20, 20),
            random = FixedEncounterRandom(ints = intArrayOf(0, 5_000)),
        )

        val started = service.attempt(SESSION_ID, WorldRegion.BLACK_ROCK_VALLEY, EncounterAttemptSource.MOVEMENT)
        val firstAttack = service.act(SESSION_ID, EncounterAction.ATTACK)
        val secondAttack = service.act(SESSION_ID, EncounterAction.ATTACK)
        val victory = service.act(SESSION_ID, EncounterAction.ATTACK)

        val encounter = assertNotNull(started.encounter)
        assertEquals("beholder", encounter.monster.id.value)
        assertEquals("Beholder", encounter.monster.name)
        assertEquals(55, encounter.monster.life)
        assertTrue(encounter.log.any { it.message == "Beholder toma a iniciativa." })
        assertEquals(EncounterOutcome.ACTIVE, firstAttack.outcome)
        assertEquals(EncounterOutcome.ACTIVE, secondAttack.outcome)
        assertEquals(EncounterOutcome.VICTORY, victory.outcome)
        assertEquals(110, victory.experienceGained)
        assertEquals(110, repository.findById(SESSION_ID)?.progression?.experience?.value)
        assertEquals(setOf("greater_red_ruby", "eye_helmet"), victory.loot.map { it.itemId }.toSet())
        assertEquals(EncounterOutcome.VICTORY, repository.findById(SESSION_ID)?.activeMonsterEncounter?.outcome)
    }

    @Test
    fun `Triplex Pharum bear takes initiative and grants its configured experience and coat`() {
        val repository = repositoryWithSession()
        val session = requireNotNull(repository.findById(SESSION_ID))
        repository.save(
            session.copy(
                player = requireNotNull(session.player).copy(
                    life = Life(160),
                    maxLife = Life(160),
                ),
            ),
        )
        val service = service(
            repository,
            dice = FixedDiceRoller(20, 20, 20, 20, 20, 20),
            random = FixedEncounterRandom(ints = intArrayOf(0, 5_000)),
        )

        val started = service.attempt(SESSION_ID, WorldRegion.TRIPLE_LIGHTHOUSE, EncounterAttemptSource.MOVEMENT)
        val firstAttack = service.act(SESSION_ID, EncounterAction.ATTACK)
        val secondAttack = service.act(SESSION_ID, EncounterAction.ATTACK)
        val victory = service.act(SESSION_ID, EncounterAction.ATTACK)

        val encounter = assertNotNull(started.encounter)
        assertEquals("bear", encounter.monster.id.value)
        assertEquals("Bear", encounter.monster.name)
        assertEquals(48, encounter.monster.life)
        assertTrue(encounter.log.any { it.message == "Bear toma a iniciativa." })
        assertEquals(EncounterOutcome.ACTIVE, firstAttack.outcome)
        assertEquals(EncounterOutcome.ACTIVE, secondAttack.outcome)
        assertEquals(EncounterOutcome.VICTORY, victory.outcome)
        assertEquals(100, victory.experienceGained)
        assertEquals(100, repository.findById(SESSION_ID)?.progression?.experience?.value)
        assertEquals(listOf("bear_coat"), victory.loot.map { it.itemId })
    }

    @Test
    fun `Blue Fire Cave elder beholder takes initiative and grants its configured experience`() {
        val repository = repositoryWithSession()
        val session = requireNotNull(repository.findById(SESSION_ID))
        repository.save(
            session.copy(
                player = requireNotNull(session.player).copy(
                    life = Life(200),
                    maxLife = Life(200),
                ),
            ),
        )
        val service = service(
            repository,
            dice = FixedDiceRoller(20, 20, 20, 20, 20, 20, 20, 20),
            random = FixedEncounterRandom(ints = intArrayOf(1, 5_000)),
        )

        val started = service.attempt(SESSION_ID, WorldRegion.BLUE_FIRE_CAVE, EncounterAttemptSource.MOVEMENT)
        val firstAttack = service.act(SESSION_ID, EncounterAction.ATTACK)
        val secondAttack = service.act(SESSION_ID, EncounterAction.ATTACK)
        val thirdAttack = service.act(SESSION_ID, EncounterAction.ATTACK)
        val victory = service.act(SESSION_ID, EncounterAction.ATTACK)

        val encounter = assertNotNull(started.encounter)
        assertEquals("elder-beholder", encounter.monster.id.value)
        assertEquals("Elder Beholder", encounter.monster.name)
        assertEquals(68, encounter.monster.life)
        assertTrue(encounter.log.any { it.message == "Elder Beholder toma a iniciativa." })
        assertEquals(EncounterOutcome.ACTIVE, firstAttack.outcome)
        assertEquals(EncounterOutcome.ACTIVE, secondAttack.outcome)
        assertEquals(EncounterOutcome.ACTIVE, thirdAttack.outcome)
        assertEquals(EncounterOutcome.VICTORY, victory.outcome)
        assertEquals(150, victory.experienceGained)
        assertEquals(150, repository.findById(SESSION_ID)?.progression?.experience?.value)
        assertEquals(listOf("eye_helmet"), victory.loot.map { it.itemId })
    }

    private fun repositoryWithSession(): CaffeineGameSessionRepository =
        CaffeineGameSessionRepository().also { repository ->
            repository.save(
                GameSession(
                    id = SESSION_ID,
                    player = PlayerCharacter(
                        name = "Ayla",
                        life = Life(60),
                        maxLife = Life(60),
                        attributes = CharacterAttributes(attack = 3, defense = 2, agility = 1, wisdom = 4),
                        avatar = PlayerAvatar.FEMALE,
                    ),
                    npcs = emptyMap(),
                    memories = emptyMap(),
                    trust = emptyMap(),
                    worldFlags = emptySet(),
                    lifecycle = SessionLifecycle.NPC_SELECTION,
                ),
            )
        }

    private fun service(
        repository: CaffeineGameSessionRepository,
        dice: DiceRoller,
        random: EncounterRandom,
        clock: EncounterClock = MutableClock(1_000),
    ): RandomEncounterService =
        RandomEncounterService(
            repository = repository,
            rpgEngine = RpgEngine(dice),
            random = random,
            clock = clock,
        )

    private class FixedDiceRoller(private vararg val rolls: Int) : DiceRoller {
        private var index = 0

        override fun rollD20(): Int =
            rolls.getOrElse(index++) { rolls.last() }
    }

    private class MutableClock(var now: Long) : EncounterClock {
        override fun nowEpochMillis(): Long = now
    }

    private class FixedEncounterRandom(
        private val doubles: DoubleArray = doubleArrayOf(0.0),
        private val ints: IntArray = intArrayOf(1, 5_000),
    ) : EncounterRandom {
        private var doubleIndex = 0
        private var intIndex = 0

        override fun nextDouble(): Double =
            doubles.getOrElse(doubleIndex++) { doubles.last() }

        override fun nextInt(from: Int, until: Int): Int =
            ints.getOrElse(intIndex++) { ints.last() }.coerceIn(from, until - 1)
    }

    private companion object {
        val SESSION_ID = SessionId("encounter-test")
    }
}
