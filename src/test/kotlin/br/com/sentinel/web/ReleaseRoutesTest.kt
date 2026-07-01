package br.com.sentinel.web

import br.com.sentinel.ai.ChatGateway
import br.com.sentinel.conversation.ConversationEngine
import br.com.sentinel.conversation.ConversationPlanner
import br.com.sentinel.conversation.ConversationPromptBuilder
import br.com.sentinel.game.equipment.EquipmentCatalog
import br.com.sentinel.game.rpg.DiceRoller
import br.com.sentinel.game.rpg.RpgEngine
import br.com.sentinel.game.session.CaffeineGameSessionRepository
import br.com.sentinel.game.session.CharacterCreationService
import br.com.sentinel.game.theft.TheftEngine
import br.com.sentinel.game.world.WorldStateEngine
import br.com.sentinel.lore.InMemoryLoreStore
import br.com.sentinel.lore.LoreVisibilityFilter
import br.com.sentinel.npc.NpcCatalog
import org.junit.jupiter.api.Test
import org.springframework.http.MediaType
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.content
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status
import org.springframework.test.web.servlet.setup.MockMvcBuilders
import kotlin.io.path.Path
import kotlin.io.path.readText
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse

class ReleaseRoutesTest {
    private val mockMvc: MockMvc = MockMvcBuilders.standaloneSetup(controller()).build()

    @Test
    fun `creates session through release api`() {
        mockMvc.perform(
            post("/api/session")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"name":"Ayla","attack":3,"defense":2,"agility":1,"wisdom":4}"""),
        )
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.sessionId").exists())
    }

    @Test
    fun `runtime lore reindex endpoint is removed`() {
        mockMvc.perform(post("/api/lore/reindex"))
            .andExpect(status().isNotFound)
    }

    @Test
    fun `release screens share the same journal visual shell`() {
        mockMvc.perform(get("/"))
            .andExpect(status().isOk)
            .andExpect(content().string(org.hamcrest.Matchers.containsString("app-shell")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("journal-panel")))

        mockMvc.perform(get("/npcs"))
            .andExpect(status().isOk)
            .andExpect(content().string(org.hamcrest.Matchers.containsString("app-shell")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("journal-panel")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("npc-card-copy")))
    }

    @Test
    fun `conversation page uses attack mode selector instead of separate attack form`() {
        val page = mockMvc.perform(get("/conversation/sentinel"))
            .andExpect(status().isOk)
            .andExpect(content().string(org.hamcrest.Matchers.containsString("floating-nav")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("death-panel")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("You are dead!")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("""id="chat-form"""")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("""id="attack-mode"""")))
            .andExpect(content().string(org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("""id="attack-form""""))))
            .andExpect(content().string(org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("""aria-modal="true""""))))
            .andReturn()
            .response
            .contentAsString

        assertEquals(1, Regex("""href="/npcs"""").findAll(page).count())
        assert(page.indexOf("""id="messages"""") < page.indexOf("""id="death-panel""""))
        assert(page.indexOf("""id="death-panel"""") < page.indexOf("""id="chat-form""""))
    }

    @Test
    fun `character creation script never renders negative remaining points`() {
        val script = Path("src/main/resources/static/scripts/chat.js").readText()

        assertContains(script, "Math.max(10 - total, 0)")
    }

    @Test
    fun `conversation script renders combat summary and death panel`() {
        val script = Path("src/main/resources/static/scripts/chat.js").readText()

        assertContains(script, "appendCombatSummary")
        assertContains(script, "showDeathPanel")
        assertContains(script, "scrollIntoView")
        assertContains(script, "combatSummary")
    }

    @Test
    fun `conversation history returns npc memory for current session`() {
        val sessionId = createSession()

        mockMvc.perform(post("/api/session/$sessionId/npc/sentinel/select"))
            .andExpect(status().isOk)

        mockMvc.perform(
            post("/api/session/$sessionId/npc/sentinel/talk")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"message":"Onde estou?"}"""),
        )
            .andExpect(status().isOk)

        mockMvc.perform(get("/api/session/$sessionId/npc/sentinel/history"))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.messages[0].role").value("user"))
            .andExpect(jsonPath("$.messages[0].content").value("Onde estou?"))
            .andExpect(jsonPath("$.messages[1].role").value("sentinel"))
            .andExpect(jsonPath("$.messages[1].content").value("narrative answer"))
    }

    @Test
    fun `conversation script loads npc history when opening chat`() {
        val script = Path("src/main/resources/static/scripts/chat.js").readText()

        assertContains(script, "loadConversationHistory")
        assertContains(script, "/history")
    }

    @Test
    fun `equipment endpoint hides npc bonuses and exposes player bonuses after theft`() {
        val sessionId = createSession("""{"name":"Ayla","attack":0,"defense":0,"agility":10,"wisdom":0}""")

        mockMvc.perform(post("/api/session/$sessionId/npc/sentinel/select"))
            .andExpect(status().isOk)

        mockMvc.perform(get("/api/session/$sessionId/npc/sentinel/equipment"))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.playerStatus.life").value(20))
            .andExpect(jsonPath("$.playerStatus.attack").value(0))
            .andExpect(jsonPath("$.playerStatus.defense").value(0))
            .andExpect(jsonPath("$.playerStatus.agility").value(10))
            .andExpect(jsonPath("$.playerStatus.wisdom").value(0))
            .andExpect(jsonPath("$.npc[0].slot").value("HAND_WEAPON"))
            .andExpect(jsonPath("$.npc[0].item.name").value("Giant Sword"))
            .andExpect(jsonPath("$.npc[0].item.attackBonus").doesNotExist())
            .andExpect(jsonPath("$.player[0].slot").value("HAND_WEAPON"))
            .andExpect(jsonPath("$.player[0].item").doesNotExist())

        repeat(10) {
            mockMvc.perform(
                post("/api/session/$sessionId/npc/sentinel/talk")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("""{"message":"Conte mais sobre o portao."}"""),
            )
                .andExpect(status().isOk)
        }

        mockMvc.perform(
            post("/api/session/$sessionId/npc/sentinel/steal")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"slot":"HAND_WEAPON"}"""),
        )
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.theftSummary.success").value(true))
            .andExpect(jsonPath("$.theftSummary.stolenItem.name").value("Giant Sword"))
            .andExpect(jsonPath("$.equipment.playerStatus.attack").value(7))
            .andExpect(jsonPath("$.equipment.playerStatus.defense").value(0))
            .andExpect(jsonPath("$.equipment.player[0].item.attackBonus").value(7))
            .andExpect(jsonPath("$.equipment.player[0].item.defenseBonus").value(0))
    }

    @Test
    fun `conversation script renders equipment panels and theft success card`() {
        val script = Path("src/main/resources/static/scripts/chat.js").readText()

        assertContains(script, "loadEquipmentPanel")
        assertContains(script, "renderPlayerStatus")
        assertContains(script, "life-bar-fill")
        assertContains(script, "status-list")
        assertContains(script, "/ 20")
        assertContains(script, "appendTheftSuccessCard")
        assertContains(script, "rarity")
        assertContains(script, "/steal")
    }

    @Test
    fun `conversation script avoids duplicated equipment slot and category labels`() {
        val script = Path("src/main/resources/static/scripts/chat.js").readText()

        assertContains(script, "equipmentLabel")
        assertContains(script, "slot === category")
    }

    @Test
    fun `conversation script renders theft failure damage summary`() {
        val script = Path("src/main/resources/static/scripts/chat.js").readText()

        assertContains(script, "appendTheftSummary")
        assertContains(script, "Resultado do furto")
        assertContains(script, "Saque frustrado")
        assertContains(script, "Item saqueado")
        assertContains(script, "summary.slot")
        assertContains(script, "summary.damageTaken")
        assertContains(script, "summary.playerLife")
        assertContains(script, "Slot")
        assertFalse(script.contains("<span>Item</span>"))
    }

    private fun createSession(
        payload: String = """{"name":"Ayla","attack":3,"defense":2,"agility":1,"wisdom":4}""",
    ): String {
        val body = mockMvc.perform(
            post("/api/session")
                .contentType(MediaType.APPLICATION_JSON)
                .content(payload),
        )
            .andExpect(status().isOk)
            .andReturn()
            .response
            .contentAsString

        return Regex(""""sessionId":"([^"]+)"""").find(body)?.groupValues?.get(1)
            ?: error("Session id not found in response: $body")
    }

    private fun controller(): ChatController {
        val repository = CaffeineGameSessionRepository()
        val npcCatalog = NpcCatalog()
        val equipmentCatalog = EquipmentCatalog()
        val diceRoller = FixedDiceRoller(20)
        val gateway = object : ChatGateway {
            override fun generate(prompt: String): String = "narrative answer"
        }
        val conversationEngine = ConversationEngine(
            repository = repository,
            npcCatalog = npcCatalog,
            loreStore = InMemoryLoreStore(maxChunks = 5),
            loreVisibilityFilter = LoreVisibilityFilter(),
            planner = ConversationPlanner(),
            promptBuilder = ConversationPromptBuilder(),
            rpgEngine = RpgEngine(),
            theftEngine = TheftEngine(diceRoller, RpgEngine(diceRoller), equipmentCatalog),
            equipmentCatalog = equipmentCatalog,
            worldStateEngine = WorldStateEngine(),
            gateway = gateway,
        )

        return ChatController(
            characterCreationService = CharacterCreationService(npcCatalog),
            repository = repository,
            npcCatalog = npcCatalog,
            conversationEngine = conversationEngine,
            equipmentCatalog = equipmentCatalog,
        )
    }

    private class FixedDiceRoller(private vararg val rolls: Int) : DiceRoller {
        private var index = 0

        override fun rollD20(): Int {
            val roll = rolls.getOrElse(index) { rolls.last() }
            index += 1
            return roll
        }
    }
}
