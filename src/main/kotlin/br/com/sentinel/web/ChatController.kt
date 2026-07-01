package br.com.sentinel.web

import br.com.sentinel.conversation.ConversationAction
import br.com.sentinel.conversation.ConversationEngine
import br.com.sentinel.conversation.CombatSummary
import br.com.sentinel.conversation.TheftSummary
import br.com.sentinel.game.equipment.EquipmentCatalog
import br.com.sentinel.game.equipment.EquipmentDefinition
import br.com.sentinel.game.equipment.EquipmentLoadout
import br.com.sentinel.game.equipment.EquipmentSlot
import br.com.sentinel.game.session.CharacterCreationRequest
import br.com.sentinel.game.session.CharacterCreationService
import br.com.sentinel.game.session.GameSessionRepository
import br.com.sentinel.game.session.NpcId
import br.com.sentinel.game.session.SessionId
import br.com.sentinel.game.world.WorldStateEngine
import br.com.sentinel.npc.NpcCatalog
import org.springframework.http.MediaType
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RestController

@RestController
class ChatController(
    private val characterCreationService: CharacterCreationService,
    private val repository: GameSessionRepository,
    private val npcCatalog: NpcCatalog,
    private val conversationEngine: ConversationEngine,
    private val equipmentCatalog: EquipmentCatalog = EquipmentCatalog(),
    private val worldStateEngine: WorldStateEngine = WorldStateEngine(),
) {
    @GetMapping("/", produces = [MediaType.TEXT_HTML_VALUE])
    fun home(): String = CharacterCreationPage.render()

    @PostMapping("/api/session")
    fun createSession(@RequestBody request: CreateSessionRequest): CreateSessionResponse {
        val session = characterCreationService.createSession(
            CharacterCreationRequest(
                name = request.name,
                attack = request.attack,
                defense = request.defense,
                agility = request.agility,
                wisdom = request.wisdom,
            ),
        )
        repository.save(session)

        return CreateSessionResponse(session.id.value)
    }

    @GetMapping("/npcs", produces = [MediaType.TEXT_HTML_VALUE])
    fun npcs(): String = NpcSelectionPage.render(npcCatalog.all())

    @GetMapping("/api/npcs")
    fun npcList() = npcCatalog.all()

    @PostMapping("/api/session/{sessionId}/npc/{npcId}/select")
    fun selectNpc(
        @PathVariable sessionId: String,
        @PathVariable npcId: String,
    ) {
        val id = SessionId(sessionId)
        val session = repository.findById(id) ?: error("Session not found: $sessionId.")
        repository.save(worldStateEngine.selectNpc(session, NpcId(npcId)))
    }

    @GetMapping("/conversation/{npcId}", produces = [MediaType.TEXT_HTML_VALUE])
    fun conversation(@PathVariable npcId: String): String =
        ConversationPage.render(npcCatalog.find(NpcId(npcId)))

    @GetMapping("/api/session/{sessionId}/npc/{npcId}/history")
    fun history(
        @PathVariable sessionId: String,
        @PathVariable npcId: String,
    ): ConversationHistoryResponse {
        val id = NpcId(npcId)
        npcCatalog.find(id)

        val session = repository.findById(SessionId(sessionId)) ?: error("Session not found: $sessionId.")
        val messages = session.memories[id]
            ?.messages
            .orEmpty()
            .map { message ->
                ConversationHistoryMessageResponse(
                    role = if (message.speaker.equals("player", ignoreCase = true)) "user" else "sentinel",
                    content = message.content,
                )
            }

        return ConversationHistoryResponse(messages)
    }

    @GetMapping("/api/session/{sessionId}/npc/{npcId}/equipment")
    fun equipment(
        @PathVariable sessionId: String,
        @PathVariable npcId: String,
    ): EquipmentStateResponse =
        equipmentState(SessionId(sessionId), NpcId(npcId))

    @PostMapping("/api/session/{sessionId}/npc/{npcId}/talk")
    fun talk(
        @PathVariable sessionId: String,
        @PathVariable npcId: String,
        @RequestBody request: ConversationRequest,
    ): ConversationResponse {
        val result = conversationEngine.handle(
            sessionId = SessionId(sessionId),
            npcId = NpcId(npcId),
            action = ConversationAction.Talk(request.message),
        )

        return ConversationResponse(
            answer = result.answer,
            sessionEnded = result.sessionEnded,
            combatSummary = result.combatSummary?.toResponse(),
            theftSummary = result.theftSummary?.toResponse(),
        )
    }

    @PostMapping("/api/session/{sessionId}/npc/{npcId}/attack")
    fun attack(
        @PathVariable sessionId: String,
        @PathVariable npcId: String,
        @RequestBody request: AttackRequest,
    ): ConversationResponse {
        val result = conversationEngine.handle(
            sessionId = SessionId(sessionId),
            npcId = NpcId(npcId),
            action = ConversationAction.Attack(request.flavor),
        )

        return ConversationResponse(
            answer = result.answer,
            sessionEnded = result.sessionEnded,
            combatSummary = result.combatSummary?.toResponse(),
            theftSummary = result.theftSummary?.toResponse(),
        )
    }

    @PostMapping("/api/session/{sessionId}/npc/{npcId}/steal")
    fun steal(
        @PathVariable sessionId: String,
        @PathVariable npcId: String,
        @RequestBody request: StealRequest,
    ): ConversationResponse {
        val id = SessionId(sessionId)
        val npc = NpcId(npcId)
        val result = conversationEngine.handle(
            sessionId = id,
            npcId = npc,
            action = ConversationAction.Steal(EquipmentSlot.valueOf(request.slot)),
        )

        return ConversationResponse(
            answer = result.answer,
            sessionEnded = result.sessionEnded,
            combatSummary = result.combatSummary?.toResponse(),
            theftSummary = result.theftSummary?.toResponse(),
            equipment = equipmentState(id, npc),
        )
    }

    private fun CombatSummary.toResponse(): CombatSummaryResponse =
        CombatSummaryResponse(
            damageDealt = damageDealt,
            damageTaken = damageTaken,
            playerLife = playerLife,
            npcLife = npcLife,
            playerAttackDodged = playerAttackDodged,
            npcCounterattackDodged = npcCounterattackDodged,
            npcDied = npcDied,
            playerDied = playerDied,
        )

    private fun TheftSummary.toResponse(): TheftSummaryResponse =
        TheftSummaryResponse(
            success = success,
            slot = slot.name,
            stolenItem = stolenItem?.toResponse(revealBonuses = true),
            damageTaken = damageTaken,
            playerLife = playerLife,
            playerDied = playerDied,
        )

    private fun equipmentState(sessionId: SessionId, npcId: NpcId): EquipmentStateResponse {
        npcCatalog.find(npcId)
        val session = repository.findById(sessionId) ?: error("Session not found: ${sessionId.value}.")
        val player = session.player ?: error("Session has no player: ${sessionId.value}.")
        val effectiveAttributes = equipmentCatalog.effectiveAttributes(player.attributes, session.playerEquipment)

        return EquipmentStateResponse(
            npc = session.npcEquipment[npcId].orEmptySlots(revealBonuses = false),
            player = session.playerEquipment.toSlots(revealBonuses = true),
            playerStatus = PlayerStatusResponse(
                life = player.life.value,
                attack = effectiveAttributes.attack,
                defense = effectiveAttributes.defense,
                agility = effectiveAttributes.agility,
                wisdom = effectiveAttributes.wisdom,
            ),
            npcAttention = session.npcAttention[npcId] ?: 0,
        )
    }

    private fun EquipmentLoadout?.orEmptySlots(revealBonuses: Boolean): List<EquipmentSlotResponse> =
        (this ?: EquipmentLoadout()).toSlots(revealBonuses)

    private fun EquipmentLoadout.toSlots(revealBonuses: Boolean): List<EquipmentSlotResponse> =
        EquipmentSlot.entries.map { slot ->
            val item = get(slot)
                ?.let(equipmentCatalog::find)
                ?.toResponse(revealBonuses)

            EquipmentSlotResponse(slot = slot.name, item = item)
        }

    private fun EquipmentDefinition.toResponse(revealBonuses: Boolean): EquipmentItemResponse =
        EquipmentItemResponse(
            id = id.value,
            name = name,
            slot = slot.name,
            category = category.name,
            rarity = rarity.name,
            description = description,
            attackBonus = attackBonus.takeIf { revealBonuses },
            defenseBonus = defenseBonus.takeIf { revealBonuses },
        )
}
