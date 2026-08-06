package br.com.sentinel.npc

import br.com.sentinel.game.equipment.EquipmentCatalog
import br.com.sentinel.game.equipment.EquipmentId
import br.com.sentinel.game.equipment.EquipmentLoadout
import com.fasterxml.jackson.module.kotlin.jacksonObjectMapper
import com.fasterxml.jackson.module.kotlin.readValue
import br.com.sentinel.game.session.CharacterAttributes
import br.com.sentinel.game.session.NpcId
import br.com.sentinel.world.WorldRegion
import org.springframework.stereotype.Component

@Component
class NpcCatalog {
    private val byId: Map<NpcId, NpcDefinition>

    constructor() : this(NpcResourceLoader.load(), EquipmentCatalog())

    constructor(
        definitions: List<NpcDefinition>,
        equipmentCatalog: EquipmentCatalog = EquipmentCatalog.empty(),
    ) {
        byId = definitions.associateBy { it.id }

        require(byId.size == definitions.size) { "NPC ids must be unique." }
        definitions.forEach { definition ->
            require(definition.attention in 0..50) { "NPC attention must be between 0 and 50." }
            require(definition.life > 0) { "NPC ${definition.id.value} life must be greater than zero." }
            require(definition.experienceReward >= 0) { "NPC ${definition.id.value} experience reward must not be negative." }
            require(definition.summary.isNotBlank()) { "NPC ${definition.id.value} summary must not be blank." }
            validateMapPosition(definition)
            validateAvatar(definition)
        }
        validateEquipment(definitions, equipmentCatalog)
        validateInventories(definitions, equipmentCatalog)
    }

    fun all(): List<NpcDefinition> = byId.values.sortedBy { it.name }

    fun inRegion(region: WorldRegion): List<NpcDefinition> =
        all().filter { it.region == region }

    fun find(id: NpcId): NpcDefinition =
        byId[id] ?: error("Unknown NPC: ${id.value}.")

    private fun validateAvatar(definition: NpcDefinition) {
        val avatar = definition.avatar ?: return

        require(avatar.startsWith("/images/npcs/")) {
            "NPC ${definition.id.value} avatar must be stored under /images/npcs/."
        }
        require(avatar.endsWith(".png") || avatar.endsWith(".webp") || avatar.endsWith(".jpg")) {
            "NPC ${definition.id.value} avatar must be a png, webp or jpg image."
        }
    }

    private fun validateMapPosition(definition: NpcDefinition) {
        require(definition.mapPosition.left in 0..220) {
            "NPC ${definition.id.value} mapPosition.left must be between 0 and 220."
        }
        require(definition.mapPosition.top in 0..220) {
            "NPC ${definition.id.value} mapPosition.top must be between 0 and 220."
        }
    }

    private fun validateEquipment(definitions: List<NpcDefinition>, equipmentCatalog: EquipmentCatalog) {
        val assigned = mutableSetOf<EquipmentId>()

        definitions.forEach { npc ->
            npc.equipment.entries().forEach { (slot, equipmentId) ->
                val item = equipmentCatalog.findOrNull(equipmentId)
                    ?: throw IllegalArgumentException("NPC ${npc.id.value} references unknown equipment ${equipmentId.value}.")
                require(item.slot == slot) {
                    "NPC ${npc.id.value} equips ${equipmentId.value} in $slot but item slot is ${item.slot}."
                }
                require(assigned.add(equipmentId)) {
                    "Equipment ${equipmentId.value} is assigned to more than one NPC."
                }
            }
        }
    }

    private fun validateInventories(definitions: List<NpcDefinition>, equipmentCatalog: EquipmentCatalog) {
        definitions.forEach { npc ->
            require(npc.kind == NpcKind.MERCHANT || npc.inventory.isEmpty()) {
                "Only merchant NPCs may define an inventory: ${npc.id.value}."
            }
            val equippedIds = npc.equipment.entries().map { (_, equipmentId) -> equipmentId }.toSet()
            npc.inventory.forEach { equipmentId ->
                require(equipmentCatalog.findOrNull(equipmentId) != null) {
                    "NPC ${npc.id.value} inventory references unknown equipment ${equipmentId.value}."
                }
                require(equipmentId !in equippedIds) {
                    "NPC ${npc.id.value} cannot sell equipped item ${equipmentId.value}."
                }
            }
        }
    }
}

private object NpcResourceLoader {
    private val mapper = jacksonObjectMapper()

    fun load(): List<NpcDefinition> =
        mapper.readValue<List<NpcResource>>(readResource("game/npcs.json")).map { it.toDomain() }

    private fun readResource(path: String): String =
        requireNotNull(Thread.currentThread().contextClassLoader.getResourceAsStream(path)) {
            "Resource not found: $path."
        }.bufferedReader().use { it.readText() }
}

private data class NpcResource(
    val id: String,
    val name: String,
    val portrait: String,
    val avatar: String?,
    val location: String,
    val summary: String,
    val region: WorldRegion,
    val life: Int,
    val experienceReward: Int,
    val initialTrust: Int,
    val attention: Int,
    val attributes: CharacterAttributes,
    val equipment: NpcEquipmentResource,
    val inventory: List<String> = emptyList(),
    val mapPosition: NpcMapPositionResource? = null,
    val kind: NpcKind = NpcKind.CHARACTER,
) {
    fun toDomain(): NpcDefinition =
        NpcDefinition(
            id = NpcId(id),
            name = name,
            portrait = portrait,
            avatar = avatar,
            location = location,
            summary = summary,
            region = region,
            life = life,
            experienceReward = experienceReward,
            initialTrust = initialTrust,
            attributes = attributes,
            attention = attention,
            equipment = equipment.toDomain(),
            inventory = inventory.map(::EquipmentId),
            mapPosition = mapPosition?.toDomain() ?: NpcMapPosition(left = 42, top = 22),
            kind = kind,
        )
}

private data class NpcMapPositionResource(
    val left: Int,
    val top: Int,
) {
    fun toDomain(): NpcMapPosition =
        NpcMapPosition(left = left, top = top)
}

private data class NpcEquipmentResource(
    val handWeapon: String? = null,
    val shield: String? = null,
    val armor: String? = null,
    val legs: String? = null,
    val helmet: String? = null,
) {
    fun toDomain(): EquipmentLoadout =
        EquipmentLoadout(
            handWeapon = handWeapon?.let(::EquipmentId),
            shield = shield?.let(::EquipmentId),
            armor = armor?.let(::EquipmentId),
            legs = legs?.let(::EquipmentId),
            helmet = helmet?.let(::EquipmentId),
        )
}
