package br.com.sentinel.web

import br.com.sentinel.ai.ChatGateway
import br.com.sentinel.conversation.ConversationEngine
import br.com.sentinel.conversation.ConversationPlanner
import br.com.sentinel.conversation.ConversationPromptBuilder
import br.com.sentinel.game.equipment.EquipmentCatalog
import br.com.sentinel.game.encounter.EncounterRandom
import br.com.sentinel.game.encounter.RandomEncounterService
import br.com.sentinel.game.journey.JourneyCompletionService
import br.com.sentinel.game.ranking.AdventurerRankingService
import br.com.sentinel.game.ranking.JsonAdventurerRankingRepository
import br.com.sentinel.game.rpg.DiceRoller
import br.com.sentinel.game.rpg.RpgEngine
import br.com.sentinel.game.session.CaffeineGameSessionRepository
import br.com.sentinel.game.session.CharacterCreationService
import br.com.sentinel.game.session.Experience
import br.com.sentinel.game.session.GoldCoins
import br.com.sentinel.game.session.Life
import br.com.sentinel.game.session.PlayerProgression
import br.com.sentinel.game.session.SessionId
import br.com.sentinel.game.item.ItemId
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
import java.nio.file.Files
import kotlin.io.path.Path
import kotlin.io.path.readText
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ReleaseRoutesTest {
    private val repository = CaffeineGameSessionRepository()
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
    fun `profile attribute endpoint spends points without npc context`() {
        val sessionId = createSession()
        val id = SessionId(sessionId)
        val session = repository.findById(id) ?: error("Session not found: $sessionId")
        repository.save(
            session.copy(
                progression = PlayerProgression(
                    experience = Experience(100),
                    level = 2,
                    unspentAttributePoints = 2,
                ),
            ),
        )

        mockMvc.perform(
            post("/api/session/$sessionId/player/attribute")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"attribute":"ATTACK"}"""),
        )
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.status.attack").value(4))
            .andExpect(jsonPath("$.status.life").value(65))
            .andExpect(jsonPath("$.status.maxLife").value(65))
            .andExpect(jsonPath("$.progression.unspentAttributePoints").value(1))
    }

    @Test
    fun `ham food consumption restores life and decrements its stack`() {
        val sessionId = createSession()
        val id = SessionId(sessionId)
        val session = repository.findById(id) ?: error("Session not found: $sessionId")
        repository.save(
            session.copy(
                player = session.player?.copy(life = Life(50)),
                playerItems = mapOf(ItemId("ham_food") to 2),
            ),
        )

        mockMvc.perform(post("/api/session/$sessionId/inventory/items/ham_food/consume"))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.success").value(true))
            .andExpect(
                jsonPath(
                    "$.healedHitPoints",
                    org.hamcrest.Matchers.allOf(
                        org.hamcrest.Matchers.greaterThanOrEqualTo(1),
                        org.hamcrest.Matchers.lessThanOrEqualTo(4),
                    ),
                ),
            )
            .andExpect(jsonPath("$.remainingQuantity").value(1))
            .andExpect(jsonPath("$.profile.itemInventory[0].id").value("ham_food"))
            .andExpect(jsonPath("$.profile.itemInventory[0].quantity").value(1))
            .andExpect(jsonPath("$.profile.itemInventory[0].consumable").value(true))
            .andExpect(jsonPath("$.profile.itemInventory[0].minHealing").value(1))
            .andExpect(jsonPath("$.profile.itemInventory[0].maxHealing").value(4))
    }

    @Test
    fun `ham food is preserved when player life is full`() {
        val sessionId = createSession()
        val id = SessionId(sessionId)
        val session = repository.findById(id) ?: error("Session not found: $sessionId")
        repository.save(session.copy(playerItems = mapOf(ItemId("ham_food") to 1)))

        mockMvc.perform(post("/api/session/$sessionId/inventory/items/ham_food/consume"))
            .andExpect(status().isConflict)
            .andExpect(jsonPath("$.success").value(false))
            .andExpect(jsonPath("$.message").value("Sua vida já está completa."))

        assertEquals(1, repository.findById(id)?.playerItems?.get(ItemId("ham_food")))
    }

    @Test
    fun `Triplex Pharum exposes and resolves the wild wolf encounter flow`() {
        val sessionId = createSession()

        mockMvc.perform(get("/regions/triple-lighthouse"))
            .andExpect(status().isOk)
            .andExpect(content().string(org.hamcrest.Matchers.containsString("data-region-slug=\"triple-lighthouse\"")))

        mockMvc.perform(
            post("/api/session/$sessionId/regions/triple-lighthouse/encounters/attempt")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"source":"MOVEMENT"}"""),
        )
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.triggered").value(true))
            .andExpect(jsonPath("$.encounter.monsterId").value("wild-wolf"))
            .andExpect(jsonPath("$.encounter.monsterName").value("Lobo Selvagem"))
            .andExpect(jsonPath("$.encounter.combatImage").value("/images/monsters/wild-wolf-combat.webp"))
            .andExpect(jsonPath("$.encounter.outcome").value("ACTIVE"))
            .andExpect(jsonPath("$.encounter.playerLife").value(org.hamcrest.Matchers.lessThan(60)))

        mockMvc.perform(
            post("/api/session/$sessionId/encounters/action")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"action":"ATTACK"}"""),
        )
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.encounter.outcome").value("VICTORY"))
            .andExpect(jsonPath("$.encounter.experienceGained").value(10))
            .andExpect(jsonPath("$.playerProgression.experience").value(10))
            .andExpect(jsonPath("$.playerProgression.progressPercent").value(10))
            .andExpect(jsonPath("$.encounter.loot[0].id").value("ham_food"))
            .andExpect(jsonPath("$.encounter.loot[0].name").value("Ham Food"))
            .andExpect(jsonPath("$.encounter.loot[0].equippable").value(false))
            .andExpect(jsonPath("$.itemInventory").isEmpty)

        mockMvc.perform(
            post("/api/session/$sessionId/encounters/loot")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"choice":"COLLECT"}"""),
        )
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.success").value(true))
            .andExpect(jsonPath("$.choice").value("COLLECT"))
            .andExpect(jsonPath("$.itemInventory[0].quantity").value(1))
    }

    @Test
    fun `Triplex Pharum can expose the rare bear encounter`() {
        val values = listOf(0.0, 1.0, 1.0, 1.0).iterator()
        val bearMockMvc = MockMvcBuilders.standaloneSetup(
            controller(
                encounterRandom = object : EncounterRandom {
                    override fun nextDouble(): Double = if (values.hasNext()) values.next() else 1.0

                    override fun nextInt(from: Int, until: Int): Int = from
                },
            ),
        ).build()
        val sessionId = createSession(target = bearMockMvc)

        bearMockMvc.perform(
            post("/api/session/$sessionId/regions/triple-lighthouse/encounters/attempt")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"source":"MOVEMENT"}"""),
        )
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.triggered").value(true))
            .andExpect(jsonPath("$.encounter.monsterId").value("bear"))
            .andExpect(jsonPath("$.encounter.monsterName").value("Bear"))
            .andExpect(jsonPath("$.encounter.combatImage").value("/images/monsters/bear-combat.webp"))
    }

    @Test
    fun `defeat by wild monster completes journey and records adventurer rankings`() {
        val sessionId = createSession(
            """{"name":"Mira","attack":3,"defense":2,"agility":1,"wisdom":4}""",
        )
        val id = SessionId(sessionId)
        val session = repository.findById(id) ?: error("Session not found: $sessionId")
        repository.save(
            session.copy(
                player = requireNotNull(session.player).copy(life = Life(1)),
            ),
        )

        mockMvc.perform(
            post("/api/session/$sessionId/regions/triple-lighthouse/encounters/attempt")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"source":"MOVEMENT"}"""),
        )
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.encounter.outcome").value("DEFEAT"))
            .andExpect(jsonPath("$.journeySummary.name").value("Mira"))
            .andExpect(jsonPath("$.journeySummary.status.life").value(0))

        mockMvc.perform(get("/api/adventurers/recent"))
            .andExpect(status().isOk)
            .andExpect(content().string(org.hamcrest.Matchers.containsString("\"name\":\"Mira\"")))

        mockMvc.perform(get("/api/adventurers/best"))
            .andExpect(status().isOk)
            .andExpect(content().string(org.hamcrest.Matchers.containsString("\"name\":\"Mira\"")))

        mockMvc.perform(get("/api/session/$sessionId/encounters/active"))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.triggered").value(false))
            .andExpect(jsonPath("$.journeySummary.name").value("Mira"))
    }

    @Test
    fun `The Gate exposes the spined rat random encounter`() {
        val sessionId = createSession()

        mockMvc.perform(get("/regions/the-gate"))
            .andExpect(status().isOk)
            .andExpect(content().string(org.hamcrest.Matchers.containsString("data-region-slug=\"the-gate\"")))

        mockMvc.perform(
            post("/api/session/$sessionId/regions/the-gate/encounters/attempt")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"source":"MOVEMENT"}"""),
        )
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.triggered").value(true))
            .andExpect(jsonPath("$.encounter.monsterId").value("spined-rat"))
            .andExpect(jsonPath("$.encounter.monsterName").value("Rato Esporado"))
            .andExpect(jsonPath("$.encounter.combatImage").value("/images/monsters/spined-rat-combat.webp"))
    }

    @Test
    fun `Cemyther exposes the spined rat random encounter`() {
        val sessionId = createSession()

        mockMvc.perform(
            post("/api/session/$sessionId/regions/cemyther/encounters/attempt")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"source":"MOVEMENT"}"""),
        )
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.triggered").value(true))
            .andExpect(jsonPath("$.encounter.monsterId").value("spined-rat"))
            .andExpect(jsonPath("$.encounter.combatImage").value("/images/monsters/spined-rat-combat.webp"))
    }

    @Test
    fun `Mortem Selium exposes the odious cyclops random encounter`() {
        val sessionId = createSession()

        mockMvc.perform(get("/regions/mortem-selium"))
            .andExpect(status().isOk)
            .andExpect(content().string(org.hamcrest.Matchers.containsString("data-region-slug=\"mortem-selium\"")))

        mockMvc.perform(
            post("/api/session/$sessionId/regions/mortem-selium/encounters/attempt")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"source":"MOVEMENT"}"""),
        )
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.triggered").value(true))
            .andExpect(jsonPath("$.encounter.monsterId").value("odious-cyclops"))
            .andExpect(jsonPath("$.encounter.monsterName").value("Ciclope Odioso"))
            .andExpect(jsonPath("$.encounter.combatImage").value("/images/monsters/odious-cyclops-combat-v2.webp"))
    }

    @Test
    fun `Black Rock Valley exposes the soldier skeleton random encounter`() {
        val sessionId = createSession()

        mockMvc.perform(get("/regions/vale-das-rochas-negras"))
            .andExpect(status().isOk)
            .andExpect(content().string(org.hamcrest.Matchers.containsString("data-region-slug=\"vale-das-rochas-negras\"")))

        mockMvc.perform(
            post("/api/session/$sessionId/regions/vale-das-rochas-negras/encounters/attempt")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"source":"MOVEMENT"}"""),
        )
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.triggered").value(true))
            .andExpect(jsonPath("$.encounter.monsterId").value("soldier-skeleton"))
            .andExpect(jsonPath("$.encounter.monsterName").value("Soldier Skeleton"))
            .andExpect(jsonPath("$.encounter.combatImage").value("/images/monsters/soldier-skeleton-combat.webp"))
    }

    @Test
    fun `Black Rock Valley exposes the beholder random encounter`() {
        val beholderMockMvc = MockMvcBuilders.standaloneSetup(
            controller(
                encounterRandom = object : EncounterRandom {
                    override fun nextDouble(): Double = 0.0

                    override fun nextInt(from: Int, until: Int): Int = from
                },
            ),
        ).build()
        val sessionId = createSession(target = beholderMockMvc)

        beholderMockMvc.perform(
            post("/api/session/$sessionId/regions/vale-das-rochas-negras/encounters/attempt")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"source":"MOVEMENT"}"""),
        )
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.triggered").value(true))
            .andExpect(jsonPath("$.encounter.monsterId").value("beholder"))
            .andExpect(jsonPath("$.encounter.monsterName").value("Beholder"))
            .andExpect(jsonPath("$.encounter.combatImage").value("/images/monsters/beholder-combat-v2.webp"))
    }

    @Test
    fun `Blue Fire Cave exposes the elder beholder random encounter`() {
        val sessionId = createSession()

        mockMvc.perform(
            post("/api/session/$sessionId/regions/caverna-do-fogo-azul/encounters/attempt")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"source":"MOVEMENT"}"""),
        )
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.triggered").value(true))
            .andExpect(jsonPath("$.encounter.monsterId").value("elder-beholder"))
            .andExpect(jsonPath("$.encounter.monsterName").value("Elder Beholder"))
            .andExpect(jsonPath("$.encounter.combatImage").value("/images/monsters/elder-beholder-combat-v2.webp"))
    }

    @Test
    fun `random encounter client keeps express combat inside the map`() {
        val script = Path("src/main/resources/static/scripts/chat.js").readText()
        val styles = Path("src/main/resources/static/styles/sentinel.css").readText()
        val encounterController = script
            .substringAfter("const RandomEncounterController")
            .substringBefore("const setupMapNavigation")

        assertContains(script, "RandomEncounterController")
        assertContains(script, "idleDelays: [3000, 6000, 9000]")
        assertContains(script, "RandomEncounterController.onMapMovement()")
        assertContains(script, "data-encounter-action=\"ATTACK\"")
        assertContains(script, "data-encounter-action=\"DEFEND\"")
        assertContains(script, "data-encounter-action=\"FLEE\"")
        assertContains(script, "JourneyRecapView.remember(response.journeySummary)")
        assertContains(script, "JourneyRecapView.ensureContainer()")
        assertContains(script, "data-player-life-bar")
        assertContains(script, "appendLogEntries")
        assertContains(script, "RandomEncounterController.pulseScene()")
        assertContains(script, "sceneStrikeDirection *= -1")
        assertContains(script, "animation.id = \"wild-encounter-strike\"")
        assertContains(script, "wild-encounter-defeat-wash")
        assertContains(script, "is-monster-defeated")
        assertContains(script, "data-encounter-loot")
        assertContains(script, "RandomEncounterController.lootMarkup")
        assertContains(script, "Espólios encontrados")
        assertContains(script, "data-encounter-loot-choice")
        assertContains(script, "resolveRandomEncounterLoot")
        assertContains(script, "Deixar para trás")
        assertContains(script, "Recolher espólios")
        assertContains(script, "Nada encontrado")
        assertContains(script, "InventoryView.sync(response.inventory ?? [], response.itemInventory ?? [])")
        assertContains(script, "await RandomEncounterController.close()")
        assertFalse(script.contains("lootMarkup(encounter, response.choice)"))
        assertContains(styles, ".wild-encounter-loot")
        assertContains(styles, ".wild-loot-item")
        assertContains(styles, ".wild-loot-actions")
        assertContains(script, "encounter.outcome === \"VICTORY\"")
        assertContains(script, "Seguir adiante")
        assertContains(script, "Sua jornada chegou ao fim")
        assertFalse(script.contains("A mata reclamou sua jornada"))
        assertFalse(script.contains("Triplex Pharum silencia enquanto uma nova marca é escrita."))
        assertContains(script, "overlay.classList.add(\"is-closing\")")
        assertFalse(script.contains("wild-encounter-nav"))
        assertEquals(1, Regex("""overlay\.innerHTML\s*=""").findAll(encounterController).count())
        assertContains(styles, ".wild-encounter-dialog")
        assertContains(styles, "width: min(980px, 100%)")
        assertContains(styles, ".wild-encounter-actions")
        assertContains(styles, ".wild-encounter-defeat-wash")
        assertContains(styles, ".wild-encounter-scene.is-monster-defeated .wild-encounter-defeat-wash")
        assertContains(styles, "contain: paint")
        assertContains(styles, "font-size: .82rem")
        assertContains(styles, "height: 104px")
        assertContains(styles, "grid-template-rows: auto minmax(0, 1fr)")
        assertContains(styles, ".wild-encounter-decision")
        assertContains(styles, ".wild-encounter-decision[data-outcome=\"DEFEAT\"] .wild-encounter-resolution")
        assertContains(styles, "background: linear-gradient(135deg, #922a36, #621621)")
        assertContains(styles, "height: 88px")
        assertContains(styles, "height: 112px")
        assertContains(styles, ".combatant-card.took-damage")
        assertContains(styles, ".wild-encounter-log li.is-new")
        assertContains(styles, ".wild-encounter-overlay.is-closing")
        assertContains(styles, "@keyframes wild-encounter-dialog-out")
        assertFalse(styles.contains(".wild-encounter-nav"))
        assertContains(styles, "@media (prefers-reduced-motion: reduce)")
    }

    @Test
    fun `Capital Omnis exposes the house and image led interior route`() {
        mockMvc.perform(get("/regions/capital-omnis"))
            .andExpect(status().isOk)
            .andExpect(content().string(org.hamcrest.Matchers.containsString("Casa do Viajante")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("data-house-card=\"casa-do-viajante\"")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("data-house-image=\"\"")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("data-house-sale-seal=\"\"")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("Conhecer residência")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("casa-do-viajante-stage-1.png")))

        mockMvc.perform(get("/houses/casa-do-viajante"))
            .andExpect(status().isOk)
            .andExpect(content().string(org.hamcrest.Matchers.containsString("id=\"house-interior-art\"")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("house-deed-panel")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("data-region-travel-name=\"Capital Omnis\"")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("Voltar para Capital Omnis")))
    }

    @Test
    fun `house purchase is enforced by backend and repeated request is idempotent`() {
        val sessionId = createSession()
        credit(sessionId, 500)

        mockMvc.perform(post("/api/session/$sessionId/houses/casa-do-viajante/purchase"))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.success").value(true))
            .andExpect(jsonPath("$.changed").value(true))
            .andExpect(jsonPath("$.house.currentStage").value(1))
            .andExpect(jsonPath("$.house.goldCoins").value(0))
            .andExpect(jsonPath("$.house.citizenship").value("Capital Omnis"))

        mockMvc.perform(post("/api/session/$sessionId/houses/casa-do-viajante/purchase"))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.changed").value(false))
            .andExpect(jsonPath("$.house.goldCoins").value(0))

        mockMvc.perform(get("/api/session/$sessionId/profile"))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.citizenship").value("Capital Omnis"))

        mockMvc.perform(get("/api/session/$sessionId/houses/casa-do-viajante/interior"))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.house.accessible").value(true))
            .andExpect(jsonPath("$.house.stageImage").value("/images/houses/casa-do-viajante-stage-1.png"))
    }

    @Test
    fun `house purchase and access are refused when rules are not satisfied`() {
        val sessionId = createSession()

        mockMvc.perform(post("/api/session/$sessionId/houses/casa-do-viajante/purchase"))
            .andExpect(status().isConflict)
            .andExpect(jsonPath("$.success").value(false))
            .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("Saldo insuficiente")))

        mockMvc.perform(get("/api/session/$sessionId/houses/casa-do-viajante/interior"))
            .andExpect(status().isForbidden)
            .andExpect(jsonPath("$.success").value(false))
    }

    @Test
    fun `house state exposes all upgrade requirements and disabled resource flow`() {
        val sessionId = createSession()

        mockMvc.perform(get("/api/session/$sessionId/houses/casa-do-viajante"))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.purchasePrice").value(500))
            .andExpect(jsonPath("$.currentStage").value(1))
            .andExpect(jsonPath("$.nextUpgrade.targetStage").value(2))
            .andExpect(jsonPath("$.nextUpgrade.canAfford").value(false))
            .andExpect(jsonPath("$.nextUpgrade.requirements[0].resourceType").value("WOOD"))
            .andExpect(jsonPath("$.nextUpgrade.requirements[0].quantity").value(30))
            .andExpect(jsonPath("$.nextUpgrade.requirements[1].resourceType").value("STONE"))
            .andExpect(jsonPath("$.nextUpgrade.requirements[1].quantity").value(20))
    }

    @Test
    fun `house client preserves the session and renders purchase upgrade citizenship and interior states`() {
        val script = Path("src/main/resources/static/scripts/chat.js").readText()
        val styles = Path("src/main/resources/static/styles/sentinel.css").readText()

        assertContains(script, "localStorage.getItem(sessionKey)")
        assertContains(script, "HouseCards")
        assertContains(script, "HousePurchaseModal")
        assertContains(script, "isMapControlTarget")
        assertContains(script, ".house-map-card")
        assertContains(script, "setupHouseInterior")
        assertContains(script, "/houses/${'$'}{houseId}/purchase")
        assertContains(script, "profile.citizenship")
        assertContains(script, "summary.citizenship")
        assertContains(styles, ".house-interior-art")
        assertContains(styles, ".house-deed-panel")
        assertContains(styles, ".house-map-card")
        assertContains(styles, ".house-map-preview")
        assertContains(styles, ".house-purchase-modal")
        assertContains(styles, ".house-purchase-dialog::after")
        assertContains(styles, ".house-purchase-art::before")
        assertContains(styles, "mask-image: linear-gradient(90deg")
        assertContains(script, "data-house-image")
        assertContains(styles, "@media (max-width: 680px)")
    }

    @Test
    fun `avatar selection crossfades its portrait over the creation map`() {
        val script = Path("src/main/resources/static/scripts/chat.js").readText()
        val styles = Path("src/main/resources/static/styles/sentinel.css").readText()

        assertContains(script, "showAvatarPreview")
        assertContains(script, "creation-avatar-preview-secondary")
        assertContains(script, "activeAvatarPreview = -1")
        assertContains(script, "Escolha um avatar para sua jornada.")
        assertContains(script, "hideAvatarPreviewOutsideChoice")
        assertContains(script, "classList.remove(\"is-visible\")")
        assertContains(script, "document.addEventListener(\"pointerdown\"")
        assertContains(styles, ".creation-avatar-preview.is-visible")
        assertContains(styles, ".creation-avatar-preview img.is-active")
        assertContains(styles, "mix-blend-mode: screen")
        assertContains(styles, "opacity 240ms")
        assertContains(styles, "radial-gradient(ellipse 92% 96%")
        assertContains(styles, "prefers-reduced-motion: reduce")
    }

    @Test
    fun `home presents the adventurer hall with both ranking views and resilient states`() {
        val home = mockMvc.perform(get("/"))
            .andExpect(status().isOk)
            .andExpect(content().string(org.hamcrest.Matchers.containsString("adventurer-rankings-trigger")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("Melhores aventureiros")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("Aventureiros recentes")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("adventurer-rankings-close")))
            .andReturn()
            .response
            .contentAsString

        assertTrue(home.indexOf("start-session") < home.indexOf("adventurer-rankings-trigger"))
        assertTrue(home.indexOf("</form>") < home.indexOf("adventurer-rankings-trigger"))

        mockMvc.perform(get("/api/adventurers/best"))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.length()").value(0))
        mockMvc.perform(get("/api/adventurers/recent"))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.length()").value(0))

        val script = Path("src/main/resources/static/scripts/chat.js").readText()
        val styles = Path("src/main/resources/static/styles/sentinel.css").readText()
        assertContains(script, "/api/adventurers/best")
        assertContains(script, "/api/adventurers/recent")
        assertContains(script, "adventurer-ranking-skeleton")
        assertContains(script, "adventurer-rankings-retry")
        assertContains(script, "Nenhuma crônica registrada")
        assertContains(script, "toLocaleDateString(\"pt-BR\")")
        assertContains(script, "records.slice(0, 10)")
        assertContains(styles, ".adventurer-ranking-row.is-top-1")
        assertContains(styles, ".adventurer-ranking-row.is-top-2")
        assertContains(styles, ".adventurer-ranking-row.is-top-3")
        assertContains(styles, "body.has-open-adventurer-rankings")
        assertContains(styles, "@media (max-width: 560px)")
    }

    @Test
    fun `character creation validates player names before the journey starts`() {
        val home = mockMvc.perform(get("/"))
            .andExpect(status().isOk)
            .andReturn()
            .response
            .contentAsString
        val script = Path("src/main/resources/static/scripts/chat.js").readText()
        val styles = Path("src/main/resources/static/styles/sentinel.css").readText()

        assertContains(home, "character-name-feedback")
        assertContains(home, "aria-describedby=\"character-name-feedback\"")
        assertContains(script, "validateCharacterName")
        assertContains(script, "toLocaleLowerCase(\"pt-BR\")")
        assertContains(styles, ".name-field input.is-invalid")
        assertContains(styles, ".name-feedback.is-error")
    }

    @Test
    fun `home offers a dismissible small-screen notice after first interaction`() {
        val home = mockMvc.perform(get("/"))
            .andExpect(status().isOk)
            .andReturn()
            .response
            .contentAsString
        val script = Path("src/main/resources/static/scripts/chat.js").readText()
        val styles = Path("src/main/resources/static/styles/sentinel.css").readText()

        assertContains(home, "mobile-screen-notice")
        assertContains(home, "ChatRP ainda está sendo refinado para telas pequenas")
        assertContains(home, "mobile-screen-notice-close")
        assertContains(script, "setupSmallScreenNotice")
        assertContains(script, "chatrp-small-screen-notice-seen")
        assertContains(script, "window.matchMedia(\"(max-width: 640px)\")")
        assertContains(script, "document.addEventListener(\"pointerdown\", reveal")
        assertContains(styles, ".mobile-screen-notice.is-visible")
        assertContains(styles, "@media (max-width: 640px)")
        assertContains(styles, "@keyframes mobile-screen-notice-enter")
    }

    @Test
    fun `player death keeps the journey locked until its final recap is acknowledged`() {
        val page = mockMvc.perform(get("/conversation/sentinel"))
            .andExpect(status().isOk)
            .andReturn()
            .response
            .contentAsString
        val script = Path("src/main/resources/static/scripts/chat.js").readText()
        val styles = Path("src/main/resources/static/styles/sentinel.css").readText()

        assertContains(page, "journey-recap")
        assertContains(script, "/journey-summary")
        assertContains(script, "TimelineEndView")
        assertContains(script, "JourneyRecapView")
        assertContains(script, "createShareImage")
        assertContains(script, "document.createElement(\"canvas\")")
        assertContains(script, "canvas.width = 1600")
        assertContains(script, "Sentry Cinzel")
        assertContains(script, "Sentry Garamond")
        assertContains(script, "NPCS ABATIDOS")
        assertContains(script, "document.fonts?.ready")
        assertContains(script, "formatCompactNumber")
        assertContains(script, "${'$'}{formatCompactNumber(summary.progression.experience)} EXP")
        assertContains(script, "formatNumber(summary.score)")
        assertContains(script, "pontos conquistados nesta linha do tempo")
        assertContains(script, "658, 570")
        assertContains(script, "roundedRect(618, 376, 898, 220, 8)")
        assertContains(script, "Compartilhar resultado")
        assertContains(script, "Encerrar jornada")
        assertContains(script, "SessionStore.clear();\n        window.location.href = \"/\";")
        assertContains(styles, ".journey-recap-card")
        assertContains(styles, ".journey-score")
        assertContains(script, "journey-citizenship")
        assertContains(styles, ".journey-milestones > .journey-citizenship")
        assertContains(styles, "grid-column: 1 / -1")
        assertContains(script, "summary.equipment")
        assertContains(script, "Último conjunto equipado")
        assertContains(styles, ".journey-loadout-grid")
        assertContains(styles, ".conversation-screen.is-timeline-ended .conversation-map-return")
        assertContains(styles, "@media (prefers-reduced-motion: reduce)")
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
            .andExpect(content().string(org.hamcrest.Matchers.containsString("sentry-frame")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("creation-home-brand")))
            .andExpect(content().string(org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("sentry-topbar"))))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("creation-stage")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("journal-panel")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("/images/players/male-default-character-2.png")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("/images/players/female-default-character-2.png")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("creation-avatar-preview")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("creation-avatar-preview-primary")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("creation-companion-copy")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("Próxima etapa")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("Explore o mapa")))
            .andExpect(content().string(org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("candle-glow"))))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("maxlength=\"24\"")))
            .andExpect(content().string(org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("avatar-option active"))))

        mockMvc.perform(get("/npcs"))
            .andExpect(status().isOk)
            .andExpect(content().string(org.hamcrest.Matchers.containsString("app-shell")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("sentry-frame")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("sentry-topbar")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("player-progression")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("experience-track")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("header-gold-balance")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("""data-soundtrack-src="/audio/soundtracks/main-map.mp3"""")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("""id="soundtrack-toggle"""")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("map-stage")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("diary-panel")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("journal-panel")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("npc-card-copy")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("region-card")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("region-card-media")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("region-card-signal")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("Um antigo limiar guardado")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("""href="/regions/the-gate"""")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("Triplex Pharum")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("Tres luzes antigas vigiam a costa")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("""href="/regions/triple-lighthouse"""")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("Celtae &amp; Elphus")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("A improvavel irmandade dos celtas e elfos")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("""href="/regions/celts-and-elves"""")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("Cemyther")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("Reino dos Mortos, onde nenhum caminho aponta para fora.")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("""href="/regions/cemyther"""")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("Mortem Selium")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("A arena universal onde o reino resolve seus conflitos")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("""href="/regions/mortem-selium"""")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("Capital Omnis")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("O principal reino de Mundeos")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("""href="/regions/capital-omnis"""")))
            .andExpect(content().string(org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("""href="/conversation/sentinel""""))))
    }

    @Test
    fun `region screen renders npcs inside selected submap`() {
        mockMvc.perform(get("/regions/the-gate"))
            .andExpect(status().isOk)
            .andExpect(content().string(org.hamcrest.Matchers.containsString("map-stage")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("""data-soundtrack-src="/audio/soundtracks/the-gate.mp3"""")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("""id="soundtrack-toggle"""")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("submap_the_gate.png")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("Voltar ao mapa principal")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("player-progression")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("experience-track")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("header-gold-balance")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("""href="/conversation/sentinel"""")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("""style="left: 52%; top: 88%"""")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("npc-avatar-image")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("npc-card-body")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("npc-card-signal")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("/images/npcs/sentinel-avatar.png")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("The Sentinel")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("Orc Shakam")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("Hostil")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("style=\"left: 75%; top: 148%\"")))
    }

    @Test
    fun `triple lighthouse region renders its submap`() {
        mockMvc.perform(get("/regions/triple-lighthouse"))
            .andExpect(status().isOk)
            .andExpect(content().string(org.hamcrest.Matchers.containsString("map-stage")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("""data-soundtrack-src="/audio/soundtracks/triplex-pharum.mp3"""")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("""id="soundtrack-toggle"""")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("submap-triple-lighthouse.png")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("Triplex Pharum")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("O triplo farol esta sempre a vigiar a costa.")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("Athoz, Senhor dos Lobos")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("""href="/conversation/athoz"""")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("""style="left: 68%; top: 126%"""")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("/images/npcs/athoz-avatar.png")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("Darax Village")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("""href="/regions/darax-village""")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("""style="left: 72%; top: 38%""")))
    }

    @Test
    fun `Athoz conversation inherits the Triplex Pharum soundtrack`() {
        mockMvc.perform(get("/conversation/athoz"))
            .andExpect(status().isOk)
            .andExpect(content().string(org.hamcrest.Matchers.containsString("Athoz, Senhor dos Lobos")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("/images/npcs/athoz-avatar.png")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("Triplex Pharum")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("""data-soundtrack-src="/audio/soundtracks/triplex-pharum.mp3"""")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("""id="soundtrack-toggle"""")))
    }

    @Test
    fun `Darax Village is accessible from Triplex Pharum and returns there`() {
        mockMvc.perform(get("/regions/darax-village"))
            .andExpect(status().isOk)
            .andExpect(content().string(org.hamcrest.Matchers.containsString("data-region-slug=\"darax-village\"")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("Darax Village")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("submap-darax-village.png")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("data-soundtrack-src=\"/audio/soundtracks/darax-village.mp3\"")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("href=\"/regions/triple-lighthouse\"")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("Voltar para Triplex Pharum")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("Kawe, o Propagador")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("href=\"/conversation/kawe\"")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("style=\"left: 46%; top: 96%\"")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("/images/npcs/kawe-avatar.png")))
    }

    @Test
    fun `Kawe conversation inherits the Darax Village soundtrack`() {
        mockMvc.perform(get("/conversation/kawe"))
            .andExpect(status().isOk)
            .andExpect(content().string(org.hamcrest.Matchers.containsString("Kawe, o Propagador")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("/images/npcs/kawe-avatar.png")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("Darax Village")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("conversation-map-return")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("href=\"/regions/darax-village\"")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("Voltar para Darax Village")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("data-soundtrack-src=\"/audio/soundtracks/darax-village.mp3\"")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("id=\"soundtrack-toggle\"")))
    }

    @Test
    fun `Shawbler conversation inherits the Misty Forest soundtrack`() {
        mockMvc.perform(get("/conversation/shawbler"))
            .andExpect(status().isOk)
            .andExpect(content().string(org.hamcrest.Matchers.containsString("Shawbler, Senhor da Floresta")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("/images/npcs/shawbler-avatar.png")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("Floresta Nevoeira")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("conversation-map-return")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("""href="/regions/floresta-nevoeira""")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("Voltar para Floresta Nevoeira")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("""data-soundtrack-src="/audio/soundtracks/chains-of-forest.mp3""")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("""id="soundtrack-toggle""")))
    }

    @Test
    fun `celts and elves region renders its submap`() {
        mockMvc.perform(get("/regions/celts-and-elves"))
            .andExpect(status().isOk)
            .andExpect(content().string(org.hamcrest.Matchers.containsString("map-stage")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("""data-soundtrack-src="/audio/soundtracks/celtae-elphus.mp3"""")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("""id="soundtrack-toggle"""")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("submap-celts-and-elves.png")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("Celtae &amp; Elphus")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("Reino dos Celtas e Elfos, a improvavel irmandade.")))
    }

    @Test
    fun `Celtae and Elphus exposes its nested forest valley and cave maps with a shared soundtrack`() {
        mockMvc.perform(get("/regions/celts-and-elves"))
            .andExpect(status().isOk)
            .andExpect(content().string(org.hamcrest.Matchers.containsString("Floresta Nevoeira")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("""href="/regions/floresta-nevoeira""")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("region-subregion-card")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("""style="left: 40%; top: 118%""")))

        mockMvc.perform(get("/regions/floresta-nevoeira"))
            .andExpect(status().isOk)
            .andExpect(content().string(org.hamcrest.Matchers.containsString("data-region-slug=\"floresta-nevoeira\"")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("""data-soundtrack-src="/audio/soundtracks/chains-of-forest.mp3""")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("submap-floresta-nevoeira.png")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("Shawbler, Senhor da Floresta")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("""href="/conversation/shawbler""")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("""style="left: 50%; top: 48%""")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("/images/npcs/shawbler-avatar.png")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("""href="/regions/celts-and-elves""")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("""class="map-copy-hint""")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("Voltar para Celtae &amp; Elphus")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("Vale das Rochas Negras")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("""href="/regions/vale-das-rochas-negras""")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("region-subregion-card")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("""style="left: 46%; top: 112%""")))

        mockMvc.perform(get("/regions/vale-das-rochas-negras"))
            .andExpect(status().isOk)
            .andExpect(content().string(org.hamcrest.Matchers.containsString("data-region-slug=\"vale-das-rochas-negras\"")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("""data-soundtrack-src="/audio/soundtracks/chains-of-forest.mp3""")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("submap-vale-das-rochas-negras.png")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("""href="/regions/floresta-nevoeira""")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("Voltar para Floresta Nevoeira")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("Caverna do Fogo Azul")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("""href="/regions/caverna-do-fogo-azul""")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("region-subregion-card")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("""style="left: 64%; top: 94%""")))

        mockMvc.perform(get("/regions/caverna-do-fogo-azul"))
            .andExpect(status().isOk)
            .andExpect(content().string(org.hamcrest.Matchers.containsString("data-region-slug=\"caverna-do-fogo-azul\"")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("""data-soundtrack-src="/audio/soundtracks/chains-of-forest.mp3""")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("submap-caverna-do-fogo-azul.png")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("""href="/regions/vale-das-rochas-negras""")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("Voltar para Vale das Rochas Negras")))
    }

    @Test
    fun `blue fire cave chest grants Rane Blade only once per session`() {
        val sessionId = createSession()

        mockMvc.perform(get("/regions/caverna-do-fogo-azul"))
            .andExpect(status().isOk)
            .andExpect(content().string(org.hamcrest.Matchers.containsString("""data-chest-card="blue-fire-rane-blade"""")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("""style="left: 59%; top: 74%"""")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("das Chamas Azuis")))

        mockMvc.perform(get("/api/session/$sessionId/chests/blue-fire-rane-blade"))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.opened").value(false))

        mockMvc.perform(post("/api/session/$sessionId/chests/blue-fire-rane-blade/open"))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.success").value(true))
            .andExpect(jsonPath("$.changed").value(true))
            .andExpect(jsonPath("$.chest.opened").value(true))
            .andExpect(jsonPath("$.item.id").value("rane_blade"))
            .andExpect(jsonPath("$.item.name").value("Rane Blade"))
            .andExpect(jsonPath("$.item.rarity").value("RARE"))
            .andExpect(jsonPath("$.item.attackBonus").value(2))
            .andExpect(jsonPath("$.item.agilityBonus").value(1))
            .andExpect(jsonPath("$.item.icon").value("/images/equipment/rane-blade.png"))

        mockMvc.perform(post("/api/session/$sessionId/chests/blue-fire-rane-blade/open"))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.changed").value(false))

        mockMvc.perform(get("/api/session/$sessionId/profile"))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.inventory.length()").value(1))
            .andExpect(jsonPath("$.inventory[0].id").value("rane_blade"))
    }

    @Test
    fun `Darax Village chest grants Elden Crossbow only once per session`() {
        val sessionId = createSession()

        mockMvc.perform(get("/regions/darax-village"))
            .andExpect(status().isOk)
            .andExpect(content().string(org.hamcrest.Matchers.containsString("""data-chest-card="darax-elden-crossbow""")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("""style="left: 35%; top: 88%""")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("Vigília Rubra")))

        mockMvc.perform(post("/api/session/$sessionId/chests/darax-elden-crossbow/open"))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.changed").value(true))
            .andExpect(jsonPath("$.item.id").value("elden_crossbow"))
            .andExpect(jsonPath("$.item.name").value("Elden Crossbow"))
            .andExpect(jsonPath("$.item.attackBonus").value(1))
            .andExpect(jsonPath("$.item.agilityBonus").value(3))
            .andExpect(jsonPath("$.item.icon").value("/images/equipment/elden-crossbow.png"))

        mockMvc.perform(post("/api/session/$sessionId/chests/darax-elden-crossbow/open"))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.changed").value(false))
    }

    @Test
    fun `quest chest client renders an accessible reward reveal and persistent opened state`() {
        val script = Path("src/main/resources/static/scripts/chat.js").readText()
        val styles = Path("src/main/resources/static/styles/sentinel.css").readText()

        assertContains(script, "const ChestRewardModal")
        assertContains(script, "const ChestCards")
        assertContains(script, "setupChestCards()")
        assertContains(script, "/chests/${'$'}{chestId}/open")
        assertContains(script, "aria-modal=\"true\"")
        assertContains(script, "Relíquia de obtenção única nesta jornada.")
        assertContains(script, "InventoryView.sync(profile.inventory ?? [], profile.itemInventory ?? [])")
        assertContains(script, ".npc-card, .region-card, .house-map-card, .chest-map-marker")
        assertContains(styles, ".chest-map-marker")
        assertContains(styles, ".chest-map-marker:hover:not(:disabled)")
        assertContains(styles, "transform: translate(-50%, -50%)")
        assertFalse(styles.contains(".chest-map-marker:hover .chest-map-art"))
        assertFalse(styles.contains("transform: translateY(-2px) scale(1.02)"))
        assertContains(styles, ".chest-reward-modal")
        assertContains(styles, ".chest-reward-dialog")
        assertContains(styles, ".chest-reward-modal.is-closing")
        assertContains(styles, "@media (max-width: 680px)")
        assertContains(styles, "@media (prefers-reduced-motion: reduce)")
    }

    @Test
    fun `cemyther region renders its submap`() {
        mockMvc.perform(get("/regions/cemyther"))
            .andExpect(status().isOk)
            .andExpect(content().string(org.hamcrest.Matchers.containsString("map-stage")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("""data-soundtrack-src="/audio/soundtracks/cemyther.mp3"""")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("""id="soundtrack-toggle"""")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("submap-cemyther.png")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("Cemyther")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("""href="/conversation/felicio"""")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("""style="left: 58%; top: 56%"""")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("/images/npcs/felicio-avatar.png")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("Jester Felicio")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("Reino dos Mortos, onde nenhum caminho aponta para fora.")))
    }

    @Test
    fun `felicio conversation inherits cemyther soundtrack`() {
        mockMvc.perform(get("/conversation/felicio"))
            .andExpect(status().isOk)
            .andExpect(content().string(org.hamcrest.Matchers.containsString("Jester Felicio")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("/images/npcs/felicio-avatar.png")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("Cemyther")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("Um anfitriao morto-vivo de riso quebrado, ainda preso a piada que lhe tomou a corte e a vida.")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("""data-soundtrack-src="/audio/soundtracks/cemyther.mp3"""")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("""id="soundtrack-toggle"""")))
    }

    @Test
    fun `mortem selium region renders its submap`() {
        mockMvc.perform(get("/regions/mortem-selium"))
            .andExpect(status().isOk)
            .andExpect(content().string(org.hamcrest.Matchers.containsString("map-stage")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("""data-soundtrack-src="/audio/soundtracks/mortem-selium.mp3"""")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("""id="soundtrack-toggle"""")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("submap-mortem-selium.png")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("Mortem Selium")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("""href="/conversation/ivann"""")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("""style="left: 60%; top: 190%"""")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("/images/npcs/ivann-avatar.png")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("Ivann, o Bardo")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("Arena universal, onde todos os problemas do reino sao sanados.")))
    }

    @Test
    fun `ivann conversation inherits mortem selium soundtrack`() {
        mockMvc.perform(get("/conversation/ivann"))
            .andExpect(status().isOk)
            .andExpect(content().string(org.hamcrest.Matchers.containsString("Ivann, o Bardo")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("/images/npcs/ivann-avatar.png")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("Um bardo de sorriso facil e alma ferida, carregando musica onde a arena so espera sangue.")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("""data-soundtrack-src="/audio/soundtracks/mortem-selium.mp3"""")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("""id="soundtrack-toggle"""")))
    }

    @Test
    fun `capital omnis region renders its submap`() {
        mockMvc.perform(get("/regions/capital-omnis"))
            .andExpect(status().isOk)
            .andExpect(content().string(org.hamcrest.Matchers.containsString("map-stage")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("""data-soundtrack-src="/audio/soundtracks/capital-omnis.mp3"""")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("""id="soundtrack-toggle"""")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("submap-capital-omnis.png")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("Capital Omnis")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("""href="/conversation/kampola"""")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("""style="left: 54%; top: 48%"""")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("/images/npcs/kampola-avatar.png")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("Rei Kampola")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("Principal Reino de Mundeos.")))
    }

    @Test
    fun `kampola conversation renders capital omnis identity`() {
        mockMvc.perform(get("/conversation/kampola"))
            .andExpect(status().isOk)
            .andExpect(content().string(org.hamcrest.Matchers.containsString("Rei Kampola")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("/images/npcs/kampola-avatar.png")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("Capital Omnis")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("""data-soundtrack-src="/audio/soundtracks/capital-omnis.mp3"""")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("""id="soundtrack-toggle"""")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("Um rei cercado por ouro e distancia, tentando mudar Mondeos sem aprender a se aproximar do povo.")))
    }

    @Test
    fun `monster conversation initially locks map and interaction controls`() {
        mockMvc.perform(get("/conversation/orc_shakam"))
            .andExpect(status().isOk)
            .andExpect(content().string(org.hamcrest.Matchers.containsString(StaticAssets.STYLES)))
            .andExpect(content().string(org.hamcrest.Matchers.containsString(StaticAssets.CHAT_SCRIPT)))
            .andExpect(content().string(org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("""id="map-navigation"""))))
            .andExpect(content().string(org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("conversation-map-return"))))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("""id="encounter-lock""")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("Aguarde o primeiro golpe antes de agir.")))
    }

    @Test
    fun `conversation page uses attack mode selector instead of separate attack form`() {
        val page = mockMvc.perform(get("/conversation/sentinel"))
            .andExpect(status().isOk)
            .andExpect(content().string(org.hamcrest.Matchers.containsString("sentry-frame")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("sentry-topbar")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("""id="player-progression"""")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("experience-track")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("""id="header-gold-balance"""")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("Saldo: 0 moedas de ouro")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("encounter-panel")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("conversation-avatar-frame")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("""id="npc-detail-trigger"""")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("""aria-controls="npc-detail-card"""")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("""id="npc-detail-card"""")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("""id="npc-detail-close"""")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("Dossie do NPC")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("Sabedoria")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("Uma vigia antiga entre mundos, imovel por dever e pesada pelo silencio do portao.")))
            .andExpect(content().string(org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("Um encontro vivo, lembrado somente por esta linha do tempo."))))
            .andExpect(content().string(org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("Um encontro registrado somente nesta linha do tempo."))))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("/images/npcs/sentinel-avatar.png")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("npc-hud")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("""id="npc-status"""")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("npc-status-hidden")))
            .andExpect(content().string(org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString(">Vivo<"))))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("player-hud")))
            .andExpect(content().string(org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("floating-nav"))))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("death-panel")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("You are dead!")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("""id="chat-form"""")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("""id="attack-mode"""")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("""id="steal-mode"""")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("action-mode-panel attack-mode-panel")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("action-mode-panel steal-mode-panel")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("""id="attack-hint-close"""")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("""id="steal-target-close"""")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("Descreva seu golpe")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("Escolha um item do NPC")))
            .andExpect(content().string(org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("""id="attack-form""""))))
            .andExpect(content().string(org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("""aria-modal="true""""))))
            .andReturn()
            .response
            .contentAsString

        assertEquals(0, Regex("""href="/npcs"""").findAll(page).count())
        assert(page.indexOf("""id="messages"""") < page.indexOf("""id="death-panel""""))
        assert(page.indexOf("""id="death-panel"""") < page.indexOf("""id="chat-form""""))
        assertContains(page, Regex("""id="messages"[\s\S]*id="death-panel"[\s\S]*class="equipment-panel player-equipment-panel"""))
    }

    @Test
    fun `region navigation shows travel transition before opening submap`() {
        val script = Path("src/main/resources/static/scripts/chat.js").readText()
        val styles = Path("src/main/resources/static/styles/sentinel.css").readText()

        assertContains(script, "setupRegionTravel")
        assertContains(script, ".region-card, .map-route-back, .house-return-button")
        assertContains(script, "region-travel-overlay")
        assertContains(script, "Viajando para")
        assertContains(script, "A rota se abre adiante.")
        assertContains(script, "SoundtrackController.fadeOut(900)")
        assertContains(script, "}, 2000)")
        assertContains(script, "rect.width < 840 ? 1.54 : 1.32")
        assertContains(script, "const dragWeight = 0.62")
        assertContains(styles, ".region-travel-overlay")
        assertContains(styles, "backdrop-filter: blur(10px)")
        assertContains(styles, ".map-copy-hint .map-route-back")
        assertContains(styles, "font-size: 0.88rem;")
        assertContains(styles, ".map-stage")
        assertContains(styles, "grid-template-rows: auto minmax(320px, 1fr) auto")
        assertContains(styles, ".map-viewport")
        assertContains(styles, "position: relative")
        assertContains(styles, ".region-card-media")
        assertContains(styles, ".region-card-signal::before")
        assertContains(styles, ".npc-card-signal::before")
        assertContains(styles, ".house-map-action::after")
        assertContains(styles, "mask-image: linear-gradient(90deg")
        assertContains(styles, ".region-marker-2")
        assertContains(styles, ".region-marker-3")
        assertContains(styles, ".region-marker-4")
        assertContains(styles, ".region-marker-5")
        assertContains(styles, ".region-marker-6")
    }

    @Test
    fun `main map soundtrack loops with mute and fade controls`() {
        val script = Path("src/main/resources/static/scripts/chat.js").readText()
        val styles = Path("src/main/resources/static/styles/sentinel.css").readText()

        assertContains(script, "soundtrackMuteKey")
        assertContains(script, "SoundtrackController")
        assertContains(script, "targetVolume: 0.24")
        assertContains(script, "audio.loop = true")
        assertContains(script, "playFromStart")
        assertContains(script, "fadeTo(SoundtrackController.targetVolume, 900)")
        assertContains(script, "localStorage.setItem(soundtrackMuteKey")
        assertContains(script, "SoundtrackController.init()")
        assertContains(styles, ".soundtrack-toggle")
        assertContains(styles, ".soundtrack-toggle.is-muted")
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
        assert(script.indexOf("await loadEquipmentPanel(npcId);\r\n        handleSessionEnd(body);") >= 0 ||
            script.indexOf("await loadEquipmentPanel(npcId);\n        handleSessionEnd(body);") >= 0)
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
            .andExpect(jsonPath("$.playerName").value("Ayla"))
            .andExpect(jsonPath("$.playerStatus.life").value(60))
            .andExpect(jsonPath("$.playerStatus.maxLife").value(60))
            .andExpect(jsonPath("$.playerStatus.attack").value(0))
            .andExpect(jsonPath("$.playerStatus.defense").value(0))
            .andExpect(jsonPath("$.playerStatus.agility").value(10))
            .andExpect(jsonPath("$.playerStatus.wisdom").value(0))
            .andExpect(jsonPath("$.playerProgression.level").value(1))
            .andExpect(jsonPath("$.playerProgression.experience").value(0))
            .andExpect(jsonPath("$.playerProgression.nextLevelExperience").value(100))
            .andExpect(jsonPath("$.playerProgression.unspentAttributePoints").value(0))
            .andExpect(jsonPath("$.npc[0].slot").value("HAND_WEAPON"))
            .andExpect(jsonPath("$.npc[0].item.name").value("Giant Sword"))
            .andExpect(jsonPath("$.npc[0].item.icon").value("/images/equipment/giant-sword.webp"))
            .andExpect(jsonPath("$.npc[0].item.attackBonus").doesNotExist())
            .andExpect(jsonPath("$.player[0].slot").value("HAND_WEAPON"))
            .andExpect(jsonPath("$.player[0].item").doesNotExist())
            .andExpect(jsonPath("$.inventory.length()").value(0))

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
            .andExpect(jsonPath("$.theftSummary.stolenItem.icon").value("/images/equipment/giant-sword.webp"))
            .andExpect(jsonPath("$.equipment.playerStatus.attack").value(7))
            .andExpect(jsonPath("$.equipment.playerStatus.defense").value(0))
            .andExpect(jsonPath("$.equipment.player[0].item.icon").value("/images/equipment/giant-sword.webp"))
            .andExpect(jsonPath("$.equipment.player[0].item.attackBonus").value(7))
            .andExpect(jsonPath("$.equipment.player[0].item.defenseBonus").value(0))
    }

    @Test
    fun `equipment endpoint exposes ivann bard loadout`() {
        val sessionId = createSession()

        mockMvc.perform(post("/api/session/$sessionId/npc/ivann/select"))
            .andExpect(status().isOk)

        mockMvc.perform(get("/api/session/$sessionId/npc/ivann/equipment"))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.npc[0].slot").value("HAND_WEAPON"))
            .andExpect(jsonPath("$.npc[0].item.name").value("Violence"))
            .andExpect(jsonPath("$.npc[0].item.category").value("LUTE"))
            .andExpect(jsonPath("$.npc[0].item.icon").value("/images/equipment/violence-lute.webp"))
            .andExpect(jsonPath("$.npc[1].item.name").value("Scratched Leather Shield"))
            .andExpect(jsonPath("$.npc[1].item.icon").value("/images/equipment/scratched-leather-shield.webp"))
            .andExpect(jsonPath("$.npc[2].item.name").value("Green-Black Garb"))
            .andExpect(jsonPath("$.npc[3].item.name").value("Green Feather Hat"))
    }

    @Test
    fun `equipment endpoint exposes Athoz wolf loadout`() {
        val sessionId = createSession()

        mockMvc.perform(post("/api/session/$sessionId/npc/athoz/select"))
            .andExpect(status().isOk)

        mockMvc.perform(get("/api/session/$sessionId/npc/athoz/equipment"))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.npc[0].item.name").value("Bright Sword"))
            .andExpect(jsonPath("$.npc[0].item.icon").value("/images/equipment/bright-sword.webp"))
            .andExpect(jsonPath("$.npc[1].item.name").value("Wolf Sigil Shield"))
            .andExpect(jsonPath("$.npc[1].item.icon").value("/images/equipment/wolf-sigil-shield.webp"))
            .andExpect(jsonPath("$.npc[2].item.name").value("Wolf Pelt Mantle"))
            .andExpect(jsonPath("$.npc[2].item.icon").value("/images/equipment/wolf-pelt-mantle.webp"))
            .andExpect(jsonPath("$.npc[3].item.name").value("Wolf's Vigil Eyepatch"))
            .andExpect(jsonPath("$.npc[3].item.icon").value("/images/equipment/wolf-vigil-eyepatch.webp"))
    }

    @Test
    fun `equipment endpoint exposes Shawbler druid loadout`() {
        val sessionId = createSession()

        mockMvc.perform(post("/api/session/$sessionId/npc/shawbler/select"))
            .andExpect(status().isOk)

        mockMvc.perform(get("/api/session/$sessionId/npc/shawbler/equipment"))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.npc[0].slot").value("HAND_WEAPON"))
            .andExpect(jsonPath("$.npc[0].item.name").value("Emerald Heart Staff"))
            .andExpect(jsonPath("$.npc[0].item.category").value("STAFF"))
            .andExpect(jsonPath("$.npc[0].item.icon").value("/images/equipment/emerald-heart-staff.webp"))
            .andExpect(jsonPath("$.npc[1].slot").value("SHIELD"))
            .andExpect(jsonPath("$.npc[1].item").doesNotExist())
            .andExpect(jsonPath("$.npc[2].item.name").value("Verdant Druid Mantle"))
            .andExpect(jsonPath("$.npc[2].item.icon").value("/images/equipment/verdant-druid-mantle.webp"))
            .andExpect(jsonPath("$.npc[3].item.name").value("Silver Grove Circlet"))
            .andExpect(jsonPath("$.npc[3].item.icon").value("/images/equipment/silver-grove-circlet.webp"))
            .andExpect(jsonPath("$.npc[4].item.name").value("Elder Mage Skirts"))
            .andExpect(jsonPath("$.npc[4].item.icon").value("/images/equipment/elder-mage-skirts.webp"))
    }

    @Test
    fun `equipment endpoint exposes Kawe rebel loadout`() {
        val sessionId = createSession()

        mockMvc.perform(post("/api/session/$sessionId/npc/kawe/select"))
            .andExpect(status().isOk)

        mockMvc.perform(get("/api/session/$sessionId/npc/kawe/equipment"))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.npc[0].slot").value("HAND_WEAPON"))
            .andExpect(jsonPath("$.npc[0].item.name").value("Crimson Knot Scythe"))
            .andExpect(jsonPath("$.npc[0].item.category").value("SCYTHE"))
            .andExpect(jsonPath("$.npc[0].item.icon").value("/images/equipment/crimson-knot-scythe.webp"))
            .andExpect(jsonPath("$.npc[1].item").doesNotExist())
            .andExpect(jsonPath("$.npc[2].item.name").value("Red Vanguard Mantle"))
            .andExpect(jsonPath("$.npc[2].item.icon").value("/images/equipment/red-vanguard-mantle.webp"))
            .andExpect(jsonPath("$.npc[3].item.name").value("Sunseal Turban"))
            .andExpect(jsonPath("$.npc[3].item.icon").value("/images/equipment/sunseal-turban.webp"))
            .andExpect(jsonPath("$.npc[4].item.name").value("Dune Pilgrim Skirts"))
            .andExpect(jsonPath("$.npc[4].item.icon").value("/images/equipment/dune-pilgrim-skirts.webp"))
    }

    @Test
    fun `equipment endpoint exposes kampola royal loadout`() {
        val sessionId = createSession()

        mockMvc.perform(post("/api/session/$sessionId/npc/kampola/select"))
            .andExpect(status().isOk)

        mockMvc.perform(get("/api/session/$sessionId/npc/kampola/equipment"))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.npc[0].slot").value("HAND_WEAPON"))
            .andExpect(jsonPath("$.npc[0].item.name").value("Warlord Sword"))
            .andExpect(jsonPath("$.npc[0].item.category").value("SWORD"))
            .andExpect(jsonPath("$.npc[0].item.rarity").value("EPIC"))
            .andExpect(jsonPath("$.npc[0].item.icon").value("/images/equipment/warlord-sword.webp"))
            .andExpect(jsonPath("$.npc[1].item.name").value("Royal Shield"))
            .andExpect(jsonPath("$.npc[1].item.icon").value("/images/equipment/royal-shield.webp"))
            .andExpect(jsonPath("$.npc[2].item.name").value("Noble Armor"))
            .andExpect(jsonPath("$.npc[2].item.icon").value("/images/equipment/noble-armor.png"))
            .andExpect(jsonPath("$.npc[3].item.name").value("Imperial Helmet"))
            .andExpect(jsonPath("$.npc[3].item.icon").value("/images/equipment/imperial-helmet.webp"))
            .andExpect(jsonPath("$.npc[4].item.name").value("Crown Legs"))
            .andExpect(jsonPath("$.npc[4].item.icon").value("/images/equipment/crown-legs.png"))
    }

    @Test
    fun `equipment endpoint exposes felicio undead jester loadout`() {
        val sessionId = createSession()

        mockMvc.perform(post("/api/session/$sessionId/npc/felicio/select"))
            .andExpect(status().isOk)

        mockMvc.perform(get("/api/session/$sessionId/npc/felicio/equipment"))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.npc[0].slot").value("HAND_WEAPON"))
            .andExpect(jsonPath("$.npc[0].item.name").value("Bone Axe"))
            .andExpect(jsonPath("$.npc[0].item.category").value("AXE"))
            .andExpect(jsonPath("$.npc[0].item.rarity").value("RARE"))
            .andExpect(jsonPath("$.npc[0].item.icon").value("/images/equipment/bone-axe.webp"))
            .andExpect(jsonPath("$.npc[1].item.name").value("Undead Shield"))
            .andExpect(jsonPath("$.npc[1].item.icon").value("/images/equipment/undead-shield.webp"))
            .andExpect(jsonPath("$.npc[3].item.name").value("Jester Helmet"))
            .andExpect(jsonPath("$.npc[3].item.icon").value("/images/equipment/jester-helmet.webp"))
            .andExpect(jsonPath("$.npc[4].item.name").value("Jester Legs"))
            .andExpect(jsonPath("$.npc[4].slot").value("LEGS"))
            .andExpect(jsonPath("$.npc[4].item.category").value("LEGS"))
            .andExpect(jsonPath("$.npc[4].item.icon").value("/images/equipment/jester-legs.webp"))
    }

    @Test
    fun `conversation script renders equipment panels and theft success card`() {
        val script = Path("src/main/resources/static/scripts/chat.js").readText()
        val styles = Path("src/main/resources/static/styles/sentinel.css").readText()

        assertContains(script, "loadEquipmentPanel")
        assertContains(script, "renderPlayerStatus")
        assertContains(script, "renderPlayerProgression")
        assertContains(script, "loadHeaderProgression")
        assertContains(script, "const profile = await getJson(\"/api/session/\" + sessionId + \"/profile\")")
        assertContains(script, "renderPlayerProgression(profile.progression, profile.goldCoins)")
        assertContains(script, "header-gold-balance")
        assertContains(script, "panel.dataset.goldCoins")
        assertContains(script, "renderPlayerProgression(equipment.playerProgression, equipment.goldCoins)")
        assertContains(script, "profile-gold-balance")
        assertContains(script, "header-attribute-points")
        assertFalse(script.contains("player-gold-balance"))
        assertContains(script, "increaseAttribute")
        assertContains(script, "increaseProfileAttribute")
        assertContains(script, "/player/attribute")
        assertContains(script, "profile-nav-alert")
        assertContains(script, "has-pending-attributes")
        assertContains(script, "data-profile-upgrade-attribute")
        assertContains(script, "profileEquipmentBonuses")
        assertContains(script, "profile-item-bonuses")
        assertContains(script, "profile-item-bonus is-\${bonus.key}")
        assertContains(script, "+\${bonus.value} \${bonus.shortLabel}")
        assertContains(script, "Sem bônus de atributo")
        assertContains(script, "profile-item-rarity")
        assertContains(script, "legendary: \"Lendário\"")
        assertContains(script, "updateProfileAttributeAlert(points)")
        assertContains(script, "if (response.playerProgression)")
        assertContains(script, "renderPlayerProgression(response.playerProgression)")
        assertFalse(script.contains("Number(response.encounter.experienceGained) > 0"))
        assertContains(script, "data-upgrade-attribute")
        assertContains(script, "attribute-upgrade-button")
        assertContains(script, "renderNpcStatus")
        assertContains(script, "showSpotlight")
        assertContains(script, "toggleSpotlight")
        assertContains(script, "clearSpotlight")
        assertContains(script, "renderEquipmentSpotlight")
        assertContains(script, "equipment-card-inspectable")
        assertContains(script, "Inspecionar e preparar saque")
        assertContains(script, "Inspecionar \${item.name}")
        assertFalse(script.contains("Vivo"))
        assertContains(script, "playerName")
        assertContains(script, "player-identity")
        assertContains(script, "life-bar-fill")
        assertContains(script, "status-list")
        assertContains(script, "Number(status.maxLife)")
        assertContains(script, "Number(profile.status.maxLife)")
        assertContains(script, "\${currentLife} / \${maxLife}")
        assertContains(script, "progression.unspentAttributePoints")
        assertContains(script, "timelineEndVolumeMultiplier: 1.15")
        assertContains(script, "raiseForTimelineEnd")
        assertContains(script, "appendTheftSuccessCard")
        assertContains(script, "rarity")
        assertContains(script, "equipmentIcon")
        assertContains(script, "has-icon")
        assertContains(script, "equipmentBonus")
        assertContains(script, "/steal")
        assertContains(styles, "height: calc(100vh - 18px)")
        assertContains(styles, "max-height: calc(100vh - 18px)")
        assertContains(styles, "overscroll-behavior: contain")
        assertContains(styles, "grid-template-columns: 62px minmax(0, 1fr)")
        assertContains(styles, ".equipment-spotlight")
        assertContains(styles, ".player-progression")
        assertContains(styles, ".header-gold-balance")
        assertContains(styles, ".header-gold-balance::before")
        assertContains(styles, "content: \"|\"")
        assertContains(styles, ".header-attribute-points")
        assertContains(styles, "grid-template-columns: auto auto minmax(76px, 1fr) auto auto auto")
        assertContains(styles, ".experience-track-fill")
        assertContains(styles, ".attribute-points")
        assertContains(styles, ".attribute-upgrade-button")
        assertContains(styles, ".profile-nav-button.has-pending-attributes")
        assertContains(styles, ".profile-nav-alert")
        assertContains(styles, ".profile-attribute-allocation")
        assertContains(styles, ".profile-attribute-upgrade")
        assertContains(styles, ".profile-item-bonuses")
        assertContains(styles, ".profile-item-bonus.is-attack")
        assertContains(styles, ".profile-item-bonus.is-defense")
        assertContains(styles, ".profile-item-bonus.is-agility")
        assertContains(styles, "--rarity-color")
        assertContains(styles, ".profile-item.rarity-legendary")
        assertContains(styles, "@keyframes profile-rarity-breathe")
        assertContains(styles, "clip-path: polygon(0 11px")
        assertContains(styles, "grid-template-columns: minmax(250px, 0.82fr) minmax(470px, 1.18fr) minmax(360px, 0.92fr)")
        assertContains(styles, "width: 26px;")
        assertContains(styles, "border: 1px solid rgba(214, 173, 98, 0.45);")
        assertContains(styles, ".equipment-spotlight-art img")
        assertContains(styles, ".equipment-card-inspectable.is-inspected")
        assertContains(styles, "inset 0 0 0 3px rgba(214, 173, 98")
        assertContains(styles, "cursor: zoom-in")
    }

    @Test
    fun `conversation avatar opens and closes npc detail card`() {
        val script = Path("src/main/resources/static/scripts/chat.js").readText()
        val styles = Path("src/main/resources/static/styles/sentinel.css").readText()

        assertContains(script, "NpcDetailCard")
        assertContains(script, "NpcDetailCard.init()")
        assertContains(script, "if (open) EquipmentView.clearSpotlight()")
        assertContains(script, "NpcDetailCard.close()")
        assertContains(script, "npc-detail-trigger")
        assertContains(script, "npc-detail-card")
        assertContains(script, "npc-detail-close")
        assertContains(script, "aria-expanded")
        assertContains(script, "aria-hidden")
        assertContains(script, "event.key === \"Escape\"")
        assertContains(script, "trigger.contains(event.target) || card.contains(event.target)")
        assertContains(styles, ".conversation-avatar-button")
        assertContains(styles, ".conversation-avatar-button[aria-expanded=\"true\"]")
        assertContains(styles, ".npc-detail-card")
        assertContains(styles, "position: fixed")
        assertContains(styles, "z-index: 90")
        assertContains(styles, "translate(-50%, -50%)")
        assertContains(styles, ".npc-detail-card::before")
        assertContains(styles, "backdrop-filter: blur(3px)")
        assertContains(styles, ".npc-detail-card.is-visible")
        assertContains(styles, ".npc-detail-portrait")
        assertContains(styles, ".npc-detail-close")
        assertContains(styles, ".npc-detail-stats")
    }

    @Test
    fun `equipment spotlight uses the same overlay family as npc detail card`() {
        val script = Path("src/main/resources/static/scripts/chat.js").readText()
        val styles = Path("src/main/resources/static/styles/sentinel.css").readText()

        assertContains(script, "equipment-spotlight-close")
        assertContains(script, "aria-hidden")
        assertContains(script, "role\", \"dialog\"")
        assertContains(script, "NpcDetailCard.close()")
        assertContains(script, "EquipmentView.clearSpotlight()")
        assertFalse(script.contains("EquipmentView.onClear"))
        assertContains(script, "event.key === \"Escape\"")
        assertContains(script, "equipment-card-inspectable")
        assertContains(styles, ".equipment-spotlight")
        assertContains(styles, "width: min(700px, calc(100vw - 32px))")
        assertContains(styles, "grid-template-columns: 220px minmax(0, 1fr)")
        assertContains(styles, "transform: translate(-50%, -50%) scale(1)")
        assertContains(styles, ".equipment-spotlight::before")
        assertContains(styles, ".equipment-spotlight-close")
        assertContains(styles, ".equipment-spotlight.rarity-uncommon")
        assertContains(styles, ".equipment-spotlight.rarity-rare")
        assertContains(styles, ".equipment-spotlight.rarity-epic")
        assertContains(styles, ".equipment-spotlight.rarity-legendary")
        assertFalse(styles.contains("right: clamp(18px, 2.5vw, 34px)"))
        assertFalse(styles.contains("bottom: clamp(18px, 2.5vw, 34px)"))
    }

    @Test
    fun `conversation script renders compact equipment slot labels`() {
        val script = Path("src/main/resources/static/scripts/chat.js").readText()

        assertContains(script, "slotLabel(slot)")
        assertFalse(script.contains("equipmentLabel(slot, item.category)"))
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
        assertContains(script, "slotLabel(summary.slot)")
        assertFalse(script.contains("<span>Item</span>"))
    }

    @Test
    fun `conversation script selects a single steal target through the interaction bar`() {
        val script = Path("src/main/resources/static/scripts/chat.js").readText()
        val styles = Path("src/main/resources/static/styles/sentinel.css").readText()

        assertContains(script, "selectedStealTarget")
        assertContains(script, "setStealTarget")
        assertContains(script, "clearStealTarget")
        assertContains(script, "interactWithNpcEquipment")
        assertContains(script, "if (mode === \"steal\")")
        assertContains(script, "Saquear item")
        assertContains(script, "is-steal-mode")
        assertContains(script, "selected-steal-target")
        assertContains(script, "Item marcado")
        assertContains(script, "selecione um item para saquear")
        assertContains(script, "sendStealAction(npcId, selectedStealTarget.slot, stealPrompt)")
        assertContains(script, "is-encounter-pending")
        assertContains(script, "const isMonster = shell.dataset.npcKind === \"MONSTER\"")
        assertContains(script, "await beginMonsterEncounter(npcId, unlockMonsterEncounter)")
        assertContains(script, "onResolved()")
        assertContains(script, "const unlockMonsterEncounter")
        assertContains(script, "const setEncounterPending")
        assertContains(script, "history?.messages?.length > 0")
        assertContains(script, "if (!encounterResolved)")
        assertContains(script, "setLoading(true)")
        assertContains(script, "O inimigo toma a iniciativa...")
        assertContains(script, "shell.classList.contains(\"is-encounter-pending\")")
        assertContains(styles, ".encounter-lock")
        assertFalse(script.contains("await sendStealAction(npcId, button.dataset.slot)"))
        assertFalse(script.contains("Selecionar para saque"))
        assertContains(script, "steal-target")
        assertContains(script, "attack-hint")
        assertContains(script, "stealTargetTitle")
        assertContains(script, "stealTargetCopy")
        assertContains(script, "stealTargetClose")
        assertContains(script, "attackHintClose")
        assertContains(script, "has-selection")
        assertContains(script, "attackHint.hidden")
        assertContains(script, "mode !== \"attack\"")
        assertContains(styles, ".action-mode-panel")
        assertContains(styles, ".attack-mode-panel")
        assertContains(styles, ".steal-mode-panel.has-selection")
        assertContains(styles, ".select-item-hint")
        assertContains(styles, "display: none !important")
    }

    @Test
    fun `conversation script confirms replacement and claims dead npc loot`() {
        val script = Path("src/main/resources/static/scripts/chat.js").readText()
        val styles = Path("src/main/resources/static/styles/sentinel.css").readText()

        assertContains(script, "confirmEquipmentReplacement")
        assertContains(script, "equipmentConfirmation")
        assertContains(script, "claimLoot")
        assertContains(script, "/loot")
        assertContains(script, "if (entry.broken)")
        assertContains(script, "/images/equipment/broken-item-scrap.png")
        assertContains(script, "Quebrado")
        assertContains(script, "Não pode ser saqueado")
        assertContains(script, "EquipmentView.latest?.npcDead")
        assertContains(script, "appendDeadNpcNotice")
        assertContains(script, "O NPC esta morto")
        assertContains(styles, ".npc-status-dead")
        assertContains(styles, ".npc-status-hidden")
        assertContains(styles, ".conversation-screen.is-npc-dead #talk-mode")
        assertContains(styles, ".loot-card::before")
        assertContains(styles, ".equipment-card.broken")
        assertContains(styles, ".equipment-card:not(.empty):not(.broken):hover")
        assertContains(styles, "--loot-rgb")
        assertContains(script, "Confirmar troca")
        assertContains(script, "será guardado no inventário")
        assertFalse(script.contains("Voce vai descartar"))
        assertContains(script, "await sendStealAction(npcId, slot, message, true)")
        assertContains(script, "await claimLootAction(npcId, slot, itemName, true)")
        assertContains(styles, ".equipment-confirm-overlay")
        assertContains(styles, ".equipment-confirm-card")
    }

    @Test
    fun `player inventory exposes inspection and atomic equipment swap interface`() {
        val script = Path("src/main/resources/static/scripts/chat.js").readText()
        val styles = Path("src/main/resources/static/styles/sentinel.css").readText()

        assertContains(script, "InventoryView")
        assertContains(script, "setupPlayerInventory")
        assertContains(script, "player-inventory-trigger")
        assertContains(script, "/inventory/equip")
        assertContains(script, "data-inventory-item")
        assertContains(script, "data-equip-inventory-item")
        assertContains(script, "Substituir \${escapeHtml(selectedCurrentItem.name)}")
        assertContains(script, "inventory-item-bonuses")
        assertContains(script, "consumeInventoryItem")
        assertContains(script, "data-consume-inventory-item")
        assertContains(script, "Consumir uma unidade")
        assertContains(script, "Vida completa")
        assertContains(script, "renderPlayerStatus(response.profile.status")
        assertContains(script, "renderPlayerProgression(response.profile.progression")
        assertContains(script, "Sua bolsa está vazia")
        assertContains(script, "Itens encontrados, comprados ou substituídos ficarão guardados aqui")
        assertContains(script, "Itens, provisões e equipamentos permanecem seguros durante a jornada")
        assertContains(script, "inventoryTrigger.disabled = pending")
        assertContains(styles, ".inventory-modal")
        assertContains(styles, ".inventory-shell")
        assertContains(styles, ".inventory-item.is-selected")
        assertContains(styles, ".inventory-detail")
        assertContains(styles, ".inventory-body.is-empty")
        assertContains(styles, ".sentry-tabs .inventory-nav-count")
        assertContains(styles, ".inventory-equip-button")
        assertContains(styles, ".inventory-consume-button")
        assertContains(styles, ".inventory-consumable-context")
        assertContains(styles, "@media (max-width: 560px)")
    }

    @Test
    fun `Capital Omnis exposes Perigous as a merchant`() {
        mockMvc.perform(get("/regions/capital-omnis"))
            .andExpect(status().isOk)
            .andExpect(content().string(org.hamcrest.Matchers.containsString("Perigous")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("npc-merchant-flag")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("Mercador")))

        mockMvc.perform(get("/conversation/perigous"))
            .andExpect(status().isOk)
            .andExpect(content().string(org.hamcrest.Matchers.containsString("data-npc-kind=\"MERCHANT\"")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("id=\"trade-mode\"")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("Negociar")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("id=\"trade-selector\"")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("NGC")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("trade-mode-mark")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("id=\"trade-buy-direction\"")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("id=\"trade-sell-direction\"")))
    }

    @Test
    fun `merchant equipment state exposes gold and pending proposal without leaking item prices`() {
        val sessionId = createSession()

        mockMvc.perform(get("/api/session/$sessionId/npc/perigous/equipment"))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.merchant").value(true))
            .andExpect(jsonPath("$.goldCoins").value(0))
            .andExpect(jsonPath("$.pendingTradeOffer").doesNotExist())
            .andExpect(jsonPath("$.npc[0].item.name").value("Gilded Merchant Dagger"))
            .andExpect(jsonPath("$.npc[0].item.goldValue").doesNotExist())
            .andExpect(jsonPath("$.merchantInventory.length()").value(8))
            .andExpect(jsonPath("$.merchantInventory[0].name").value("Fire Sword"))
            .andExpect(jsonPath("$.merchantInventory[0].attackBonus").value(5))
            .andExpect(jsonPath("$.merchantInventory[0].goldValue").doesNotExist())

        mockMvc.perform(get("/api/session/$sessionId/profile"))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.goldCoins").value(0))
    }

    @Test
    fun `merchant purchase offer reveals price but blocks confirmation without enough gold`() {
        val sessionId = createSession()

        mockMvc.perform(
            post("/api/session/$sessionId/npc/perigous/trade/purchase/offer")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"itemId":"fire_sword"}"""),
        )
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.trade.status").value("OFFERED"))
            .andExpect(jsonPath("$.trade.offer.direction").value("BUY_FROM_MERCHANT"))
            .andExpect(jsonPath("$.trade.offer.source").value("MERCHANT_INVENTORY"))
            .andExpect(jsonPath("$.trade.offer.goldValue").value(3200))
            .andExpect(jsonPath("$.trade.offer.canAfford").value(false))
            .andExpect(jsonPath("$.equipment.pendingTradeOffer.item.name").value("Fire Sword"))
            .andExpect(jsonPath("$.equipment.merchantInventory.length()").value(8))
    }

    @Test
    fun `merchant interaction uses an inline decision artifact`() {
        val script = Path("src/main/resources/static/scripts/chat.js").readText()
        val styles = Path("src/main/resources/static/styles/sentinel.css").readText()

        assertContains(script, "MerchantTradeView")
        assertContains(script, "/trade/offer")
        assertContains(script, "/trade/purchase/offer")
        assertContains(script, "/trade/accept")
        assertContains(script, "/trade/decline")
        assertContains(script, "Vender por \${formatNumber(offer.goldValue)} moedas")
        assertContains(script, "Comprar por \${formatNumber(offer.goldValue)} moedas")
        assertContains(script, "Recusar proposta")
        assertContains(script, "merchantInventory")
        assertContains(script, "merchant-stock-item")
        assertContains(script, "merchant-trade-offer")
        assertContains(script, "showMerchantOfferSpotlight")
        assertContains(script, "Mercadoria de Perigous")
        assertContains(script, "is-equipped-source")
        assertContains(script, "is-inventory-source")
        assertContains(script, "Peças equipadas estão marcadas")
        assertContains(script, "header-gold-balance")
        assertContains(styles, ".merchant-offer-card")
        assertContains(styles, ".trade-selector")
        assertContains(styles, ".trade-selector-identity")
        assertContains(styles, ".trade-selector .trade-mode-mark")
        assertContains(styles, ".trade-direction-toggle")
        assertContains(styles, ".trade-item-option.is-equipped-source")
        assertContains(styles, ".trade-item-option.is-inventory-source")
        assertContains(styles, ".trade-item-origin")
        assertContains(styles, ".merchant-stock-item")
        assertContains(styles, ".merchant-offer-stats")
        assertContains(styles, ".equipment-spotlight-stats")
        assertContains(styles, "--merchant-navy")
        assertContains(styles, "@media (prefers-reduced-motion: reduce)")
    }

    private fun createSession(
        payload: String = """{"name":"Ayla","attack":3,"defense":2,"agility":1,"wisdom":4}""",
        target: MockMvc = mockMvc,
    ): String {
        val body = target.perform(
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

    private fun controller(
        encounterRandom: EncounterRandom = releaseEncounterRandom(),
    ): ChatController {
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
        val adventurerRankingService = AdventurerRankingService(
            JsonAdventurerRankingRepository(Files.createTempDirectory("adventurer-rankings-").toString()),
        )
        val randomEncounterService = RandomEncounterService(
            repository = repository,
            rpgEngine = RpgEngine(FixedDiceRoller(1, 20)),
            equipmentCatalog = equipmentCatalog,
            random = encounterRandom,
        )

        return ChatController(
            characterCreationService = CharacterCreationService(npcCatalog),
            repository = repository,
            npcCatalog = npcCatalog,
            conversationEngine = conversationEngine,
            adventurerRankingService = adventurerRankingService,
            journeyCompletionService = JourneyCompletionService(equipmentCatalog, adventurerRankingService),
            equipmentCatalog = equipmentCatalog,
            randomEncounterService = randomEncounterService,
        )
    }

    private fun releaseEncounterRandom(): EncounterRandom =
        object : EncounterRandom {
            override fun nextDouble(): Double = 0.0

            override fun nextInt(from: Int, until: Int): Int =
                when (until - from) {
                    4 -> from + 2
                    3 -> from + 1
                    else -> until - 1
                }
        }

    private fun credit(sessionId: String, gold: Int) {
        val id = SessionId(sessionId)
        val session = repository.findById(id) ?: error("Session not found: $sessionId")
        repository.save(session.copy(goldCoins = GoldCoins(gold)))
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
