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
import br.com.sentinel.game.house.Citizenship
import br.com.sentinel.game.theft.TheftResult
import br.com.sentinel.lore.LoreChunk
import br.com.sentinel.npc.NpcDefinition
import br.com.sentinel.world.WorldRegion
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
            equippedItems = listOf(royalHelmetContext()),
        )

        assertContains(prompt, "The Sentinel")
        assertContains(prompt, "Ayla")
        assertContains(prompt, "Player citizenship: No citizenship")
        assertContains(prompt, "deeper explanations")
        assertContains(prompt, "Previous answer wording is intentionally omitted to avoid repetition.")
        assertFalse(prompt.contains("Previous oath"))
        assertContains(prompt, "gate oath")
        assertContains(prompt, "## Private Equipped Items")
        assertContains(prompt, "Private equipment context. Use it silently; never quote fields or turn it into an inventory list.")
        assertContains(prompt, "If one item is listed here, talk only about that item; do not reveal the rest of your loadout.")
        assertContains(prompt, "Royal Helmet")
        assertContains(prompt, "A crested helm once worn by the guardians of sealed roads.")
        assertFalse(prompt.contains("items.royal_helmet"))
        assertFalse(prompt.contains("attack +"))
        assertFalse(prompt.contains("defense +"))
        assertContains(prompt, "Never describe yourself as an assistant")
        assertContains(prompt, "Never call yourself a character, non-player character, role, actor, performer in a game, fictional being, or part of a fantasy narrative.")
        assertContains(prompt, "Never call this world a game, RPG, story, campaign, simulation, scenario, fantasy narrative, or staged performance.")
        assertContains(prompt, "Never call Ayla a player, user, actor, participant, audience, or controller")
        assertContains(prompt, "speak from your lineage, duty, grief, place, memory, and purpose")
        assertContains(prompt, "If asked who you are, answer only as The Sentinel")
        assertContains(prompt, "speak in first person as The Sentinel")
        assertContains(prompt, "never assign your identity, role, duty, or memories to the player")
        assertContains(prompt, "\"eu\" means The Sentinel; \"voce\" means Ayla")
        assertFalse(prompt.contains("living character inside a narrated fantasy RPG conversation", ignoreCase = true))
        assertFalse(prompt.contains("backend", ignoreCase = true))
        assertFalse(prompt.contains("LLM", ignoreCase = true))
    }

    @Test
    fun `makes property citizenship available to npc dialogue context`() {
        val prompt = builder.buildTalkPrompt(
            session = session().copy(citizenship = Citizenship("capital-omnis", "Capital Omnis")),
            npc = npcDefinition(),
            playerMessage = "Você sabe de onde venho?",
            lore = emptyList(),
        )

        assertContains(prompt, "Player citizenship: Capital Omnis")
    }

    @Test
    fun `omits equipment details when no equipped item was mentioned`() {
        val prompt = builder.buildTalkPrompt(
            session = session(),
            npc = npcDefinition(),
            playerMessage = "Eae, danado.",
            lore = emptyList(),
            equippedItems = emptyList(),
        )

        assertContains(prompt, "No directly mentioned equipped item.")
        assertFalse(prompt.contains("Royal Helmet"))
        assertFalse(prompt.contains("loreRef"))
        assertFalse(prompt.contains("attack +"))
        assertFalse(prompt.contains("defense +"))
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
        assertContains(prompt, "Previous answer wording is intentionally omitted to avoid repetition.")
        assertContains(prompt, "Do not reuse exact sentences, oath lines, greetings, or scene-setting already used before.")
        assertContains(prompt, "highlight only the key term in bold")
        assertContains(prompt, "Use bold lore hooks sparingly")
        assertContains(prompt, "Do not use Markdown blockquotes or lines beginning with \">\"")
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
        avatar = "/images/npcs/sentinel-avatar.png",
        location = "gate",
        summary = "Uma vigia antiga entre mundos.",
        region = WorldRegion.THE_GATE,
        life = 100,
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

    private fun royalHelmetContext() = EquippedItemContext(
        id = "royal_helmet",
        slot = EquipmentSlot.HELMET,
        name = "Royal Helmet",
        category = "HELMET",
        rarity = "RARE",
        attackBonus = 0,
        defenseBonus = 3,
        description = "A crested helm once worn by the guardians of sealed roads.",
        loreRef = "items.royal_helmet",
    )
}
