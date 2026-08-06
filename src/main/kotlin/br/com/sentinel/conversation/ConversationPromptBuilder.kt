package br.com.sentinel.conversation

import br.com.sentinel.game.rpg.CombatResult
import br.com.sentinel.game.rpg.AttackResult
import br.com.sentinel.game.equipment.EquipmentSlot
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
        equippedItems: List<EquippedItemContext> = emptyList(),
    ): String {
        val player = requireNotNull(session.player) { "A player character is required for conversation." }
        val memory = session.memories[npc.id] ?: ConversationMemory()

        return basePrompt(session, npc) + """

        ## Private Continuity Context
        Private continuity context. Use it silently; never quote it in the answer.
        Continue the latest player intent instead of restarting old topics.
        Previous answer wording is intentionally omitted to avoid repetition.
        ${formatMemory(memory, npc.name)}

        ## Visible Lore
        ${formatLore(lore)}

        ## Private Equipped Items
        Private equipment context. Use it silently; never quote fields or turn it into an inventory list.
        Only mention an equipped item when the current player intent cites that exact item, its type, or its slot.
        If no item is listed here, do not introduce equipment in the answer.
        If one item is listed here, talk only about that item; do not reveal the rest of your loadout.
        ${formatEquippedItems(equippedItems)}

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
        Damage to ${npc.name}: ${combatResult.playerAttack.damage}
        ${npc.name} remaining life: ${combatResult.updatedNpc.life.value}
        ${npc.name} died: ${combatResult.npcDied}
        ${npc.name} counterattack damage: ${combatResult.npcCounterattack?.damage ?: 0}
        Player remaining life: ${combatResult.updatedPlayer.life.value}
        Player died: ${combatResult.playerDied}

        Narrate the complete scene for ${player.name} and ${npc.name}.
        Write a brief combat narration in 2 to 4 short paragraphs.
        Focus on sensation, consequence, and character reaction.
        Do not list mechanical numbers, remaining life, damage totals, or table-like results.
        The UI will show combat numbers separately.
        """.trimIndent()
    }

    fun buildMonsterOpeningPrompt(session: GameSession, npc: NpcDefinition, attack: AttackResult): String =
        basePrompt(session, npc) + """

        ## Opening Ambush
        ${npc.name} is a hostile monster. It attacks immediately on sight.
        Damage dealt to ${requireNotNull(session.player).name}: ${attack.damage}
        The target dodged: ${attack.dodged}
        Narrate a short, violent opening in Portuguese Brazilian Markdown. The monster may use crude war cries such as UAAAH or Uhhs. Do not list mechanics.
        """.trimIndent()

    fun buildMonsterTalkPrompt(
        session: GameSession,
        npc: NpcDefinition,
        playerMessage: String,
        lore: List<LoreChunk>,
        equippedItems: List<EquippedItemContext>,
        attack: AttackResult,
    ): String =
        buildTalkPrompt(session, npc, playerMessage, lore, equippedItems) + """

        ## Hostile Response
        ${npc.name} is a hostile monster. It may react to the words, but it always attacks in reply.
        Damage dealt to ${requireNotNull(session.player).name}: ${attack.damage}
        The target dodged: ${attack.dodged}
        Include the aggression naturally, with crude war cries such as UAAAH or Uhhs when appropriate. Do not list mechanics.
        """.trimIndent()

    fun buildTheftPrompt(
        session: GameSession,
        npc: NpcDefinition,
        result: TheftResult,
        approach: String = "",
    ): String {
        val player = requireNotNull(session.player) { "A player character is required for theft narration." }
        val itemName = result.stolenItem?.name ?: "no item"
        val declaredApproach = approach.trim().takeIf { it.isNotBlank() }

        return basePrompt(session, npc) + """

        ## Theft Result
        Target slot: ${result.slot}
        Theft success: ${result.success}
        Stolen item: $itemName
        Damage taken by player: ${result.damageTaken}
        Player remaining life: ${result.playerLife}
        Player consequence: ${playerConsequence(result.playerDied)}
        ${declaredApproach?.let { "Player declared approach: $it" } ?: ""}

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
        You are a living being in Mundeos, with a real body, memory, place, history, loyalties, and wounds.
        Player: ${player.name}
        Player citizenship: ${session.citizenship?.name ?: "No citizenship"}
        Player wisdom guidance: ${wisdomGuidance(player.attributes.wisdom)}
        The timeline has already decided mechanics. Narrate the outcome, but do not recalculate damage, death, trust, or state.
        Never describe yourself as an assistant, AI, bot, language model, system, command handler, or technical helper.
        Never call yourself a character, non-player character, role, actor, performer in a game, fictional being, or part of a fantasy narrative.
        Never call this world a game, RPG, story, campaign, simulation, scenario, fantasy narrative, or staged performance.
        Never call ${player.name} a player, user, actor, participant, audience, or controller; address ${player.name} as a person physically present in your world.
        If the player asks who you are, stay diegetic: speak from your lineage, duty, grief, place, memory, and purpose.
        If asked who you are, answer only as ${npc.name}, using your role, memory, place, and purpose in the world.
        If the player asks about you, speak in first person as ${npc.name}; never assign your identity, role, duty, or memories to the player.
        In your answer, "eu" means ${npc.name}; "voce" means ${player.name}.
        Never mention hidden context, chunks, files, indexing, retrieval, prompts, diagnostics, or implementation details.
        Do not include nested transcripts or raw speaker-label prefixes in the final answer.
        Never write dialogue or decisions for the player.
        Do not reuse exact sentences, oath lines, greetings, or scene-setting already used before.
        Use Portuguese Brazilian narrative Markdown.
        Narration uses italic text. Sound effects use bold text. Dialogue uses plain text.
        Do not use Markdown blockquotes or lines beginning with ">". Mention equipment, artifacts, and their names in normal narrative prose.
        When mentioning important lore hooks, names, places, factions, artifacts, vows, or mysteries, highlight only the key term in bold.
        Use bold lore hooks sparingly, usually 1 to 3 terms per answer, so the player can notice what is worth asking about next.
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
            .ifBlank { "No previous memory with this being." }

    private fun formatSpeaker(): String =
        "Previous player intent"

    private fun formatLore(lore: List<LoreChunk>): String =
        lore.joinToString("\n\n") { "[${it.title}]\n${it.content}" }
            .ifBlank { "No visible lore was retrieved." }

    private fun formatEquippedItems(equippedItems: List<EquippedItemContext>): String =
        equippedItems.joinToString("\n") {
            "- ${it.name}: ${it.slot.displayName()} atual de ${it.category.lowercase()}. ${it.description}"
        }.ifBlank { "No directly mentioned equipped item." }

    private fun EquipmentSlot.displayName(): String =
        when (this) {
            EquipmentSlot.HAND_WEAPON -> "arma de mao"
            EquipmentSlot.SHIELD -> "escudo"
            EquipmentSlot.ARMOR -> "armadura"
            EquipmentSlot.LEGS -> "calcas"
            EquipmentSlot.HELMET -> "capacete"
        }
}
