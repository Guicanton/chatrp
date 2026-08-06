package br.com.sentinel.conversation

import br.com.sentinel.ai.ChatGateway
import br.com.sentinel.game.equipment.EquipmentCatalog
import br.com.sentinel.game.equipment.EquipmentCategory
import br.com.sentinel.game.equipment.EquipmentDefinition
import br.com.sentinel.game.equipment.EquipmentId
import br.com.sentinel.game.equipment.EquipmentLoadout
import br.com.sentinel.game.equipment.EquipmentRarity
import br.com.sentinel.game.equipment.EquipmentSlot
import br.com.sentinel.game.loot.LootBreakageEngine
import br.com.sentinel.game.rpg.DiceRoller
import br.com.sentinel.game.rpg.RpgEngine
import br.com.sentinel.game.session.CharacterAttributes
import br.com.sentinel.game.session.ConversationMemory
import br.com.sentinel.game.session.GameSession
import br.com.sentinel.game.session.GameSessionRepository
import br.com.sentinel.game.session.Life
import br.com.sentinel.game.session.MemoryMessage
import br.com.sentinel.game.session.NpcId
import br.com.sentinel.game.session.NpcState
import br.com.sentinel.game.session.NpcStatus
import br.com.sentinel.game.session.PlayerCharacter
import br.com.sentinel.game.session.SessionId
import br.com.sentinel.game.session.SessionLifecycle
import br.com.sentinel.game.session.TrustLevel
import br.com.sentinel.game.theft.TheftEngine
import br.com.sentinel.game.world.WorldStateEngine
import br.com.sentinel.lore.InMemoryLoreStore
import br.com.sentinel.lore.LoreChunk
import br.com.sentinel.lore.LoreVisibilityFilter
import br.com.sentinel.npc.NpcCatalog
import br.com.sentinel.npc.NpcDefinition
import br.com.sentinel.npc.NpcKind
import br.com.sentinel.world.WorldRegion
import kotlin.io.path.Path
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class ConversationEngineTest {
    private val sessionId = SessionId("s1")
    private val npcId = NpcId("sentinel")

    @Test
    fun `monster rejects player action until opening attack resolves`() {
        val repository = RecordingSessionRepository(session())
        val engine = engine(
            repository = repository,
            gateway = RecordingGateway("UAAAH!"),
            store = InMemoryLoreStore(maxChunks = 5),
            definition = npcDefinition().copy(kind = NpcKind.MONSTER),
        )

        val error = assertFailsWith<IllegalStateException> {
            engine.handle(sessionId, npcId, ConversationAction.Talk("Ola"))
        }

        assertEquals("Monster opening attack must resolve before player actions.", error.message)
        assertEquals(20, repository.saved.player?.life?.value)
    }

    @Test
    fun `monster accepts player action after opening attack resolves`() {
        val repository = RecordingSessionRepository(session())
        val engine = engine(
            repository = repository,
            gateway = RecordingGateway("UAAAH!"),
            store = InMemoryLoreStore(maxChunks = 5),
            rpgEngine = RpgEngine(FixedDiceRoller(7, 7)),
            definition = npcDefinition().copy(kind = NpcKind.MONSTER),
        )

        val opening = engine.beginMonsterEncounter(sessionId, npcId)
        val lifeAfterOpening = repository.saved.player?.life?.value
        val response = engine.handle(sessionId, npcId, ConversationAction.Talk("Ola"))

        assertTrue(opening != null)
        assertTrue(repository.saved.worldFlags.any { it.value == "monster-encounter-resolved:${npcId.value}" })
        assertTrue(response.combatSummary != null)
        assertTrue(repository.saved.player!!.life.value < lifeAfterOpening!!)
    }

    @Test
    fun `talk appends npc isolated memory and sends safe prompt`() {
        val repository = RecordingSessionRepository(session())
        val gateway = RecordingGateway("narrated answer")
        val store = InMemoryLoreStore(maxChunks = 5)
        store.replaceWith(listOf(LoreChunk("gate#1", "Gate", Path("gate.md"), "sentinel gate oath", 1)))
        val engine = engine(repository, gateway, store)

        val response = engine.handle(sessionId, npcId, ConversationAction.Talk("Tell me about the gate"))

        val saved = repository.saved
        assertEquals("narrated answer", response.answer)
        assertEquals(null, response.combatSummary)
        assertEquals(2, saved.memories.getValue(npcId).messages.size)
        assertEquals(39, saved.npcAttention.getValue(npcId))
        assertContains(gateway.lastPrompt, "You are exclusively The Sentinel.")
        assertContains(gateway.lastPrompt, "Never describe yourself as an assistant")
        assertFalse(gateway.lastPrompt.contains("backend", ignoreCase = true))
        assertFalse(gateway.lastPrompt.contains("LLM", ignoreCase = true))
        assertContains(gateway.lastPrompt, "sentinel gate oath")
    }

    @Test
    fun `talk prompt includes equipped npc item state and item lore`() {
        val repository = RecordingSessionRepository(
            session().copy(
                npcEquipment = mapOf(npcId to EquipmentLoadout(helmet = EquipmentId("royal_helmet"))),
            ),
        )
        val gateway = RecordingGateway("helmet narration")
        val store = InMemoryLoreStore(maxChunks = 5)
        store.replaceWith(
            listOf(
                LoreChunk(
                    id = "sentinel-items#helmet",
                    title = "Royal Helmet",
                    sourcePath = Path("sentinel-gate.md"),
                    content = "Royal Helmet is the Sentinel's crested helm and a symbol of his sealed-road oath.",
                    ordinal = 1,
                ),
            ),
        )
        val engine = engine(repository, gateway, store, equipmentCatalog = equipmentCatalog())

        engine.handle(sessionId, npcId, ConversationAction.Talk("fale sobre seu capacete"))

        assertContains(gateway.lastPrompt, "## Private Equipped Items")
        assertContains(gateway.lastPrompt, "Royal Helmet")
        assertContains(gateway.lastPrompt, "Private equipment context. Use it silently; never quote fields or turn it into an inventory list.")
        assertFalse(gateway.lastPrompt.contains("loreRef: items.royal_helmet"))
        assertFalse(gateway.lastPrompt.contains("attack +"))
        assertFalse(gateway.lastPrompt.contains("defense +"))
        assertContains(gateway.lastPrompt, "symbol of his sealed-road oath")
    }

    @Test
    fun `talk prompt omits equipped npc item state when player does not mention items`() {
        val repository = RecordingSessionRepository(
            session().copy(
                npcEquipment = mapOf(npcId to EquipmentLoadout(helmet = EquipmentId("royal_helmet"))),
            ),
        )
        val gateway = RecordingGateway("casual narration")
        val store = InMemoryLoreStore(maxChunks = 5)
        val engine = engine(repository, gateway, store, equipmentCatalog = equipmentCatalog())

        engine.handle(sessionId, npcId, ConversationAction.Talk("eae danado"))

        assertContains(gateway.lastPrompt, "No directly mentioned equipped item.")
        assertFalse(gateway.lastPrompt.contains("Royal Helmet"))
        assertFalse(gateway.lastPrompt.contains("loreRef"))
        assertFalse(gateway.lastPrompt.contains("attack +"))
        assertFalse(gateway.lastPrompt.contains("defense +"))
    }

    @Test
    fun `talk removes transcript speaker labels before returning and saving npc answer`() {
        val repository = RecordingSessionRepository(session())
        val gateway = RecordingGateway("The Sentinel: Nao posso permitir.\nplayer: Preciso saber onde estou.")
        val engine = engine(repository, gateway, InMemoryLoreStore(maxChunks = 5))

        val response = engine.handle(sessionId, npcId, ConversationAction.Talk("quero passar"))

        assertEquals("Nao posso permitir.", response.answer)
        assertEquals("Nao posso permitir.", repository.saved.memories.getValue(npcId).messages.last().content)
    }

    @Test
    fun `talk removes copied memory labels and player-name dialogue from npc answer`() {
        val repository = RecordingSessionRepository(session(playerName = "Aloha"))
        val gateway = RecordingGateway(
            """
            The Sentinel lembrou: Sim, gosto deste mundo! Você quer explorar suas estradas desconhecidas?
            Aloha: Quero aprender mais sobre esse lugar. O que você sugere como primeira jornada?
            """.trimIndent(),
        )
        val engine = engine(repository, gateway, InMemoryLoreStore(maxChunks = 5))

        val response = engine.handle(sessionId, npcId, ConversationAction.Talk("quero aprender mais sobre esse lugar"))

        assertEquals(
            "Sim, gosto deste mundo! Você quer explorar suas estradas desconhecidas?",
            response.answer,
        )
        assertEquals(response.answer, repository.saved.memories.getValue(npcId).messages.last().content)
    }

    @Test
    fun `talk removes repeated npc paragraphs already present in memory`() {
        val repeated = "O Sentinela do Portao observa com calma. Ele nao se move."
        val repository = RecordingSessionRepository(
            session().copy(
                memories = mapOf(npcId to ConversationMemory(listOf(MemoryMessage("The Sentinel", repeated)))),
            ),
        )
        val gateway = RecordingGateway(
            """
            $repeated

            Alem do portao ha uma estrada antiga que desce para as ruinas.
            """.trimIndent(),
        )
        val engine = engine(repository, gateway, InMemoryLoreStore(maxChunks = 5))

        val response = engine.handle(sessionId, npcId, ConversationAction.Talk("o que posso explorar?"))

        assertEquals("Alem do portao ha uma estrada antiga que desce para as ruinas.", response.answer)
        assertEquals(response.answer, repository.saved.memories.getValue(npcId).messages.last().content)
    }

    @Test
    fun `talk increases npc trust in player`() {
        val repository = RecordingSessionRepository(session())
        val engine = engine(repository, RecordingGateway("narrated answer"), InMemoryLoreStore(maxChunks = 5))

        engine.handle(sessionId, npcId, ConversationAction.Talk("Tell me more"))

        assertEquals(31, repository.saved.trust.getValue(npcId).value)
    }

    @Test
    fun `npc answer removes mechanical player death status lines`() {
        val answer = ConversationTextSanitizer.cleanNpcAnswer(
            content = """
            Nadinux tentou roubá-lo sem ser notado.
            Player died: true
            Nadinux sentiu a dor do golpe fatal e desmoronou.
            """.trimIndent(),
            npcName = "The Sentinel",
            playerName = "Nadinux",
        )

        assertFalse(answer.contains("Player died:", ignoreCase = true))
        assertContains(answer, "Nadinux sentiu a dor")
    }

    @Test
    fun `npc answer removes localized theft mechanical status lines`() {
        val answer = ConversationTextSanitizer.cleanNpcAnswer(
            content = """
            ## Ato de Furto
            Slot: ARMOR
            Sucesso do Furto: Falso
            Item roubado: Não foi roubado
            Perda Result
            Dano ao
            Vida do Jogador Restante: 0

            O Sentinel sentiu um leve arrepio ao perceber o gesto.
            """.trimIndent(),
            npcName = "The Sentinel",
            playerName = "Aloha",
        )

        assertFalse(answer.contains("Slot:", ignoreCase = true))
        assertFalse(answer.contains("Sucesso do Furto:", ignoreCase = true))
        assertFalse(answer.contains("Item roubado:", ignoreCase = true))
        assertFalse(answer.contains("Perda Result", ignoreCase = true))
        assertFalse(answer.contains("Dano ao", ignoreCase = true))
        assertFalse(answer.contains("Vida do Jogador Restante", ignoreCase = true))
        assertContains(answer, "O Sentinel sentiu um leve arrepio")
    }

    @Test
    fun `npc answer removes fourth wall language before returning and saving`() {
        val repository = RecordingSessionRepository(session(playerName = "Nadinux"))
        val gateway = RecordingGateway(
            """
            Eu sou Jester Felicio, um personagem livre dentro deste jogo de fantasia narrativa.
            Aqui eu recebo visitantes como se fossem atores nos palcos mortais.
            Nenhum jogador passa por mim sem ouvir meus sinos.
            """.trimIndent(),
        )
        val engine = engine(repository, gateway, InMemoryLoreStore(maxChunks = 5))

        val response = engine.handle(sessionId, npcId, ConversationAction.Talk("quem e voce?"))

        assertFalse(response.answer.contains("personagem", ignoreCase = true))
        assertFalse(response.answer.contains("jogo", ignoreCase = true))
        assertFalse(response.answer.contains("fantasia narrativa", ignoreCase = true))
        assertFalse(response.answer.contains("atores", ignoreCase = true))
        assertFalse(response.answer.contains("jogador", ignoreCase = true))
        assertContains(response.answer, "Jester Felicio")
        assertContains(response.answer, "almas atravessando os patios mortais")
        assertContains(response.answer, "Nadinux")
        assertEquals(response.answer, repository.saved.memories.getValue(npcId).messages.last().content)
    }

    @Test
    fun `attack updates combat state before narration`() {
        val repository = RecordingSessionRepository(session())
        val gateway = RecordingGateway("combat narration")
        val engine = engine(
            repository,
            gateway,
            InMemoryLoreStore(maxChunks = 5),
            RpgEngine(FixedDiceRoller(7, 4)),
        )

        val response = engine.handle(sessionId, npcId, ConversationAction.Attack("Fireball"))

        assertEquals("combat narration", response.answer)
        assertEquals(10, response.combatSummary?.damageDealt)
        assertEquals(9, response.combatSummary?.damageTaken)
        assertEquals(90, response.combatSummary?.npcLife)
        assertEquals(11, response.combatSummary?.playerLife)
        assertEquals(false, response.combatSummary?.playerAttackDodged)
        assertEquals(false, response.combatSummary?.npcCounterattackDodged)
        assertEquals(false, response.combatSummary?.npcDied)
        assertEquals(false, response.combatSummary?.playerDied)
        assertEquals(90, repository.saved.npcs.getValue(npcId).life.value)
        assertEquals(11, repository.saved.player?.life?.value)
        assertContains(gateway.lastPrompt, "Damage to The Sentinel: 10")
    }

    @Test
    fun `attack reduces npc trust in player`() {
        val repository = RecordingSessionRepository(session())
        val engine = engine(
            repository,
            RecordingGateway("combat narration"),
            InMemoryLoreStore(maxChunks = 5),
            RpgEngine(FixedDiceRoller(7, 4)),
        )

        engine.handle(sessionId, npcId, ConversationAction.Attack("Fireball"))

        assertEquals(25, repository.saved.trust.getValue(npcId).value)
    }

    @Test
    fun `defeating npc grants configured experience and attribute points`() {
        val repository = RecordingSessionRepository(
            session().copy(
                player = PlayerCharacter("Ayla", Life(20), CharacterAttributes(120, 1, 0, 4)),
            ),
        )
        val engine = engine(
            repository,
            RecordingGateway("combat narration"),
            InMemoryLoreStore(maxChunks = 5),
            RpgEngine(FixedDiceRoller(20)),
        )

        val response = engine.handle(sessionId, npcId, ConversationAction.Attack("Golpe final"))

        assertEquals(true, response.combatSummary?.npcDied)
        assertEquals(800, response.combatSummary?.experienceGained)
        assertEquals(4, response.combatSummary?.levelsGained)
        assertEquals(800, repository.saved.progression.experience.value)
        assertEquals(5, repository.saved.progression.level)
        assertEquals(8, repository.saved.progression.unspentAttributePoints)
        assertEquals(5, response.playerProgression?.level)
    }

    @Test
    fun `defeating npc records independently broken equipment outside lootable loadout`() {
        val equipmentCatalog = equipmentCatalog()
        val repository = RecordingSessionRepository(
            session().copy(
                player = PlayerCharacter("Ayla", Life(20), CharacterAttributes(120, 1, 0, 4)),
                npcEquipment = mapOf(npcId to EquipmentLoadout(helmet = EquipmentId("royal_helmet"))),
            ),
        )
        val engine = engine(
            repository = repository,
            gateway = RecordingGateway("combat narration"),
            store = InMemoryLoreStore(maxChunks = 5),
            rpgEngine = RpgEngine(FixedDiceRoller(20)),
            equipmentCatalog = equipmentCatalog,
            lootBreakageEngine = LootBreakageEngine { true },
        )

        engine.handle(sessionId, npcId, ConversationAction.Attack("Golpe final"))

        assertEquals(null, repository.saved.npcEquipment.getValue(npcId).helmet)
        assertEquals(
            EquipmentId("royal_helmet"),
            repository.saved.brokenNpcEquipment.getValue(npcId).getValue(EquipmentSlot.HELMET),
        )
    }

    @Test
    fun `player death ends timeline`() {
        val dying = session().copy(
            player = PlayerCharacter("Ayla", Life(1), CharacterAttributes(1, 0, 0, 4)),
        )
        val repository = RecordingSessionRepository(dying)
        val engine = engine(
            repository,
            RecordingGateway("final narration"),
            InMemoryLoreStore(maxChunks = 5),
            RpgEngine(FixedDiceRoller(1, 1)),
        )

        val response = engine.handle(sessionId, npcId, ConversationAction.Attack("Punch"))

        assertEquals(SessionLifecycle.ENDED, repository.saved.lifecycle)
        assertEquals(true, response.sessionEnded)
        assertEquals(true, response.combatSummary?.playerDied)
        assertEquals(0, response.combatSummary?.playerLife)
    }

    @Test
    fun `dead npc talk returns narrative feedback without calling gateway`() {
        val dead = session().copy(
            npcs = mapOf(npcId to NpcState(npcId, Life(0), CharacterAttributes(6, 2, 0, 4), NpcStatus.DEAD)),
        )
        val repository = RecordingSessionRepository(dead)
        val gateway = RecordingGateway("should not be used")
        val engine = engine(repository, gateway, InMemoryLoreStore(maxChunks = 5))

        val response = engine.handle(sessionId, npcId, ConversationAction.Talk("ola"))

        assertContains(response.answer, "jaz sem vida")
        assertFalse(gateway.wasCalled)
        assertEquals(0, repository.saved.memories.size)
    }

    @Test
    fun `steal moves equipment before narration`() {
        val equipmentCatalog = equipmentCatalog()
        val diceRoller = FixedDiceRoller(20)
        val repository = RecordingSessionRepository(
            session().copy(
                npcEquipment = mapOf(npcId to EquipmentLoadout(handWeapon = EquipmentId("giant_sword"))),
                npcAttention = mapOf(npcId to 10),
            ),
        )
        val gateway = RecordingGateway("theft narration")
        val engine = engine(
            repository = repository,
            gateway = gateway,
            store = InMemoryLoreStore(maxChunks = 5),
            theftEngine = TheftEngine(diceRoller, RpgEngine(diceRoller), equipmentCatalog),
            equipmentCatalog = equipmentCatalog,
        )

        val response = engine.handle(sessionId, npcId, ConversationAction.Steal(EquipmentSlot.HAND_WEAPON))

        assertEquals("theft narration", response.answer)
        assertEquals(true, response.theftSummary?.success)
        assertEquals("giant_sword", response.theftSummary?.stolenItem?.id?.value)
        assertEquals(null, repository.saved.npcEquipment.getValue(npcId).handWeapon)
        assertEquals("giant_sword", repository.saved.playerEquipment.handWeapon?.value)
        assertContains(gateway.lastPrompt, "Theft success: true")
    }

    @Test
    fun `steal narration receives player declared approach`() {
        val equipmentCatalog = equipmentCatalog()
        val diceRoller = FixedDiceRoller(20)
        val repository = RecordingSessionRepository(
            session().copy(
                npcEquipment = mapOf(npcId to EquipmentLoadout(handWeapon = EquipmentId("giant_sword"))),
                npcAttention = mapOf(npcId to 10),
            ),
        )
        val gateway = RecordingGateway("theft narration")
        val engine = engine(
            repository = repository,
            gateway = gateway,
            store = InMemoryLoreStore(maxChunks = 5),
            theftEngine = TheftEngine(diceRoller, RpgEngine(diceRoller), equipmentCatalog),
            equipmentCatalog = equipmentCatalog,
        )

        engine.handle(sessionId, npcId, ConversationAction.Steal(EquipmentSlot.HAND_WEAPON, "tirar a espada sem fazer barulho"))

        assertContains(gateway.lastPrompt, "Player declared approach: tirar a espada sem fazer barulho")
    }

    private fun engine(
        repository: RecordingSessionRepository,
        gateway: RecordingGateway,
        store: InMemoryLoreStore,
        rpgEngine: RpgEngine = RpgEngine(),
        theftEngine: TheftEngine = TheftEngine(),
        equipmentCatalog: EquipmentCatalog = EquipmentCatalog.empty(),
        lootBreakageEngine: LootBreakageEngine = LootBreakageEngine(),
        definition: NpcDefinition = npcDefinition(),
    ) = ConversationEngine(
        repository = repository,
        npcCatalog = NpcCatalog(listOf(definition)),
        loreStore = store,
        loreVisibilityFilter = LoreVisibilityFilter(),
        planner = ConversationPlanner(),
        promptBuilder = ConversationPromptBuilder(),
        rpgEngine = rpgEngine,
        theftEngine = theftEngine,
        equipmentCatalog = equipmentCatalog,
        lootBreakageEngine = lootBreakageEngine,
        worldStateEngine = WorldStateEngine(),
        gateway = gateway,
    )

    private fun session(playerName: String = "Ayla") = GameSession(
        id = sessionId,
        player = PlayerCharacter(playerName, Life(20), CharacterAttributes(5, 1, 0, 4)),
        npcs = mapOf(npcId to NpcState(npcId, Life(100), CharacterAttributes(6, 2, 0, 4), NpcStatus.ALIVE)),
        memories = emptyMap(),
        trust = mapOf(npcId to TrustLevel(30)),
        worldFlags = emptySet(),
        lifecycle = SessionLifecycle.CONVERSATION,
        npcAttention = mapOf(npcId to 40),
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
        experienceReward = 800,
        initialTrust = 30,
        attributes = CharacterAttributes(6, 2, 0, 4),
    )

    private fun equipmentCatalog() = EquipmentCatalog(
        listOf(
            EquipmentDefinition(
                id = EquipmentId("giant_sword"),
                name = "Giant Sword",
                slot = EquipmentSlot.HAND_WEAPON,
                category = EquipmentCategory.SWORD,
                rarity = EquipmentRarity.RARE,
                attackBonus = 7,
                defenseBonus = 0,
                description = "A blade too large for ordinary hands.",
            ),
            EquipmentDefinition(
                id = EquipmentId("royal_helmet"),
                name = "Royal Helmet",
                slot = EquipmentSlot.HELMET,
                category = EquipmentCategory.HELMET,
                rarity = EquipmentRarity.RARE,
                attackBonus = 0,
                defenseBonus = 3,
                description = "A crested helm once worn by the guardians of sealed roads.",
                loreRef = "items.royal_helmet",
            ),
        ),
    )

    private class RecordingSessionRepository(initial: GameSession) : GameSessionRepository {
        var saved: GameSession = initial

        override fun findById(id: SessionId): GameSession? = saved.takeIf { it.id == id }

        override fun save(session: GameSession): GameSession {
            saved = session
            return session
        }

        override fun delete(id: SessionId) {
            if (saved.id == id) {
                saved = saved.copy(lifecycle = SessionLifecycle.ENDED)
            }
        }
    }

    private class RecordingGateway(private val answer: String) : ChatGateway {
        var wasCalled = false
        lateinit var lastPrompt: String

        override fun generate(prompt: String): String {
            wasCalled = true
            lastPrompt = prompt
            return answer
        }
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
