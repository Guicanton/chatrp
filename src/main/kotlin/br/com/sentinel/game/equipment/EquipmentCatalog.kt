package br.com.sentinel.game.equipment

import br.com.sentinel.game.session.CharacterAttributes
import com.fasterxml.jackson.module.kotlin.jacksonObjectMapper
import com.fasterxml.jackson.module.kotlin.readValue
import org.springframework.stereotype.Component

@Component
class EquipmentCatalog(
    definitions: List<EquipmentDefinition> = EquipmentResourceLoader.load(),
) {
    private val byId = definitions.associateBy { it.id }

    init {
        require(byId.size == definitions.size) { "Equipment ids must be unique." }
        definitions.forEach { definition ->
            require(definition.category.compatibleSlot() == definition.slot) {
                "Equipment ${definition.id.value} category ${definition.category} is not compatible with slot ${definition.slot}."
            }
            require(definition.goldValue in 1..10_000) {
                "Equipment ${definition.id.value} gold value must be between 1 and 10000."
            }
        }
    }

    fun all(): List<EquipmentDefinition> = byId.values.sortedBy { it.name }

    fun find(id: EquipmentId): EquipmentDefinition =
        byId[id] ?: error("Unknown equipment: ${id.value}.")

    fun findOrNull(id: EquipmentId): EquipmentDefinition? = byId[id]

    fun effectiveAttributes(base: CharacterAttributes, loadout: EquipmentLoadout): CharacterAttributes {
        val items = loadout.entries().map { (_, equipmentId) -> find(equipmentId) }

        return base.copy(
            attack = base.attack + items.sumOf { it.attackBonus },
            defense = base.defense + items.sumOf { it.defenseBonus },
            agility = base.agility + items.sumOf { it.agilityBonus },
        )
    }

    companion object {
        fun empty(): EquipmentCatalog = EquipmentCatalog(emptyList())
    }
}

private object EquipmentResourceLoader {
    private val mapper = jacksonObjectMapper()

    fun load(): List<EquipmentDefinition> =
        mapper.readValue<List<EquipmentResource>>(readResource("game/equipment.json")).map { it.toDomain() }

    private fun readResource(path: String): String =
        requireNotNull(Thread.currentThread().contextClassLoader.getResourceAsStream(path)) {
            "Resource not found: $path."
        }.bufferedReader().use { it.readText() }
}

private data class EquipmentResource(
    val id: String,
    val name: String,
    val slot: EquipmentSlot,
    val category: EquipmentCategory,
    val rarity: EquipmentRarity,
    val attackBonus: Int,
    val defenseBonus: Int,
    val agilityBonus: Int = 0,
    val description: String,
    val goldValue: Int,
    val icon: String? = null,
    val loreRef: String? = null,
) {
    fun toDomain(): EquipmentDefinition =
        EquipmentDefinition(
            id = EquipmentId(id),
            name = name,
            slot = slot,
            category = category,
            rarity = rarity,
            attackBonus = attackBonus,
            defenseBonus = defenseBonus,
            agilityBonus = agilityBonus,
            description = description,
            goldValue = goldValue,
            icon = icon,
            loreRef = loreRef,
        )
}

private fun EquipmentCategory.compatibleSlot(): EquipmentSlot =
    when (this) {
        EquipmentCategory.SWORD,
        EquipmentCategory.DAGGER,
        EquipmentCategory.AXE,
        EquipmentCategory.CLUB,
        EquipmentCategory.SPEAR,
        EquipmentCategory.SCYTHE,
        EquipmentCategory.WAND,
        EquipmentCategory.STAFF,
        EquipmentCategory.LUTE,
        EquipmentCategory.CROSSBOW,
        -> EquipmentSlot.HAND_WEAPON
        EquipmentCategory.SHIELD -> EquipmentSlot.SHIELD
        EquipmentCategory.ARMOR -> EquipmentSlot.ARMOR
        EquipmentCategory.LEGS -> EquipmentSlot.LEGS
        EquipmentCategory.HELMET -> EquipmentSlot.HELMET
    }
