package br.com.sentinel.world

enum class WorldRegion(
    val slug: String,
    val title: String,
    val subtitle: String,
    val teaser: String,
    val image: String,
    val soundtrack: String? = null,
    val parent: WorldRegion? = null,
    val mapPosition: RegionMapPosition? = null,
) {
    THE_GATE(
        slug = "the-gate",
        title = "O Portão",
        subtitle = "O limiar antigo onde vigia o Sentinela.",
        teaser = "Um antigo limiar guardado por juramentos e forcas ancestrais.",
        image = "/images/submap_the_gate.png",
        soundtrack = WorldSoundtracks.THE_GATE,
    ),
    TRIPLE_LIGHTHOUSE(
        slug = "triple-lighthouse",
        title = "Triplex Pharum",
        subtitle = "O triplo farol esta sempre a vigiar a costa.",
        teaser = "Tres luzes antigas vigiam a costa sem descanso.",
        image = "/images/submap-triple-lighthouse.png",
        soundtrack = WorldSoundtracks.TRIPLEX_PHARUM,
    ),
    DARAX_VILLAGE(
        slug = "darax-village",
        title = "Darax Village",
        subtitle = "Um vilarejo de pedra cravado entre montanhas asperas e antigas trilhas de Triplex Pharum.",
        teaser = "Chifres de pedra vigiam as ruas de Darax.",
        image = "/images/submap-darax-village.png",
        soundtrack = WorldSoundtracks.DARAX_VILLAGE,
        parent = TRIPLE_LIGHTHOUSE,
        mapPosition = RegionMapPosition(left = 72, top = 38),
    ),
    CELTS_AND_ELVES(
        slug = "celts-and-elves",
        title = "Celtae & Elphus ",
        subtitle = "Reino dos Celtas e Elfos, a improvavel irmandade.",
        teaser = "A improvavel irmandade dos celtas e elfos.",
        image = "/images/submap-celts-and-elves.png",
        soundtrack = WorldSoundtracks.CELTAE_ELPHUS,
    ),
    MISTY_FOREST(
        slug = "floresta-nevoeira",
        title = "Floresta Nevoeira",
        subtitle = "Uma mata antiga onde a névoa esconde caminhos, ruínas e olhos atentos.",
        teaser = "A névoa guarda caminhos que não se deixam mapear.",
        image = "/images/submap-floresta-nevoeira.png",
        soundtrack = WorldSoundtracks.CHAINS_OF_FOREST,
        parent = CELTS_AND_ELVES,
        mapPosition = RegionMapPosition(left = 40, top = 118),
    ),
    BLACK_ROCK_VALLEY(
        slug = "vale-das-rochas-negras",
        title = "Vale das Rochas Negras",
        subtitle = "Um vale de pedra enegrecida, ossadas antigas e trilhas que terminam em silêncio.",
        teaser = "Rochas negras vigiam o fundo da floresta.",
        image = "/images/submap-vale-das-rochas-negras.png",
        soundtrack = WorldSoundtracks.CHAINS_OF_FOREST,
        parent = MISTY_FOREST,
        mapPosition = RegionMapPosition(left = 46, top = 112),
    ),
    BLUE_FIRE_CAVE(
        slug = "caverna-do-fogo-azul",
        title = "Caverna do Fogo Azul",
        subtitle = "Uma caverna esquecida onde chamas azuis ardem sobre água negra e pedra antiga.",
        teaser = "Chamas azuis guiam a descida sob as rochas negras.",
        image = "/images/submap-caverna-do-fogo-azul.png",
        soundtrack = WorldSoundtracks.CHAINS_OF_FOREST,
        parent = BLACK_ROCK_VALLEY,
        mapPosition = RegionMapPosition(left = 64, top = 94),
    ),
    CEMYTHER(
        slug = "cemyther",
        title = "Cemyther",
        subtitle = "Reino dos Mortos, onde nenhum caminho aponta para fora.",
        teaser = "Reino dos Mortos, onde nenhum caminho aponta para fora.",
        image = "/images/submap-cemyther.png",
        soundtrack = WorldSoundtracks.CEMYTHER,
    ),
    MORTEM_SELIUM(
        slug = "mortem-selium",
        title = "Mortem Selium",
        subtitle = "Arena universal, onde todos os problemas do reino sao sanados.",
        teaser = "A arena universal onde o reino resolve seus conflitos.",
        image = "/images/submap-mortem-selium.png",
        soundtrack = WorldSoundtracks.MORTEM_SELIUM,
    ),
    CAPITAL_OMNIS(
        slug = "capital-omnis",
        title = "Capital Omnis",
        subtitle = "Principal Reino de Mundeos.",
        teaser = "O principal reino de Mundeos.",
        image = "/images/submap-capital-omnis.png",
        soundtrack = WorldSoundtracks.CAPITAL_OMNIS,
    );

    companion object {
        fun fromSlug(slug: String): WorldRegion =
            entries.firstOrNull { it.slug == slug } ?: error("Unknown region: $slug.")
    }
}

data class RegionDefinition(
    val id: WorldRegion,
    val name: String = id.title,
    val description: String = id.subtitle,
    val teaser: String = id.teaser,
    val image: String = id.image,
    val soundtrack: String? = id.soundtrack,
    val parent: WorldRegion? = id.parent,
    val mapPosition: RegionMapPosition? = id.mapPosition,
)

data class RegionMapPosition(
    val left: Int,
    val top: Int,
)
