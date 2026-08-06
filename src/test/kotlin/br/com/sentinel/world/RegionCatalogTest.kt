package br.com.sentinel.world

import kotlin.test.Test
import kotlin.test.assertEquals

class RegionCatalogTest {
    private val catalog = RegionCatalog()

    @Test
    fun `keeps nested areas out of the world map while exposing their parent hierarchy`() {
        assertEquals(
            listOf(
                WorldRegion.THE_GATE,
                WorldRegion.TRIPLE_LIGHTHOUSE,
                WorldRegion.CELTS_AND_ELVES,
                WorldRegion.CEMYTHER,
                WorldRegion.MORTEM_SELIUM,
                WorldRegion.CAPITAL_OMNIS,
            ),
            catalog.all().map { it.id },
        )
        assertEquals(
            listOf(WorldRegion.MISTY_FOREST),
            catalog.childrenOf(WorldRegion.CELTS_AND_ELVES).map { it.id },
        )
        assertEquals(
            listOf(WorldRegion.DARAX_VILLAGE),
            catalog.childrenOf(WorldRegion.TRIPLE_LIGHTHOUSE).map { it.id },
        )
        assertEquals(
            listOf(WorldRegion.BLACK_ROCK_VALLEY),
            catalog.childrenOf(WorldRegion.MISTY_FOREST).map { it.id },
        )
        assertEquals(
            listOf(WorldRegion.BLUE_FIRE_CAVE),
            catalog.childrenOf(WorldRegion.BLACK_ROCK_VALLEY).map { it.id },
        )
    }

    @Test
    fun `forest areas share their dedicated soundtrack`() {
        assertEquals(WorldSoundtracks.CHAINS_OF_FOREST, catalog.find(WorldRegion.MISTY_FOREST).soundtrack)
        assertEquals(WorldSoundtracks.CHAINS_OF_FOREST, catalog.find(WorldRegion.BLACK_ROCK_VALLEY).soundtrack)
        assertEquals(WorldSoundtracks.CHAINS_OF_FOREST, catalog.find(WorldRegion.BLUE_FIRE_CAVE).soundtrack)
    }

    @Test
    fun `Darax Village uses its dedicated soundtrack`() {
        assertEquals(WorldSoundtracks.DARAX_VILLAGE, catalog.find(WorldRegion.DARAX_VILLAGE).soundtrack)
    }
}
