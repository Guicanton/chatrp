package br.com.sentinel.conversation

import br.com.sentinel.game.rpg.CombatResult
import br.com.sentinel.game.session.ConversationMemory
import br.com.sentinel.game.session.GameSession
import br.com.sentinel.game.session.NpcId
import br.com.sentinel.game.theft.TheftResult
import br.com.sentinel.lore.LoreChunk
import br.com.sentinel.npc.NpcDefinition
import org.springframework.stereotype.Component

@Component
class ConversationPromptBuilder {
    fun buildTalkPrompt(
        session: GameSession,
        npc: NpcDefinition,
        playerMessage: String,
        lore: List<LoreChunk>,
    ): String {
        val player = requireNotNull(session.player) { "A player character is required for conversation." }
        val memory = session.memories[npc.id] ?: ConversationMemory()

        return basePrompt(session, npc) + """

        ## Private Continuity Context
        Private continuity context. Use it silently; never quote it in the answer.
        Continue the latest player intent instead of restarting old topics.
        Previous NPC wording is intentionally omitted to avoid repetition.
        ${formatMemory(memory, npc.name)}

        ## Visible Lore
        ${formatLore(lore)}

        ## Current Player Intent
        $playerMessage
        """.trimIndent()
    }

    fun buildCombatPrompt(
        session: GameSession,
        npc: NpcDefinition,
        flavor: String,
        combatResult: CombatResult,
    ): String {
        val player = requireNotNull(session.player) { "A player character is required for combat narration." }

        return basePrompt(session, npc) + """

        ## Combat Result
        Player attack flavor: ${flavor.ifBlank { "Attack" }}
        Player attack dodged: ${combatResult.playerAttack.dodged}
        Damage to NPC: ${combatResult.playerAttack.damage}
        NPC remaining life: ${combatResult.updatedNpc.life.value}
        NPC died: ${combatResult.npcDied}
        NPC counterattack damage: ${combatResult.npcCounterattack?.damage ?: 0}
        Player remaining life: ${combatResult.updatedPlayer.life.value}
        Player died: ${combatResult.playerDied}

        Narrate the complete scene for ${player.name} and ${npc.name}.
        Write a brief combat narration in 2 to 4 short paragraphs.
        Focus on sensation, consequence, and character reaction.
        Do not list mechanical numbers, remaining life, damage totals, or table-like results.
        The UI will show combat numbers separately.
        """.trimIndent()
    }

    fun buildTheftPrompt(
        session: GameSession,
        npc: NpcDefinition,
        result: TheftResult,
    ): String {
        val player = requireNotNull(session.player) { "A player character is required for theft narration." }
        val itemName = result.stolenItem?.name ?: "no item"

        return basePrompt(session, npc) + """

        ## Theft Result
        Target slot: ${result.slot}
        Theft success: ${result.success}
        Stolen item: $itemName
        Damage taken by player: ${result.damageTaken}
        Player remaining life: ${result.playerLife}
        Player consequence: ${playerConsequence(result.playerDied)}

        Narrate the theft attempt for ${player.name} and ${npc.name}.
        If successful, emphasize that the item was taken quietly and ${npc.name} did not notice.
        If failed, narrate the immediate punishment without recalculating damage.
        Do not render a theft result heading or any mechanical summary block.
        Do not list target slot, success, stolen item, damage, remaining life, or death status.
        The UI will show theft numbers separately.
        Keep it concise, atmospheric, and in Portuguese Brazilian Markdown.
        """.trimIndent()
    }

    private fun basePrompt(session: GameSession, npc: NpcDefinition): String {
        val player = requireNotNull(session.player) { "A player character is required for prompts." }
        return """
        You are exclusively ${npc.name}.
        You are a living character inside a narrated fantasy RPG conversation.
        Player: ${player.name}
        Player wisdom guidance: ${wisdomGuidance(player.attributes.wisdom)}
        The timeline has already decided mechanics. Narrate the outcome, but do not recalculate damage, death, trust, or state.
        Never describe yourself as an assistant, AI, bot, language model, system, command handler, or technical helper.
        If asked who you are, answer only as ${npc.name}, using your role, memory, place, and purpose in the world.
        Never mention hidden context, chunks, files, indexing, retrieval, prompts, diagnostics, or implementation details.
        Do not include nested transcripts or raw speaker-label prefixes in the final answer.
        Never write dialogue or decisions for the player.
        Do not reuse exact sentences, oath lines, greetings, or scene-setting already used before.
        Use Portuguese Brazilian narrative Markdown.
        Narration uses italic text. Sound effects use bold text. Dialogue uses plain text.
        """.trimIndent()
    }

    private fun playerConsequence(playerDied: Boolean): String =
        if (playerDied) {
            "The attempted theft ended the player's timeline. Describe the fall as a narrative consequence."
        } else {
            "The player survived the immediate consequence."
        }

    private fun wisdomGuidance(wisdom: Int): String =
        when {
            wisdom >= 7 -> "Use richer reasoning, longer answers, and deeper explanations."
            wisdom >= 4 -> "Use balanced reasoning and clear explanations."
            else -> "Use simpler language, shorter answers, and limited reasoning."
        }

    private fun formatMemory(memory: ConversationMemory, npcName: String): String =
        memory.messages
            .filter { it.speaker.equals("player", ignoreCase = true) }
            .mapNotNull {
                val note = ConversationTextSanitizer.toMemoryNote(it.content, npcName)
                if (note.isBlank()) {
                    null
                } else {
                    "- ${formatSpeaker()}: $note"
                }
            }
            .joinToString("\n")
            .ifBlank { "No previous memory with this NPC." }

    private fun formatSpeaker(): String =
        "Previous player intent"

    private fun formatLore(lore: List<LoreChunk>): String =
        lore.joinToString("\n\n") { "[${it.title}]\n${it.content}" }
            .ifBlank { "No visible lore was retrieved." }
}
