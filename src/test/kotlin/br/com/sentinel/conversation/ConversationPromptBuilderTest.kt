package br.com.sentinel.conversation

import br.com.sentinel.game.session.CharacterAttributes
import br.com.sentinel.game.session.ConversationMemory
import br.com.sentinel.game.session.GameSession
import br.com.sentinel.game.session.Life
import br.com.sentinel.game.session.MemoryMessage
import br.com.sentinel.game.session.NpcId
import br.com.sentinel.game.session.NpcState
import br.com.sentinel.game.session.NpcStatus
import br.com.sentinel.game.session.PlayerCharacter
import br.com.sentinel.game.session.SessionId
import br.com.sentinel.game.session.SessionLifecycle
import br.com.sentinel.game.session.TrustLevel
import br.com.sentinel.game.rpg.AttackResult
import br.com.sentinel.game.rpg.CombatResult
import br.com.sentinel.game.equipment.EquipmentSlot
import br.com.sentinel.game.theft.TheftResult
import br.com.sentinel.lore.LoreChunk
import br.com.sentinel.npc.NpcDefinition
import kotlin.io.path.Path
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertFalse

class ConversationPromptBuilderTest {
    private val npcId = NpcId("sentinel")
    private val builder = ConversationPromptBuilder()

    @Test
    fun `builds talk prompt with npc player wisdom memory and lore`() {
        val prompt = builder.buildTalkPrompt(
            session = session(),
            npc = npcDefinition(),
            playerMessage = "What is behind the gate?",
            lore = listOf(loreChunk()),
        )

        assertContains(prompt, "The Sentinel")
        assertContains(prompt, "Ayla")
        assertContains(prompt, "deeper explanations")
        assertContains(prompt, "Previous NPC wording is intentionally omitted to avoid repetition.")
        assertFalse(prompt.contains("Previous oath"))
        assertContains(prompt, "gate oath")
        assertContains(prompt, "Never describe yourself as an assistant")
        assertContains(prompt, "If asked who you are, answer only as The Sentinel")
        assertFalse(prompt.contains("backend", ignoreCase = true))
        assertFalse(prompt.contains("LLM", ignoreCase = true))
    }

    @Test
    fun `formats memory as continuity notes instead of raw transcript`() {
        val repeatedNpcPhrase = "O Sentinela do Portao observa com calma. Que meu vigilamento seja longo."
        val session = session().copy(
            memories = mapOf(
                npcId to ConversationMemory(
                    listOf(
                        MemoryMessage("player", "quero passar"),
                        MemoryMessage("The Sentinel", repeatedNpcPhrase),
                        MemoryMessage("player", "Entao diga onde estou."),
                    ),
                ),
            ),
        )

        val prompt = builder.buildTalkPrompt(
            session = session,
            npc = npcDefinition(),
            playerMessage = "Eu preciso saber onde estou.",
            lore = emptyList(),
        )

        assertContains(prompt, "Private continuity context. Use it silently; never quote it in the answer.")
        assertContains(prompt, "- Previous player intent: quero passar")
        assertContains(prompt, "- Previous player intent: Entao diga onde estou.")
        assertContains(prompt, "Previous NPC wording is intentionally omitted to avoid repetition.")
        assertContains(prompt, "Do not reuse exact sentences, oath lines, greetings, or scene-setting already used before.")
        assertFalse(prompt.contains(repeatedNpcPhrase))
        assertFalse(prompt.contains("lembrou"))
        assertFalse(prompt.contains("player:"))
        assertFalse(prompt.contains("The Sentinel:"))
    }

    @Test
    fun `builds combat prompt for short narration without mechanical number listing`() {
        val npcState = NpcState(npcId, Life(96), CharacterAttributes(5, 1, 0, 4), NpcStatus.ALIVE)
        val prompt = builder.buildCombatPrompt(
            session = session().copy(
                player = PlayerCharacter("Ayla", Life(17), CharacterAttributes(1, 1, 0, 8)),
                npcs = mapOf(npcId to npcState),
            ),
            npc = npcDefinition(),
            flavor = "Sword slash",
            combatResult = CombatResult(
                playerAttack = AttackResult("Sword slash", dodged = false, damage = 4, remainingLife = Life(96)),
                npcCounterattack = AttackResult(null, dodged = false, damage = 3, remainingLife = Life(17)),
                updatedPlayer = PlayerCharacter("Ayla", Life(17), CharacterAttributes(1, 1, 0, 8)),
                updatedNpc = npcState,
                npcDied = false,
                playerDied = false,
            ),
        )

        assertContains(prompt, "Write a brief combat narration in 2 to 4 short paragraphs.")
        assertContains(prompt, "Do not list mechanical numbers, remaining life, damage totals, or table-like results.")
        assertContains(prompt, "The UI will show combat numbers separately.")
    }

    @Test
    fun `builds theft prompt for narration without mechanical field listing`() {
        val prompt = builder.buildTheftPrompt(
            session = session(),
            npc = npcDefinition(),
            result = TheftResult(
                success = false,
                updatedSession = session(),
                slot = EquipmentSlot.HELMET,
                stolenItem = null,
                damageTaken = 3,
                playerLife = 17,
                playerDied = false,
            ),
        )

        assertContains(prompt, "Do not render a theft result heading")
        assertContains(prompt, "Do not list target slot, success, stolen item, damage, remaining life, or death status.")
        assertContains(prompt, "The UI will show theft numbers separately.")
        assertFalse(prompt.contains("Player died:", ignoreCase = true))
    }

    private fun session() = GameSession(
        id = SessionId("s1"),
        player = PlayerCharacter("Ayla", Life(20), CharacterAttributes(1, 1, 0, 8)),
        npcs = mapOf(npcId to NpcState(npcId, Life(100), CharacterAttributes(5, 1, 0, 4), NpcStatus.ALIVE)),
        memories = mapOf(npcId to ConversationMemory(listOf(MemoryMessage("sentinel", "Previous oath")))),
        trust = mapOf(npcId to TrustLevel(30)),
        worldFlags = emptySet(),
        lifecycle = SessionLifecycle.CONVERSATION,
    )

    private fun npcDefinition() = NpcDefinition(
        id = npcId,
        name = "The Sentinel",
        portrait = "/images/npcs/sentinel.png",
        location = "gate",
        initialTrust = 30,
        attributes = CharacterAttributes(5, 1, 0, 4),
    )

    private fun loreChunk() = LoreChunk(
        id = "sentinel.md#1",
        title = "Gate",
        sourcePath = Path("sentinel.md"),
        content = "gate oath",
        ordinal = 1,
    )
}
