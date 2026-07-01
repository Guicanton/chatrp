package br.com.sentinel.npc

import br.com.sentinel.game.equipment.EquipmentCatalog
import br.com.sentinel.game.equipment.EquipmentId
import br.com.sentinel.game.equipment.EquipmentLoadout
import com.fasterxml.jackson.module.kotlin.jacksonObjectMapper
import com.fasterxml.jackson.module.kotlin.readValue
import br.com.sentinel.game.session.CharacterAttributes
import br.com.sentinel.game.session.NpcId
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
        }
        validateEquipment(definitions, equipmentCatalog)
    }

    fun all(): List<NpcDefinition> = byId.values.sortedBy { it.name }

    fun find(id: NpcId): NpcDefinition =
        byId[id] ?: error("Unknown NPC: ${id.value}.")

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
    val location: String,
    val initialTrust: Int,
    val attention: Int,
    val attributes: CharacterAttributes,
    val equipment: NpcEquipmentResource,
) {
    fun toDomain(): NpcDefinition =
        NpcDefinition(
            id = NpcId(id),
            name = name,
            portrait = portrait,
            location = location,
            initialTrust = initialTrust,
            attributes = attributes,
            attention = attention,
            equipment = equipment.toDomain(),
        )
}

private data class NpcEquipmentResource(
    val handWeapon: String? = null,
    val shield: String? = null,
    val armor: String? = null,
    val helmet: String? = null,
) {
    fun toDomain(): EquipmentLoadout =
        EquipmentLoadout(
            handWeapon = handWeapon?.let(::EquipmentId),
            shield = shield?.let(::EquipmentId),
            armor = armor?.let(::EquipmentId),
            helmet = helmet?.let(::EquipmentId),
        )
}
