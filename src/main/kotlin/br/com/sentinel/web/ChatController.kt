package br.com.sentinel.web

import br.com.sentinel.conversation.ConversationAction
import br.com.sentinel.conversation.ConversationEngine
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
    private val worldStateEngine: WorldStateEngine = WorldStateEngine(),
) {
    @GetMapping("/", produces = [MediaType.TEXT_HTML_VALUE])
    fun home(): String =
        """
        <!doctype html>
        <html lang="pt-BR">
        <head><meta charset="UTF-8"><title>The Sentry</title></head>
        <body><main id="character-creation"></main></body>
        </html>
        """.trimIndent()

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

    @GetMapping("/npcs")
    fun npcs() = npcCatalog.all()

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
        """
        <!doctype html>
        <html lang="pt-BR">
        <head><meta charset="UTF-8"><title>The Sentry</title></head>
        <body><main id="conversation" data-npc-id="$npcId"></main></body>
        </html>
        """.trimIndent()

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

        return ConversationResponse(result.answer, result.sessionEnded)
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

        return ConversationResponse(result.answer, result.sessionEnded)
    }
}
