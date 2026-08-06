package br.com.sentinel.game.equipment

@JvmInline
value class EquipmentId(val value: String)

enum class EquipmentSlot {
    HAND_WEAPON,
    SHIELD,
    ARMOR,
    HELMET,
    LEGS,
}

enum class EquipmentCategory {
    SWORD,
    DAGGER,
    AXE,
    CLUB,
    SPEAR,
    SCYTHE,
    WAND,
    STAFF,
    LUTE,
    CROSSBOW,
    SHIELD,
    ARMOR,
    LEGS,
    HELMET,
}

enum class EquipmentRarity {
    COMMON,
    UNCOMMON,
    RARE,
    EPIC,
    LEGENDARY,
}

data class EquipmentDefinition(
    val id: EquipmentId,
    val name: String,
    val slot: EquipmentSlot,
    val category: EquipmentCategory,
    val rarity: EquipmentRarity,
    val attackBonus: Int,
    val defenseBonus: Int,
    val agilityBonus: Int = 0,
    val description: String,
    val goldValue: Int = 1,
    val icon: String? = null,
    val loreRef: String? = null,
)

data class EquipmentLoadout(
    val handWeapon: EquipmentId? = null,
    val shield: EquipmentId? = null,
    val armor: EquipmentId? = null,
    val legs: EquipmentId? = null,
    val helmet: EquipmentId? = null,
) {
    fun entries(): List<Pair<EquipmentSlot, EquipmentId>> =
        listOfNotNull(
            handWeapon?.let { EquipmentSlot.HAND_WEAPON to it },
            shield?.let { EquipmentSlot.SHIELD to it },
            armor?.let { EquipmentSlot.ARMOR to it },
            legs?.let { EquipmentSlot.LEGS to it },
            helmet?.let { EquipmentSlot.HELMET to it },
        )

    fun get(slot: EquipmentSlot): EquipmentId? =
        when (slot) {
            EquipmentSlot.HAND_WEAPON -> handWeapon
            EquipmentSlot.SHIELD -> shield
            EquipmentSlot.ARMOR -> armor
            EquipmentSlot.LEGS -> legs
            EquipmentSlot.HELMET -> helmet
        }

    fun equip(slot: EquipmentSlot, id: EquipmentId?): EquipmentLoadout =
        when (slot) {
            EquipmentSlot.HAND_WEAPON -> copy(handWeapon = id)
            EquipmentSlot.SHIELD -> copy(shield = id)
            EquipmentSlot.ARMOR -> copy(armor = id)
            EquipmentSlot.LEGS -> copy(legs = id)
            EquipmentSlot.HELMET -> copy(helmet = id)
        }
}
