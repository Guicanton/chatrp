package br.com.sentinel.npc

import br.com.sentinel.game.equipment.EquipmentLoadout
import br.com.sentinel.game.session.CharacterAttributes
import br.com.sentinel.game.session.NpcId

data class NpcDefinition(
    val id: NpcId,
    val name: String,
    val portrait: String,
    val location: String,
    val initialTrust: Int,
    val attributes: CharacterAttributes,
    val attention: Int = 40,
    val equipment: EquipmentLoadout = EquipmentLoadout(),
)
