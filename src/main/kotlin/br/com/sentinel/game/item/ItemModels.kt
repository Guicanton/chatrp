package br.com.sentinel.game.item

import br.com.sentinel.game.equipment.EquipmentRarity

@JvmInline
value class ItemId(val value: String)

enum class ItemCategory {
    FOOD,
    MATERIAL,
    QUEST,
}

data class ItemDefinition(
    val id: ItemId,
    val name: String,
    val category: ItemCategory,
    val rarity: EquipmentRarity,
    val description: String,
    val icon: String,
    val goldValue: Int = 0,
    val healing: HealingEffect? = null,
)

data class HealingEffect(
    val minHitPoints: Int,
    val maxHitPoints: Int,
)
