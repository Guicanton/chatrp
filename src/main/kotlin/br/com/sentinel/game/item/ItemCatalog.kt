package br.com.sentinel.game.item

import br.com.sentinel.game.equipment.EquipmentRarity
import com.fasterxml.jackson.module.kotlin.jacksonObjectMapper
import com.fasterxml.jackson.module.kotlin.readValue

class ItemCatalog {
    private val byId: Map<ItemId, ItemDefinition>

    constructor() : this(ItemResourceLoader.load())

    constructor(definitions: List<ItemDefinition>) {
        byId = definitions.associateBy { it.id }
        require(byId.size == definitions.size) { "Item ids must be unique." }
        definitions.forEach(::validate)
    }

    fun all(): List<ItemDefinition> = byId.values.sortedBy { it.name }

    fun find(id: ItemId): ItemDefinition =
        byId[id] ?: error("Unknown item: ${id.value}.")

    fun findOrNull(id: ItemId): ItemDefinition? = byId[id]

    private fun validate(item: ItemDefinition) {
        require(item.id.value.matches(Regex("[a-z0-9_]+"))) {
            "Item id must use lowercase snake_case: ${item.id.value}."
        }
        require(item.name.isNotBlank()) { "Item ${item.id.value} name must not be blank." }
        require(item.description.isNotBlank()) { "Item ${item.id.value} description must not be blank." }
        require(item.icon.startsWith("/images/items/") && (item.icon.endsWith(".png") || item.icon.endsWith(".webp"))) {
            "Item ${item.id.value} icon must be a png or webp under /images/items/."
        }
        require(item.goldValue in 0..10_000) {
            "Item ${item.id.value} gold value must be between 0 and 10000."
        }
        item.healing?.let { healing ->
            require(healing.minHitPoints > 0) {
                "Item ${item.id.value} minimum healing must be greater than zero."
            }
            require(healing.maxHitPoints >= healing.minHitPoints) {
                "Item ${item.id.value} maximum healing must be at least its minimum healing."
            }
        }
    }
}

private object ItemResourceLoader {
    private val mapper = jacksonObjectMapper()

    fun load(): List<ItemDefinition> =
        mapper.readValue<List<ItemResource>>(readResource("game/items.json")).map { it.toDomain() }

    private fun readResource(path: String): String =
        requireNotNull(Thread.currentThread().contextClassLoader.getResourceAsStream(path)) {
            "Resource not found: $path."
        }.bufferedReader().use { it.readText() }
}

private data class ItemResource(
    val id: String,
    val name: String,
    val category: ItemCategory,
    val rarity: EquipmentRarity,
    val description: String,
    val icon: String,
    val goldValue: Int = 0,
    val healing: HealingEffect? = null,
) {
    fun toDomain(): ItemDefinition =
        ItemDefinition(
            id = ItemId(id),
            name = name,
            category = category,
            rarity = rarity,
            description = description,
            icon = icon,
            goldValue = goldValue,
            healing = healing,
        )
}
