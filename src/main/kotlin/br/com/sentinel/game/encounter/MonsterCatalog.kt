package br.com.sentinel.game.encounter

import br.com.sentinel.game.session.CharacterAttributes
import br.com.sentinel.game.equipment.EquipmentCatalog
import br.com.sentinel.game.equipment.EquipmentId
import br.com.sentinel.game.item.ItemCatalog
import br.com.sentinel.game.item.ItemId
import br.com.sentinel.world.WorldRegion
import com.fasterxml.jackson.module.kotlin.jacksonObjectMapper
import com.fasterxml.jackson.module.kotlin.readValue

class MonsterCatalog private constructor(
    definitions: List<MonsterDefinition>,
    private val itemCatalog: ItemCatalog,
    private val equipmentCatalog: EquipmentCatalog,
) {
    private val byId: Map<MonsterId, MonsterDefinition>

    constructor() : this(MonsterResourceLoader.load(), ItemCatalog(), EquipmentCatalog())

    constructor(definitions: List<MonsterDefinition>) : this(definitions, ItemCatalog(), EquipmentCatalog())

    init {
        byId = definitions.associateBy { it.id }
        require(byId.size == definitions.size) { "Monster ids must be unique." }
        definitions.forEach(::validate)
    }

    fun all(): List<MonsterDefinition> = byId.values.sortedBy { it.name }

    fun inRegion(region: WorldRegion): List<MonsterDefinition> =
        all().filter { region in it.regions }

    fun find(id: MonsterId): MonsterDefinition =
        byId[id] ?: error("Unknown monster: ${id.value}.")

    private fun validate(monster: MonsterDefinition) {
        require(monster.id.value.matches(Regex("[a-z0-9-]+"))) {
            "Monster id must use lowercase kebab-case: ${monster.id.value}."
        }
        require(monster.name.isNotBlank()) { "Monster ${monster.id.value} name must not be blank." }
        require(monster.description.isNotBlank()) { "Monster ${monster.id.value} description must not be blank." }
        require(monster.life > 0) { "Monster ${monster.id.value} life must be greater than zero." }
        require(monster.experienceReward >= 0) {
            "Monster ${monster.id.value} experience reward must not be negative."
        }
        require(monster.regions.isNotEmpty()) { "Monster ${monster.id.value} must belong to at least one region." }
        require(monster.movementSpawnChance in 0.0..1.0) {
            "Monster ${monster.id.value} movement spawn chance must be between 0 and 1."
        }
        require(monster.idleSpawnChance in 0.0..1.0) {
            "Monster ${monster.id.value} idle spawn chance must be between 0 and 1."
        }
        require(monster.idleSpawnChance <= monster.movementSpawnChance) {
            "Monster ${monster.id.value} idle chance must not exceed movement chance."
        }
        require(monster.fleeChance in 0.0..1.0) {
            "Monster ${monster.id.value} flee chance must be between 0 and 1."
        }
        monster.lootTable.forEach { loot ->
            require(loot.itemId.isNotBlank()) { "Monster ${monster.id.value} loot item id must not be blank." }
            require(loot.dropChance in 0.0..1.0) {
                "Monster ${monster.id.value} loot chance must be between 0 and 1 for ${loot.itemId}."
            }
            require(loot.minQuantity > 0 && loot.maxQuantity >= loot.minQuantity) {
                "Monster ${monster.id.value} loot quantity is invalid for ${loot.itemId}."
            }
            when (loot.kind) {
                MonsterLootKind.ITEM -> require(itemCatalog.findOrNull(ItemId(loot.itemId)) != null) {
                    "Monster ${monster.id.value} references unknown item ${loot.itemId}."
                }
                MonsterLootKind.EQUIPMENT -> require(equipmentCatalog.findOrNull(EquipmentId(loot.itemId)) != null) {
                    "Monster ${monster.id.value} references unknown equipment ${loot.itemId}."
                }
            }
        }
        monster.regionSpawnChances.forEach { (region, chances) ->
            require(region in monster.regions) {
                "Monster ${monster.id.value} cannot override a region where it does not appear: ${region.name}."
            }
            require(chances.movementSpawnChance in 0.0..1.0) {
                "Monster ${monster.id.value} movement override must be between 0 and 1 for ${region.name}."
            }
            require(chances.idleSpawnChance in 0.0..1.0) {
                "Monster ${monster.id.value} idle override must be between 0 and 1 for ${region.name}."
            }
            require(chances.idleSpawnChance <= chances.movementSpawnChance) {
                "Monster ${monster.id.value} idle override must not exceed movement for ${region.name}."
            }
        }
        require(monster.avatar.startsWith("/images/monsters/") && monster.avatar.endsWith(".webp")) {
            "Monster ${monster.id.value} avatar must be a webp under /images/monsters/."
        }
        require(monster.combatImage.startsWith("/images/monsters/") && monster.combatImage.endsWith(".webp")) {
            "Monster ${monster.id.value} combat image must be a webp under /images/monsters/."
        }
    }
}

private object MonsterResourceLoader {
    private val mapper = jacksonObjectMapper()

    fun load(): List<MonsterDefinition> =
        mapper.readValue<List<MonsterResource>>(readResource("game/monsters.json")).map { it.toDomain() }

    private fun readResource(path: String): String =
        requireNotNull(Thread.currentThread().contextClassLoader.getResourceAsStream(path)) {
            "Resource not found: $path."
        }.bufferedReader().use { it.readText() }
}

private data class MonsterResource(
    val id: String,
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
) {
    fun toDomain(): MonsterDefinition =
        MonsterDefinition(
            id = MonsterId(id),
            name = name,
            description = description,
            life = life,
            experienceReward = experienceReward,
            attributes = attributes,
            avatar = avatar,
            combatImage = combatImage,
            regions = regions,
            movementSpawnChance = movementSpawnChance,
            idleSpawnChance = idleSpawnChance,
            fleeChance = fleeChance,
            lootTable = lootTable,
            regionSpawnChances = regionSpawnChances,
        )
}
