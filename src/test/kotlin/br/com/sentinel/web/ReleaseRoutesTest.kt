package br.com.sentinel.web

import br.com.sentinel.ai.ChatGateway
import br.com.sentinel.conversation.ConversationEngine
import br.com.sentinel.conversation.ConversationPlanner
import br.com.sentinel.conversation.ConversationPromptBuilder
import br.com.sentinel.game.rpg.RpgEngine
import br.com.sentinel.game.session.CaffeineGameSessionRepository
import br.com.sentinel.game.session.CharacterCreationService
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

    private fun createSession(): String {
        val body = mockMvc.perform(
            post("/api/session")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"name":"Ayla","attack":3,"defense":2,"agility":1,"wisdom":4}"""),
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
            worldStateEngine = WorldStateEngine(),
            gateway = gateway,
        )

        return ChatController(
            characterCreationService = CharacterCreationService(npcCatalog),
            repository = repository,
            npcCatalog = npcCatalog,
            conversationEngine = conversationEngine,
        )
    }
}
