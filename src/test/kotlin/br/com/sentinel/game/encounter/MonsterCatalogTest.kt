package br.com.sentinel.game.encounter

import br.com.sentinel.world.WorldRegion
import kotlin.io.path.Path
import kotlin.io.path.readBytes
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class MonsterCatalogTest {
    @Test
    fun `loads the wild monsters with their regional encounter chances`() {
        val catalog = MonsterCatalog()
        val wolf = catalog.find(MonsterId("wild-wolf"))
        val boar = catalog.find(MonsterId("brown-boar"))
        val bear = catalog.find(MonsterId("bear"))
        val minotaur = catalog.find(MonsterId("minotaur"))
        val minotaurGuard = catalog.find(MonsterId("minotaur-guard"))
        val minotaurArcher = catalog.find(MonsterId("minotaur-archer"))
        val rat = catalog.find(MonsterId("spined-rat"))
        val bat = catalog.find(MonsterId("long-wing-bat"))
        val cyclops = catalog.find(MonsterId("odious-cyclops"))
        val smoghoul = catalog.find(MonsterId("smoghoul"))
        val skeleton = catalog.find(MonsterId("skeleton"))
        val soldierSkeleton = catalog.find(MonsterId("soldier-skeleton"))
        val beholder = catalog.find(MonsterId("beholder"))
        val elderBeholder = catalog.find(MonsterId("elder-beholder"))

        assertEquals("Lobo Selvagem", wolf.name)
        assertEquals(18, wolf.life)
        assertEquals(10, wolf.experienceReward)
        assertEquals(setOf(WorldRegion.TRIPLE_LIGHTHOUSE), wolf.regions)
        assertEquals(
            MonsterLootEntry(MonsterLootKind.ITEM, "ham_food", dropChance = 0.35),
            wolf.lootTable.single(),
        )
        assertEquals("Javali Marrom", boar.name)
        assertEquals(14, boar.life)
        assertEquals(8, boar.experienceReward)
        assertEquals(setOf(WorldRegion.TRIPLE_LIGHTHOUSE, WorldRegion.THE_GATE), boar.regions)
        assertEquals(
            MonsterLootEntry(MonsterLootKind.ITEM, "ham_food", dropChance = 0.6),
            boar.lootTable.single(),
        )
        assertTrue(boar.attributes.attack < wolf.attributes.attack)
        assertTrue(boar.attributes.agility < wolf.attributes.agility)
        assertTrue(boar.movementSpawnChance < wolf.movementSpawnChance)
        assertTrue(boar.idleSpawnChance < wolf.idleSpawnChance)
        assertEquals("Bear", bear.name)
        assertEquals(48, bear.life)
        assertEquals(100, bear.experienceReward)
        assertEquals(setOf(WorldRegion.TRIPLE_LIGHTHOUSE, WorldRegion.DARAX_VILLAGE), bear.regions)
        assertTrue(bear.life > soldierSkeleton.life)
        assertTrue(bear.attributes.attack > soldierSkeleton.attributes.attack)
        assertTrue(bear.attributes.defense > soldierSkeleton.attributes.defense)
        assertEquals(0.08, bear.movementSpawnChance)
        assertEquals(0.03, bear.idleSpawnChance)
        assertTrue(bear.idleSpawnChance < bear.movementSpawnChance)
        assertEquals(0.04, bear.spawnChance(WorldRegion.DARAX_VILLAGE, EncounterAttemptSource.MOVEMENT))
        assertEquals(0.015, bear.spawnChance(WorldRegion.DARAX_VILLAGE, EncounterAttemptSource.IDLE))
        assertTrue(
            bear.spawnChance(WorldRegion.DARAX_VILLAGE, EncounterAttemptSource.MOVEMENT) <
                bear.spawnChance(WorldRegion.TRIPLE_LIGHTHOUSE, EncounterAttemptSource.MOVEMENT),
        )
        assertEquals(
            MonsterLootEntry(MonsterLootKind.EQUIPMENT, "bear_coat", dropChance = 0.2),
            bear.lootTable.single(),
        )
        assertEquals("Minotaur", minotaur.name)
        assertEquals(100, minotaur.life)
        assertEquals(120, minotaur.experienceReward)
        assertEquals(5, minotaur.attributes.attack)
        assertEquals("Minotaur Guard", minotaurGuard.name)
        assertEquals(120, minotaurGuard.life)
        assertEquals(180, minotaurGuard.experienceReward)
        assertTrue(minotaurGuard.attributes.attack > minotaur.attributes.attack)
        assertEquals(
            MonsterLootEntry(MonsterLootKind.EQUIPMENT, "guard_legs", dropChance = 0.15),
            minotaurGuard.lootTable.single(),
        )
        assertEquals("Minotaur Archer", minotaurArcher.name)
        assertEquals(100, minotaurArcher.life)
        assertEquals(150, minotaurArcher.experienceReward)
        assertTrue(minotaurArcher.attributes.agility > minotaur.attributes.agility)
        listOf(minotaur, minotaurGuard, minotaurArcher).forEach { monster ->
            assertEquals(setOf(WorldRegion.DARAX_VILLAGE), monster.regions)
            assertEquals(0.06, monster.movementSpawnChance)
            assertEquals(0.022, monster.idleSpawnChance)
        }
        assertEquals("Rato Esporado", rat.name)
        assertEquals(10, rat.life)
        assertEquals(5, rat.experienceReward)
        assertEquals(
            setOf(WorldRegion.TRIPLE_LIGHTHOUSE, WorldRegion.THE_GATE, WorldRegion.CEMYTHER),
            rat.regions,
        )
        assertTrue(rat.life < boar.life)
        assertTrue(rat.experienceReward < boar.experienceReward)
        assertTrue(rat.spawnChance(WorldRegion.TRIPLE_LIGHTHOUSE, EncounterAttemptSource.MOVEMENT) < wolf.movementSpawnChance)
        assertTrue(rat.spawnChance(WorldRegion.TRIPLE_LIGHTHOUSE, EncounterAttemptSource.MOVEMENT) > boar.movementSpawnChance)
        assertTrue(rat.spawnChance(WorldRegion.TRIPLE_LIGHTHOUSE, EncounterAttemptSource.IDLE) < wolf.idleSpawnChance)
        assertTrue(rat.spawnChance(WorldRegion.TRIPLE_LIGHTHOUSE, EncounterAttemptSource.IDLE) > boar.idleSpawnChance)
        assertTrue(
            rat.spawnChance(WorldRegion.CEMYTHER, EncounterAttemptSource.MOVEMENT) >
                rat.spawnChance(WorldRegion.TRIPLE_LIGHTHOUSE, EncounterAttemptSource.MOVEMENT),
        )
        assertTrue(
            rat.spawnChance(WorldRegion.CEMYTHER, EncounterAttemptSource.IDLE) >
                rat.spawnChance(WorldRegion.TRIPLE_LIGHTHOUSE, EncounterAttemptSource.IDLE),
        )
        assertEquals("Morcego Asa Longa", bat.name)
        assertEquals(12, bat.life)
        assertEquals(5, bat.experienceReward)
        assertEquals(setOf(WorldRegion.CEMYTHER), bat.regions)
        assertTrue(bat.life > rat.life)
        assertTrue(bat.attributes.attack > rat.attributes.attack)
        assertTrue(bat.attributes.agility > rat.attributes.agility)
        assertEquals(rat.spawnChance(WorldRegion.CEMYTHER, EncounterAttemptSource.MOVEMENT), bat.movementSpawnChance)
        assertEquals(rat.spawnChance(WorldRegion.CEMYTHER, EncounterAttemptSource.IDLE), bat.idleSpawnChance)
        assertEquals("Ciclope Odioso", cyclops.name)
        assertEquals(60, cyclops.life)
        assertEquals(75, cyclops.experienceReward)
        assertEquals(setOf(WorldRegion.MORTEM_SELIUM), cyclops.regions)
        assertTrue(cyclops.attributes.attack > wolf.attributes.attack)
        assertTrue(cyclops.attributes.defense > wolf.attributes.defense)
        assertEquals(rat.spawnChance(WorldRegion.CEMYTHER, EncounterAttemptSource.MOVEMENT), cyclops.movementSpawnChance)
        assertEquals(rat.spawnChance(WorldRegion.CEMYTHER, EncounterAttemptSource.IDLE), cyclops.idleSpawnChance)
        assertEquals(
            MonsterLootEntry(MonsterLootKind.EQUIPMENT, "guard_legs", dropChance = 0.15),
            cyclops.lootTable.single(),
        )
        assertEquals("Smoghoul", smoghoul.name)
        assertEquals(24, smoghoul.life)
        assertEquals(50, smoghoul.experienceReward)
        assertEquals(setOf(WorldRegion.CEMYTHER), smoghoul.regions)
        assertTrue(smoghoul.attributes.attack > wolf.attributes.attack)
        assertTrue(smoghoul.life > wolf.life)
        assertTrue(smoghoul.movementSpawnChance < rat.spawnChance(WorldRegion.CEMYTHER, EncounterAttemptSource.MOVEMENT))
        assertTrue(smoghoul.movementSpawnChance < bat.movementSpawnChance)
        assertTrue(smoghoul.idleSpawnChance < rat.spawnChance(WorldRegion.CEMYTHER, EncounterAttemptSource.IDLE))
        assertTrue(smoghoul.idleSpawnChance < bat.idleSpawnChance)
        assertEquals("Skeleton", skeleton.name)
        assertEquals(30, skeleton.life)
        assertEquals(70, skeleton.experienceReward)
        assertEquals(setOf(WorldRegion.MISTY_FOREST), skeleton.regions)
        assertTrue(skeleton.life > smoghoul.life)
        assertTrue(skeleton.attributes.attack > smoghoul.attributes.attack)
        assertTrue(skeleton.attributes.defense > smoghoul.attributes.defense)
        assertTrue(skeleton.movementSpawnChance in 0.06..0.14)
        assertTrue(skeleton.idleSpawnChance in 0.02..0.05)
        assertTrue(skeleton.idleSpawnChance < skeleton.movementSpawnChance)
        assertEquals(
            listOf(
                MonsterLootEntry(MonsterLootKind.ITEM, "raw_red_ruby", dropChance = 0.15),
                MonsterLootEntry(MonsterLootKind.EQUIPMENT, "old_simple_sword", dropChance = 0.2),
            ),
            skeleton.lootTable,
        )
        assertEquals("Soldier Skeleton", soldierSkeleton.name)
        assertEquals(36, soldierSkeleton.life)
        assertEquals(85, soldierSkeleton.experienceReward)
        assertEquals(setOf(WorldRegion.MISTY_FOREST, WorldRegion.BLACK_ROCK_VALLEY), soldierSkeleton.regions)
        assertTrue(soldierSkeleton.life > skeleton.life)
        assertTrue(soldierSkeleton.attributes.attack > skeleton.attributes.attack)
        assertTrue(soldierSkeleton.attributes.defense > skeleton.attributes.defense)
        assertEquals(0.09, soldierSkeleton.movementSpawnChance)
        assertEquals(0.03, soldierSkeleton.idleSpawnChance)
        assertTrue(soldierSkeleton.idleSpawnChance < soldierSkeleton.movementSpawnChance)
        assertEquals(
            listOf(MonsterLootEntry(MonsterLootKind.EQUIPMENT, "old_simple_shield", dropChance = 0.2)),
            soldierSkeleton.lootTable,
        )
        assertEquals("Beholder", beholder.name)
        assertEquals(55, beholder.life)
        assertEquals(110, beholder.experienceReward)
        assertEquals(setOf(WorldRegion.BLACK_ROCK_VALLEY, WorldRegion.BLUE_FIRE_CAVE), beholder.regions)
        assertTrue(beholder.life > soldierSkeleton.life)
        assertTrue(beholder.attributes.defense > soldierSkeleton.attributes.defense)
        assertTrue(beholder.attributes.agility > soldierSkeleton.attributes.agility)
        assertEquals(0.09, beholder.movementSpawnChance)
        assertEquals(0.032, beholder.idleSpawnChance)
        assertEquals(0.16, beholder.spawnChance(WorldRegion.BLUE_FIRE_CAVE, EncounterAttemptSource.MOVEMENT))
        assertEquals(0.058, beholder.spawnChance(WorldRegion.BLUE_FIRE_CAVE, EncounterAttemptSource.IDLE))
        assertTrue(beholder.idleSpawnChance < beholder.movementSpawnChance)
        assertEquals(
            listOf(
                MonsterLootEntry(MonsterLootKind.ITEM, "greater_red_ruby", dropChance = 0.15),
                MonsterLootEntry(MonsterLootKind.EQUIPMENT, "eye_helmet", dropChance = 0.15),
            ),
            beholder.lootTable,
        )
        assertEquals("Elder Beholder", elderBeholder.name)
        assertEquals(68, elderBeholder.life)
        assertEquals(150, elderBeholder.experienceReward)
        assertEquals(setOf(WorldRegion.BLUE_FIRE_CAVE), elderBeholder.regions)
        assertTrue(elderBeholder.life > beholder.life)
        assertTrue(elderBeholder.attributes.attack > beholder.attributes.attack)
        assertTrue(elderBeholder.attributes.defense > beholder.attributes.defense)
        assertTrue(elderBeholder.attributes.agility > beholder.attributes.agility)
        assertEquals(0.06, elderBeholder.movementSpawnChance)
        assertEquals(0.022, elderBeholder.idleSpawnChance)
        assertTrue(elderBeholder.idleSpawnChance < elderBeholder.movementSpawnChance)
        assertEquals(
            listOf(MonsterLootEntry(MonsterLootKind.EQUIPMENT, "eye_helmet", dropChance = 0.25)),
            elderBeholder.lootTable,
        )
        assertTrue(wolf.idleSpawnChance < wolf.movementSpawnChance)
        assertEquals(setOf(wolf, boar, bear, rat), catalog.inRegion(WorldRegion.TRIPLE_LIGHTHOUSE).toSet())
        assertEquals(setOf(boar, rat), catalog.inRegion(WorldRegion.THE_GATE).toSet())
        assertEquals(setOf(rat, bat, smoghoul), catalog.inRegion(WorldRegion.CEMYTHER).toSet())
        assertEquals(setOf(cyclops), catalog.inRegion(WorldRegion.MORTEM_SELIUM).toSet())
        assertEquals(setOf(skeleton, soldierSkeleton), catalog.inRegion(WorldRegion.MISTY_FOREST).toSet())
        assertEquals(setOf(soldierSkeleton, beholder), catalog.inRegion(WorldRegion.BLACK_ROCK_VALLEY).toSet())
        assertEquals(setOf(beholder, elderBeholder), catalog.inRegion(WorldRegion.BLUE_FIRE_CAVE).toSet())
        assertEquals(setOf(bear, minotaur, minotaurGuard, minotaurArcher), catalog.inRegion(WorldRegion.DARAX_VILLAGE).toSet())
        assertTrue(catalog.all().all { monster -> monster.lootTable.none { it.dropChance !in 0.0..1.0 } })
    }

    @Test
    fun `wild monster assets are committed as non-empty WebP files`() {
        listOf(
            "wild-wolf-avatar.webp",
            "wild-wolf-combat.webp",
            "brown-boar-avatar.webp",
            "brown-boar-combat.webp",
            "bear-avatar.webp",
            "bear-combat.webp",
            "minotaur-avatar.webp",
            "minotaur-combat-v2.webp",
            "minotaur-guard-avatar.webp",
            "minotaur-guard-combat-v2.webp",
            "minotaur-archer-avatar.webp",
            "minotaur-archer-combat-v2.webp",
            "spined-rat-avatar.webp",
            "spined-rat-combat.webp",
            "long-wing-bat-avatar.webp",
            "long-wing-bat-combat.webp",
            "odious-cyclops-avatar.webp",
            "odious-cyclops-combat-v2.webp",
            "smoghoul-avatar.webp",
            "smoghoul-combat.webp",
            "skeleton-avatar.webp",
            "skeleton-combat.webp",
            "soldier-skeleton-avatar.webp",
            "soldier-skeleton-combat.webp",
            "beholder-avatar.webp",
            "beholder-combat-v2.webp",
            "elder-beholder-avatar.webp",
            "elder-beholder-combat-v2.webp",
        ).forEach { fileName ->
            val bytes = Path("src/main/resources/static/images/monsters/$fileName").readBytes()

            assertTrue(bytes.size > 10_000, "$fileName must contain a production asset.")
            assertEquals("RIFF", bytes.copyOfRange(0, 4).decodeToString())
            assertEquals("WEBP", bytes.copyOfRange(8, 12).decodeToString())
        }
    }
}
