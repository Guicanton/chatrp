package br.com.sentinel.conversation

import br.com.sentinel.ai.ChatGateway
import br.com.sentinel.game.equipment.EquipmentCatalog
import br.com.sentinel.game.equipment.EquipmentLoadout
import br.com.sentinel.game.rpg.CombatResult
import br.com.sentinel.game.rpg.RpgEngine
import br.com.sentinel.game.session.GameSession
import br.com.sentinel.game.session.GameSessionRepository
import br.com.sentinel.game.session.MemoryMessage
import br.com.sentinel.game.session.NpcId
import br.com.sentinel.game.session.NpcStatus
import br.com.sentinel.game.session.SessionId
import br.com.sentinel.game.session.SessionLifecycle
import br.com.sentinel.game.theft.TheftEngine
import br.com.sentinel.game.theft.TheftResult
import br.com.sentinel.game.world.WorldStateEngine
import br.com.sentinel.lore.InMemoryLoreStore
import br.com.sentinel.lore.LoreVisibilityFilter
import br.com.sentinel.npc.NpcCatalog
import org.springframework.stereotype.Service

@Service
class ConversationEngine(
    private val repository: GameSessionRepository,
    private val npcCatalog: NpcCatalog,
    private val loreStore: InMemoryLoreStore,
    private val loreVisibilityFilter: LoreVisibilityFilter = LoreVisibilityFilter(),
    private val planner: ConversationPlanner,
    private val promptBuilder: ConversationPromptBuilder,
    private val rpgEngine: RpgEngine = RpgEngine(),
    private val theftEngine: TheftEngine = TheftEngine(),
    private val equipmentCatalog: EquipmentCatalog = EquipmentCatalog(),
    private val worldStateEngine: WorldStateEngine = WorldStateEngine(),
    private val gateway: ChatGateway,
) {
    fun handle(sessionId: SessionId, npcId: NpcId, action: ConversationAction): ConversationResult {
        val session = repository.findById(sessionId) ?: error("Session not found: ${sessionId.value}.")
        require(session.player != null) { "A player character is required before conversation." }
        val npcState = session.npcs[npcId] ?: error("Unknown NPC: ${npcId.value}.")
        check(npcState.status == NpcStatus.ALIVE) { "Dead NPCs cannot speak." }

        val npc = npcCatalog.find(npcId)
        val plan = planner.plan(action)

        return when (plan.intent) {
            PlayerIntent.TALK -> handleTalk(session, npcId, npc, plan.text)
            PlayerIntent.ATTACK -> handleAttack(session, npcId, npc, plan.text)
            PlayerIntent.STEAL -> handleSteal(session, npcId, npc, action as ConversationAction.Steal)
        }
    }

    private fun handleTalk(
        session: GameSession,
        npcId: NpcId,
        npc: br.com.sentinel.npc.NpcDefinition,
        message: String,
    ): ConversationResult {
        require(message.isNotBlank()) { "Conversation message cannot be blank." }

        val player = requireNotNull(session.player)
        val lore = loreStore.retrieve(message)
            .map { it.chunk }
            .filter { loreVisibilityFilter.isVisible(it, session, npcId) }

        val prompt = promptBuilder.buildTalkPrompt(session, npc, message, lore)
        val answer = generateAnswer(prompt, npc.name, player.name, session.previousNpcAnswers(npcId))
        val updated = session
            .append(npcId, "player", message)
            .append(npcId, npc.name, answer)
            .let { worldStateEngine.reduceNpcAttention(it, npcId) }

        repository.save(updated)
        return ConversationResult(answer = answer, sessionEnded = updated.lifecycle == SessionLifecycle.ENDED)
    }

    private fun handleAttack(
        session: GameSession,
        npcId: NpcId,
        npc: br.com.sentinel.npc.NpcDefinition,
        flavor: String,
    ): ConversationResult {
        require(flavor.isNotBlank()) { "Attack flavor cannot be blank." }

        val player = requireNotNull(session.player)
        val npcState = session.npcs.getValue(npcId)
        val combat = rpgEngine.playerAttacks(
            player = player,
            npc = npcState,
            flavor = flavor,
            playerAttributes = equipmentCatalog.effectiveAttributes(player.attributes, session.playerEquipment),
            npcAttributes = equipmentCatalog.effectiveAttributes(
                npcState.attributes,
                session.npcEquipment[npcId] ?: EquipmentLoadout(),
            ),
        )
        val sessionAfterCombat = session.copy(
            player = combat.updatedPlayer,
            npcs = session.npcs + (npcId to combat.updatedNpc),
        ).let {
            if (combat.playerDied) worldStateEngine.endTimeline(it) else it
        }

        val prompt = promptBuilder.buildCombatPrompt(sessionAfterCombat, npc, flavor, combat)
        val answer = generateAnswer(prompt, npc.name, player.name, session.previousNpcAnswers(npcId))
        val updated = sessionAfterCombat
            .append(npcId, "player", flavor)
            .append(npcId, npc.name, answer)

        repository.save(updated)
        return ConversationResult(
            answer = answer,
            sessionEnded = updated.lifecycle == SessionLifecycle.ENDED,
            combatSummary = combat.toSummary(),
        )
    }

    private fun handleSteal(
        session: GameSession,
        npcId: NpcId,
        npc: br.com.sentinel.npc.NpcDefinition,
        action: ConversationAction.Steal,
    ): ConversationResult {
        val theft = theftEngine.attemptSteal(session, npcId, action.slot)
        val sessionAfterTheft = theft.updatedSession.let {
            if (theft.playerDied) worldStateEngine.endTimeline(it) else it
        }

        val prompt = promptBuilder.buildTheftPrompt(sessionAfterTheft, npc, theft)
        val player = requireNotNull(session.player)
        val answer = generateAnswer(prompt, npc.name, player.name, session.previousNpcAnswers(npcId))
        val updated = sessionAfterTheft
            .append(npcId, "player", "Saque: ${action.slot}")
            .append(npcId, npc.name, answer)

        repository.save(updated)
        return ConversationResult(
            answer = answer,
            sessionEnded = updated.lifecycle == SessionLifecycle.ENDED,
            theftSummary = theft.toSummary(),
        )
    }

    private fun GameSession.append(npcId: NpcId, speaker: String, content: String): GameSession =
        worldStateEngine.appendMemory(this, npcId, MemoryMessage(speaker, content))

    private fun generateAnswer(
        prompt: String,
        npcName: String,
        playerName: String,
        previousNpcAnswers: List<String>,
    ): String =
        ConversationTextSanitizer.cleanNpcAnswer(gateway.generate(prompt), npcName, playerName, previousNpcAnswers)
            .ifBlank { "$npcName remains silent." }

    private fun GameSession.previousNpcAnswers(npcId: NpcId): List<String> =
        memories[npcId]
            ?.messages
            .orEmpty()
            .filterNot { it.speaker.equals("player", ignoreCase = true) }
            .map { it.content }

    private fun CombatResult.toSummary(): CombatSummary =
        CombatSummary(
            damageDealt = playerAttack.damage,
            damageTaken = npcCounterattack?.damage ?: 0,
            playerLife = updatedPlayer.life.value,
            npcLife = updatedNpc.life.value,
            playerAttackDodged = playerAttack.dodged,
            npcCounterattackDodged = npcCounterattack?.dodged ?: false,
            npcDied = npcDied,
            playerDied = playerDied,
        )

    private fun TheftResult.toSummary(): TheftSummary =
        TheftSummary(
            success = success,
            slot = slot,
            stolenItem = stolenItem,
            damageTaken = damageTaken,
            playerLife = playerLife,
            playerDied = playerDied,
        )
}
