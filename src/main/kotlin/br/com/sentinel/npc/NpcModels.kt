package br.com.sentinel.npc

import br.com.sentinel.game.equipment.EquipmentId
import br.com.sentinel.game.equipment.EquipmentLoadout
import br.com.sentinel.game.session.CharacterAttributes
import br.com.sentinel.game.session.NpcId
import br.com.sentinel.world.WorldRegion

enum class NpcKind {
    CHARACTER,
    MONSTER,
    MERCHANT,
}

data class NpcDefinition(
    val id: NpcId,
    val name: String,
    val portrait: String,
    val avatar: String?,
    val location: String,
    val summary: String = "",
    val region: WorldRegion,
    val life: Int,
    val experienceReward: Int = 0,
    val initialTrust: Int,
    val attributes: CharacterAttributes,
    val attention: Int = 40,
    val equipment: EquipmentLoadout = EquipmentLoadout(),
    val inventory: List<EquipmentId> = emptyList(),
    val mapPosition: NpcMapPosition = NpcMapPosition(left = 42, top = 22),
    val kind: NpcKind = NpcKind.CHARACTER,
)

data class NpcMapPosition(
    val left: Int,
    val top: Int,
)
