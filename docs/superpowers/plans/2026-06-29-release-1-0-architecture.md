# Release 1.0 Architecture Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Build the Release 1.0 foundation: session-based RPG gameplay, deterministic combat, content-driven NPCs, build-time lore indexing, and the three required screens.

**Architecture:** Introduce `GameSession` as the runtime aggregate, then route all gameplay through small engines: `RpgEngine`, `WorldStateEngine`, and `ConversationEngine`. Keep infrastructure replaceable through repository and catalog boundaries while preserving the current Spring Boot, Kotlin, LangChain4j, and lightweight server-rendered UI approach.

**Tech Stack:** Kotlin 2.4, Spring Boot 4.1, Gradle Kotlin DSL, LangChain4j Ollama, Caffeine, Jackson Kotlin, kotlinx-html, JUnit 5.

---

## File Structure

Create or modify these files during implementation:

- Modify: `build.gradle.kts` to add Caffeine and connect the build-time lore index task.
- Create: `src/main/kotlin/br/com/sentinel/game/session/SessionModels.kt` for ids, session lifecycle, player, attributes, trust, world flags, and memories.
- Create: `src/main/kotlin/br/com/sentinel/game/session/CharacterCreationService.kt` for character/session creation validation.
- Create: `src/main/kotlin/br/com/sentinel/game/session/GameSessionRepository.kt` for repository boundary.
- Create: `src/main/kotlin/br/com/sentinel/game/session/CaffeineGameSessionRepository.kt` for in-memory session storage.
- Create: `src/main/kotlin/br/com/sentinel/game/world/WorldStateEngine.kt` for lifecycle, NPC selection, memory, trust, and session reset.
- Create: `src/main/kotlin/br/com/sentinel/game/rpg/RpgModels.kt` for attack and combat result models.
- Create: `src/main/kotlin/br/com/sentinel/game/rpg/RpgEngine.kt` for combat rules.
- Create: `src/main/kotlin/br/com/sentinel/npc/NpcModels.kt` for content-defined NPC definitions.
- Create: `src/main/kotlin/br/com/sentinel/npc/NpcCatalog.kt` for NPC lookup.
- Modify: `src/main/kotlin/br/com/sentinel/lore/LoreModels.kt` to add metadata-rich chunks.
- Create: `src/main/kotlin/br/com/sentinel/lore/FrontMatterParser.kt` for simple Markdown front matter parsing.
- Create: `src/main/kotlin/br/com/sentinel/lore/GeneratedLoreIndex.kt` for runtime index loading from resources.
- Modify: `src/main/kotlin/br/com/sentinel/lore/LoreChunker.kt` to chunk metadata-bearing documents.
- Create: `src/main/kotlin/br/com/sentinel/lore/LoreVisibilityFilter.kt` for NPC/trust/death filtering.
- Create: `src/main/kotlin/br/com/sentinel/lore/LoreIndexGenerator.kt` for build-time index generation.
- Modify: `src/main/kotlin/br/com/sentinel/lore/InMemoryLoreStore.kt` to read generated chunks and retrieve with metadata.
- Create: `src/main/kotlin/br/com/sentinel/conversation/ConversationModels.kt` for talk and attack commands.
- Create: `src/main/kotlin/br/com/sentinel/conversation/ConversationPlanner.kt` for deterministic `TALK` and `ATTACK` intent.
- Create: `src/main/kotlin/br/com/sentinel/conversation/ConversationPromptBuilder.kt` for NPC, memory, lore, wisdom, and combat prompts.
- Create: `src/main/kotlin/br/com/sentinel/conversation/ConversationEngine.kt` for orchestration around LLM narrative.
- Modify: `src/main/kotlin/br/com/sentinel/web/ChatController.kt` into a Release 1.0 web controller, or replace with focused controllers if the file becomes too large.
- Create: `src/main/kotlin/br/com/sentinel/web/CharacterCreationPage.kt`.
- Create: `src/main/kotlin/br/com/sentinel/web/NpcSelectionPage.kt`.
- Create: `src/main/kotlin/br/com/sentinel/web/ConversationPage.kt`.
- Modify: `src/main/resources/static/scripts/chat.js` into screen-specific interaction code or replace with `session.js`.
- Modify: `src/main/resources/static/styles/sentinel.css` for the three screens.
- Create: `src/main/resources/static/images/world-map.png` from the provided NPC selection image.
- Modify: `lore/*.md` to add metadata/front matter and at least one NPC definition.
- Modify: `README.md` to describe Release 1.0 behavior.
- Add tests under `src/test/kotlin/br/com/sentinel/game`, `src/test/kotlin/br/com/sentinel/npc`, `src/test/kotlin/br/com/sentinel/lore`, and `src/test/kotlin/br/com/sentinel/conversation`.

## Task 1: Add Core Session Models And Character Creation

**Files:**
- Create: `src/main/kotlin/br/com/sentinel/game/session/SessionModels.kt`
- Create: `src/main/kotlin/br/com/sentinel/game/session/CharacterCreationService.kt`
- Test: `src/test/kotlin/br/com/sentinel/game/session/CharacterCreationServiceTest.kt`

- [ ] **Step 1: Write failing character creation tests**

```kotlin
package br.com.sentinel.game.session

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class CharacterCreationServiceTest {
    private val service = CharacterCreationService()

    @Test
    fun `creates session character with exactly ten points and twenty life`() {
        val session = service.createSession(
            CharacterCreationRequest(
                name = "Ayla",
                attack = 3,
                defense = 2,
                agility = 1,
                wisdom = 4,
            ),
        )

        assertEquals(SessionLifecycle.NPC_SELECTION, session.lifecycle)
        assertEquals("Ayla", session.player?.name)
        assertEquals(20, session.player?.life?.value)
        assertEquals(10, session.player?.attributes?.total)
    }

    @Test
    fun `rejects attribute total different from ten`() {
        val error = assertFailsWith<IllegalArgumentException> {
            service.createSession(
                CharacterCreationRequest("Ayla", attack = 1, defense = 1, agility = 1, wisdom = 1),
            )
        }

        assertEquals("Character attributes must use exactly 10 points.", error.message)
    }

    @Test
    fun `rejects attributes outside zero to twenty`() {
        val error = assertFailsWith<IllegalArgumentException> {
            service.createSession(
                CharacterCreationRequest("Ayla", attack = 21, defense = 0, agility = 0, wisdom = -11),
            )
        }

        assertEquals("Character attributes must be between 0 and 20.", error.message)
    }
}
```

- [ ] **Step 2: Run the failing tests**

Run: `.\gradlew.bat test --tests br.com.sentinel.game.session.CharacterCreationServiceTest`

Expected: FAIL because `CharacterCreationService`, `CharacterCreationRequest`, and session models do not exist.

- [ ] **Step 3: Implement minimal session models and character creation**

```kotlin
package br.com.sentinel.game.session

import java.util.UUID

@JvmInline
value class SessionId(val value: String)

@JvmInline
value class NpcId(val value: String)

@JvmInline
value class Life(val value: Int)

@JvmInline
value class TrustLevel(val value: Int)

@JvmInline
value class WorldFlag(val value: String)

enum class SessionLifecycle {
    CHARACTER_CREATION,
    NPC_SELECTION,
    CONVERSATION,
    ENDED,
}

data class CharacterAttributes(
    val attack: Int,
    val defense: Int,
    val agility: Int,
    val wisdom: Int,
) {
    val total: Int = attack + defense + agility + wisdom
}

data class PlayerCharacter(
    val name: String,
    val life: Life,
    val attributes: CharacterAttributes,
)

enum class NpcStatus {
    ALIVE,
    DEAD,
}

data class NpcState(
    val id: NpcId,
    val life: Life,
    val attributes: CharacterAttributes,
    val status: NpcStatus,
)

data class ConversationMemory(
    val messages: List<MemoryMessage> = emptyList(),
)

data class MemoryMessage(
    val speaker: String,
    val content: String,
)

data class GameSession(
    val id: SessionId,
    val player: PlayerCharacter?,
    val npcs: Map<NpcId, NpcState>,
    val memories: Map<NpcId, ConversationMemory>,
    val trust: Map<NpcId, TrustLevel>,
    val worldFlags: Set<WorldFlag>,
    val lifecycle: SessionLifecycle,
)

data class CharacterCreationRequest(
    val name: String,
    val attack: Int,
    val defense: Int,
    val agility: Int,
    val wisdom: Int,
)

class CharacterCreationService {
    fun createSession(request: CharacterCreationRequest): GameSession {
        val name = request.name.trim()
        require(name.isNotBlank()) { "Character name cannot be blank." }

        val attributes = CharacterAttributes(
            attack = request.attack,
            defense = request.defense,
            agility = request.agility,
            wisdom = request.wisdom,
        )

        require(listOf(attributes.attack, attributes.defense, attributes.agility, attributes.wisdom).all { it in 0..20 }) {
            "Character attributes must be between 0 and 20."
        }
        require(attributes.total == 10) { "Character attributes must use exactly 10 points." }

        return GameSession(
            id = SessionId(UUID.randomUUID().toString()),
            player = PlayerCharacter(name = name, life = Life(20), attributes = attributes),
            npcs = emptyMap(),
            memories = emptyMap(),
            trust = emptyMap(),
            worldFlags = emptySet(),
            lifecycle = SessionLifecycle.NPC_SELECTION,
        )
    }
}
```

- [ ] **Step 4: Run tests and commit**

Run: `.\gradlew.bat test --tests br.com.sentinel.game.session.CharacterCreationServiceTest`

Expected: PASS.

Commit:

```bash
git add src/main/kotlin/br/com/sentinel/game/session src/test/kotlin/br/com/sentinel/game/session
git commit -m "feat: add game session character creation"
```

## Task 2: Add Deterministic RPG Engine

**Files:**
- Create: `src/main/kotlin/br/com/sentinel/game/rpg/RpgModels.kt`
- Create: `src/main/kotlin/br/com/sentinel/game/rpg/RpgEngine.kt`
- Test: `src/test/kotlin/br/com/sentinel/game/rpg/RpgEngineTest.kt`

- [ ] **Step 1: Write failing combat tests**

```kotlin
package br.com.sentinel.game.rpg

import br.com.sentinel.game.session.CharacterAttributes
import br.com.sentinel.game.session.Life
import br.com.sentinel.game.session.NpcId
import br.com.sentinel.game.session.NpcState
import br.com.sentinel.game.session.NpcStatus
import br.com.sentinel.game.session.PlayerCharacter
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class RpgEngineTest {
    private val engine = RpgEngine()

    @Test
    fun `damage is attack minus defense with zero minimum`() {
        val result = engine.resolveAttack(
            attacker = attributes(attack = 4, defense = 0, agility = 0, wisdom = 20),
            defender = attributes(attack = 0, defense = 9, agility = 0, wisdom = 0),
            defenderLife = Life(100),
        )

        assertEquals(0, result.damage)
        assertEquals(100, result.remainingLife.value)
        assertFalse(result.dodged)
    }

    @Test
    fun `defender dodges when agility is greater than incoming attack`() {
        val result = engine.resolveAttack(
            attacker = attributes(attack = 3, defense = 0, agility = 0, wisdom = 0),
            defender = attributes(attack = 0, defense = 0, agility = 4, wisdom = 0),
            defenderLife = Life(100),
        )

        assertTrue(result.dodged)
        assertEquals(0, result.damage)
        assertEquals(100, result.remainingLife.value)
    }

    @Test
    fun `surviving npc counterattacks automatically`() {
        val player = PlayerCharacter("Ayla", Life(20), attributes(attack = 5, defense = 1, agility = 0, wisdom = 4))
        val npc = npc(life = 100, attributes = attributes(attack = 6, defense = 2, agility = 0, wisdom = 0))

        val result = engine.playerAttacks(player, npc, "Sword slash")

        assertEquals(3, result.playerAttack.damage)
        assertEquals(97, result.updatedNpc.life.value)
        assertEquals(5, result.npcCounterattack?.damage)
        assertEquals(15, result.updatedPlayer.life.value)
        assertFalse(result.npcDied)
        assertFalse(result.playerDied)
    }

    @Test
    fun `dead npc does not counterattack`() {
        val player = PlayerCharacter("Ayla", Life(20), attributes(attack = 120, defense = 0, agility = 0, wisdom = 4))
        val npc = npc(life = 100, attributes = attributes(attack = 6, defense = 0, agility = 0, wisdom = 0))

        val result = engine.playerAttacks(player, npc, "Fireball")

        assertTrue(result.npcDied)
        assertEquals(NpcStatus.DEAD, result.updatedNpc.status)
        assertNull(result.npcCounterattack)
    }

    @Test
    fun `player death is reported after counterattack`() {
        val player = PlayerCharacter("Ayla", Life(4), attributes(attack = 1, defense = 0, agility = 0, wisdom = 20))
        val npc = npc(life = 100, attributes = attributes(attack = 10, defense = 0, agility = 0, wisdom = 0))

        val result = engine.playerAttacks(player, npc, "Punch")

        assertTrue(result.playerDied)
        assertEquals(0, result.updatedPlayer.life.value)
    }

    private fun attributes(attack: Int, defense: Int, agility: Int, wisdom: Int) =
        CharacterAttributes(attack, defense, agility, wisdom)

    private fun npc(life: Int, attributes: CharacterAttributes) =
        NpcState(NpcId("sentinel"), Life(life), attributes, NpcStatus.ALIVE)
}
```

- [ ] **Step 2: Run the failing combat tests**

Run: `.\gradlew.bat test --tests br.com.sentinel.game.rpg.RpgEngineTest`

Expected: FAIL because `RpgEngine` and result models do not exist.

- [ ] **Step 3: Implement RPG models and engine**

```kotlin
package br.com.sentinel.game.rpg

import br.com.sentinel.game.session.Life
import br.com.sentinel.game.session.NpcState
import br.com.sentinel.game.session.NpcStatus
import br.com.sentinel.game.session.PlayerCharacter

data class AttackResult(
    val flavor: String?,
    val dodged: Boolean,
    val damage: Int,
    val remainingLife: Life,
)

data class CombatResult(
    val playerAttack: AttackResult,
    val npcCounterattack: AttackResult?,
    val updatedPlayer: PlayerCharacter,
    val updatedNpc: NpcState,
    val npcDied: Boolean,
    val playerDied: Boolean,
)
```

```kotlin
package br.com.sentinel.game.rpg

import br.com.sentinel.game.session.CharacterAttributes
import br.com.sentinel.game.session.Life
import br.com.sentinel.game.session.NpcState
import br.com.sentinel.game.session.NpcStatus
import br.com.sentinel.game.session.PlayerCharacter

class RpgEngine {
    fun resolveAttack(
        attacker: CharacterAttributes,
        defender: CharacterAttributes,
        defenderLife: Life,
        flavor: String? = null,
    ): AttackResult {
        val dodged = defender.agility > attacker.attack
        val damage = if (dodged) 0 else (attacker.attack - defender.defense).coerceAtLeast(0)
        val remainingLife = Life((defenderLife.value - damage).coerceAtLeast(0))

        return AttackResult(
            flavor = flavor?.trim()?.ifBlank { null },
            dodged = dodged,
            damage = damage,
            remainingLife = remainingLife,
        )
    }

    fun playerAttacks(player: PlayerCharacter, npc: NpcState, flavor: String): CombatResult {
        require(npc.status == NpcStatus.ALIVE) { "Dead NPCs cannot be attacked." }

        val playerAttack = resolveAttack(
            attacker = player.attributes,
            defender = npc.attributes,
            defenderLife = npc.life,
            flavor = flavor,
        )

        val npcAfterAttack = npc.copy(
            life = playerAttack.remainingLife,
            status = if (playerAttack.remainingLife.value <= 0) NpcStatus.DEAD else NpcStatus.ALIVE,
        )

        if (npcAfterAttack.status == NpcStatus.DEAD) {
            return CombatResult(
                playerAttack = playerAttack,
                npcCounterattack = null,
                updatedPlayer = player,
                updatedNpc = npcAfterAttack,
                npcDied = true,
                playerDied = false,
            )
        }

        val counterattack = resolveAttack(
            attacker = npc.attributes,
            defender = player.attributes,
            defenderLife = player.life,
        )
        val updatedPlayer = player.copy(life = counterattack.remainingLife)

        return CombatResult(
            playerAttack = playerAttack,
            npcCounterattack = counterattack,
            updatedPlayer = updatedPlayer,
            updatedNpc = npcAfterAttack,
            npcDied = false,
            playerDied = updatedPlayer.life.value <= 0,
        )
    }
}
```

- [ ] **Step 4: Run tests and commit**

Run: `.\gradlew.bat test --tests br.com.sentinel.game.rpg.RpgEngineTest`

Expected: PASS.

Commit:

```bash
git add src/main/kotlin/br/com/sentinel/game/rpg src/test/kotlin/br/com/sentinel/game/rpg
git commit -m "feat: add deterministic rpg engine"
```

## Task 3: Add Session Repository And World State Engine

**Files:**
- Modify: `build.gradle.kts`
- Create: `src/main/kotlin/br/com/sentinel/game/session/GameSessionRepository.kt`
- Create: `src/main/kotlin/br/com/sentinel/game/session/CaffeineGameSessionRepository.kt`
- Create: `src/main/kotlin/br/com/sentinel/game/world/WorldStateEngine.kt`
- Test: `src/test/kotlin/br/com/sentinel/game/world/WorldStateEngineTest.kt`
- Test: `src/test/kotlin/br/com/sentinel/game/session/CaffeineGameSessionRepositoryTest.kt`

- [ ] **Step 1: Add failing tests for repository and world state**

```kotlin
package br.com.sentinel.game.world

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
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class WorldStateEngineTest {
    private val engine = WorldStateEngine()
    private val npcId = NpcId("sentinel")

    @Test
    fun `selects alive npc and moves session to conversation`() {
        val selected = engine.selectNpc(session(), npcId)

        assertEquals(SessionLifecycle.CONVERSATION, selected.lifecycle)
    }

    @Test
    fun `rejects conversation with dead npc`() {
        val dead = session().copy(
            npcs = mapOf(npcId to npc().copy(status = NpcStatus.DEAD, life = Life(0))),
        )

        val error = assertFailsWith<IllegalStateException> {
            engine.selectNpc(dead, npcId)
        }

        assertEquals("Dead NPCs cannot be selected for conversation.", error.message)
    }

    @Test
    fun `stores memory only for selected npc`() {
        val otherNpc = NpcId("oracle")
        val updated = engine.appendMemory(
            session(),
            npcId,
            MemoryMessage(speaker = "player", content = "Hello"),
        )

        assertEquals(1, updated.memories.getValue(npcId).messages.size)
        assertEquals(null, updated.memories[otherNpc])
    }

    @Test
    fun `trust is clamped between zero and one hundred`() {
        val high = engine.changeTrust(session(), npcId, 200)
        val low = engine.changeTrust(high, npcId, -300)

        assertEquals(100, high.trust.getValue(npcId).value)
        assertEquals(0, low.trust.getValue(npcId).value)
    }

    private fun session() = GameSession(
        id = SessionId("s1"),
        player = PlayerCharacter("Ayla", Life(20), CharacterAttributes(3, 2, 1, 4)),
        npcs = mapOf(npcId to npc()),
        memories = emptyMap(),
        trust = mapOf(npcId to TrustLevel(30)),
        worldFlags = emptySet(),
        lifecycle = SessionLifecycle.NPC_SELECTION,
    )

    private fun npc() = NpcState(npcId, Life(100), CharacterAttributes(5, 1, 0, 0), NpcStatus.ALIVE)
}
```

- [ ] **Step 2: Add Caffeine dependency and repository test**

Add to `build.gradle.kts` dependencies:

```kotlin
implementation("com.github.ben-manes.caffeine:caffeine:3.2.3")
```

Create `CaffeineGameSessionRepositoryTest`:

```kotlin
package br.com.sentinel.game.session

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class CaffeineGameSessionRepositoryTest {
    @Test
    fun `saves finds and deletes sessions`() {
        val repository = CaffeineGameSessionRepository()
        val session = GameSession(
            id = SessionId("s1"),
            player = null,
            npcs = emptyMap(),
            memories = emptyMap(),
            trust = emptyMap(),
            worldFlags = emptySet(),
            lifecycle = SessionLifecycle.CHARACTER_CREATION,
        )

        repository.save(session)

        assertEquals(session, repository.findById(SessionId("s1")))
        repository.delete(SessionId("s1"))
        assertNull(repository.findById(SessionId("s1")))
    }
}
```

- [ ] **Step 3: Run failing tests**

Run: `.\gradlew.bat test --tests br.com.sentinel.game.world.WorldStateEngineTest --tests br.com.sentinel.game.session.CaffeineGameSessionRepositoryTest`

Expected: FAIL because repository and world engine do not exist.

- [ ] **Step 4: Implement repository and world state engine**

```kotlin
package br.com.sentinel.game.session

interface GameSessionRepository {
    fun findById(id: SessionId): GameSession?
    fun save(session: GameSession): GameSession
    fun delete(id: SessionId)
}
```

```kotlin
package br.com.sentinel.game.session

import com.github.benmanes.caffeine.cache.Caffeine
import org.springframework.stereotype.Repository
import java.time.Duration

@Repository
class CaffeineGameSessionRepository : GameSessionRepository {
    private val cache = Caffeine.newBuilder()
        .expireAfterAccess(Duration.ofHours(6))
        .maximumSize(1_000)
        .build<SessionId, GameSession>()

    override fun findById(id: SessionId): GameSession? = cache.getIfPresent(id)

    override fun save(session: GameSession): GameSession {
        cache.put(session.id, session)
        return session
    }

    override fun delete(id: SessionId) {
        cache.invalidate(id)
    }
}
```

```kotlin
package br.com.sentinel.game.world

import br.com.sentinel.game.session.GameSession
import br.com.sentinel.game.session.MemoryMessage
import br.com.sentinel.game.session.NpcId
import br.com.sentinel.game.session.NpcStatus
import br.com.sentinel.game.session.SessionLifecycle
import br.com.sentinel.game.session.TrustLevel
import br.com.sentinel.game.session.ConversationMemory

class WorldStateEngine {
    fun selectNpc(session: GameSession, npcId: NpcId): GameSession {
        require(session.player != null) { "A player character is required before selecting an NPC." }
        val npc = session.npcs[npcId] ?: error("Unknown NPC: ${npcId.value}.")
        check(npc.status == NpcStatus.ALIVE) { "Dead NPCs cannot be selected for conversation." }

        return session.copy(lifecycle = SessionLifecycle.CONVERSATION)
    }

    fun appendMemory(session: GameSession, npcId: NpcId, message: MemoryMessage): GameSession {
        val current = session.memories[npcId] ?: ConversationMemory()
        val trimmed = (current.messages + message).takeLast(20)
        return session.copy(memories = session.memories + (npcId to current.copy(messages = trimmed)))
    }

    fun changeTrust(session: GameSession, npcId: NpcId, delta: Int): GameSession {
        val current = session.trust[npcId]?.value ?: 0
        return session.copy(trust = session.trust + (npcId to TrustLevel((current + delta).coerceIn(0, 100))))
    }

    fun endTimeline(session: GameSession): GameSession =
        session.copy(lifecycle = SessionLifecycle.ENDED)
}
```

- [ ] **Step 5: Run tests and commit**

Run: `.\gradlew.bat test --tests br.com.sentinel.game.world.WorldStateEngineTest --tests br.com.sentinel.game.session.CaffeineGameSessionRepositoryTest`

Expected: PASS.

Commit:

```bash
git add build.gradle.kts src/main/kotlin/br/com/sentinel/game/session src/main/kotlin/br/com/sentinel/game/world src/test/kotlin/br/com/sentinel/game
git commit -m "feat: add session storage and world state"
```

## Task 4: Add Content-Driven NPC Catalog

**Files:**
- Create: `src/main/kotlin/br/com/sentinel/npc/NpcModels.kt`
- Create: `src/main/kotlin/br/com/sentinel/npc/NpcCatalog.kt`
- Modify: `src/main/kotlin/br/com/sentinel/game/session/CharacterCreationService.kt`
- Test: `src/test/kotlin/br/com/sentinel/npc/NpcCatalogTest.kt`
- Test: update `src/test/kotlin/br/com/sentinel/game/session/CharacterCreationServiceTest.kt`

- [ ] **Step 1: Write failing NPC catalog tests**

```kotlin
package br.com.sentinel.npc

import br.com.sentinel.game.session.CharacterAttributes
import br.com.sentinel.game.session.NpcId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class NpcCatalogTest {
    @Test
    fun `finds npc by content id`() {
        val catalog = NpcCatalog(listOf(sentinel()))

        assertEquals("The Sentinel", catalog.find(NpcId("sentinel")).name)
    }

    @Test
    fun `rejects duplicate npc ids`() {
        val error = assertFailsWith<IllegalArgumentException> {
            NpcCatalog(listOf(sentinel(), sentinel()))
        }

        assertEquals("NPC ids must be unique.", error.message)
    }

    private fun sentinel() = NpcDefinition(
        id = NpcId("sentinel"),
        name = "The Sentinel",
        portrait = "/images/npcs/sentinel.png",
        location = "gate",
        initialTrust = 30,
        attributes = CharacterAttributes(attack = 5, defense = 1, agility = 0, wisdom = 4),
    )
}
```

- [ ] **Step 2: Run failing catalog tests**

Run: `.\gradlew.bat test --tests br.com.sentinel.npc.NpcCatalogTest`

Expected: FAIL because NPC classes do not exist.

- [ ] **Step 3: Implement NPC models and catalog**

```kotlin
package br.com.sentinel.npc

import br.com.sentinel.game.session.CharacterAttributes
import br.com.sentinel.game.session.NpcId

data class NpcDefinition(
    val id: NpcId,
    val name: String,
    val portrait: String,
    val location: String,
    val initialTrust: Int,
    val attributes: CharacterAttributes,
)
```

```kotlin
package br.com.sentinel.npc

import br.com.sentinel.game.session.NpcId
import org.springframework.stereotype.Component

@Component
class NpcCatalog(
    definitions: List<NpcDefinition> = listOf(
        NpcDefinition(
            id = NpcId("sentinel"),
            name = "The Sentinel",
            portrait = "/images/npcs/sentinel.png",
            location = "gate",
            initialTrust = 30,
            attributes = br.com.sentinel.game.session.CharacterAttributes(5, 1, 0, 4),
        ),
    ),
) {
    private val byId = definitions.associateBy { it.id }

    init {
        require(byId.size == definitions.size) { "NPC ids must be unique." }
    }

    fun all(): List<NpcDefinition> = byId.values.sortedBy { it.name }

    fun find(id: NpcId): NpcDefinition =
        byId[id] ?: error("Unknown NPC: ${id.value}.")
}
```

- [ ] **Step 4: Initialize session NPC state from catalog**

Change `CharacterCreationService` constructor to accept `NpcCatalog` and build initial NPC state:

```kotlin
class CharacterCreationService(
    private val npcCatalog: NpcCatalog = NpcCatalog(),
) {
    fun createSession(request: CharacterCreationRequest): GameSession {
        // keep existing validation
        val npcs = npcCatalog.all().associate { definition ->
            definition.id to NpcState(
                id = definition.id,
                life = Life(100),
                attributes = definition.attributes,
                status = NpcStatus.ALIVE,
            )
        }
        val trust = npcCatalog.all().associate { definition ->
            definition.id to TrustLevel(definition.initialTrust.coerceIn(0, 100))
        }

        return GameSession(
            id = SessionId(UUID.randomUUID().toString()),
            player = PlayerCharacter(name = name, life = Life(20), attributes = attributes),
            npcs = npcs,
            memories = emptyMap(),
            trust = trust,
            worldFlags = emptySet(),
            lifecycle = SessionLifecycle.NPC_SELECTION,
        )
    }
}
```

Update the creation test to assert:

```kotlin
assertEquals(100, session.npcs.getValue(NpcId("sentinel")).life.value)
assertEquals(30, session.trust.getValue(NpcId("sentinel")).value)
```

- [ ] **Step 5: Run tests and commit**

Run: `.\gradlew.bat test --tests br.com.sentinel.npc.NpcCatalogTest --tests br.com.sentinel.game.session.CharacterCreationServiceTest`

Expected: PASS.

Commit:

```bash
git add src/main/kotlin/br/com/sentinel/npc src/main/kotlin/br/com/sentinel/game/session src/test/kotlin/br/com/sentinel/npc src/test/kotlin/br/com/sentinel/game/session
git commit -m "feat: add content driven npc catalog"
```

## Task 5: Convert Lore To Metadata And Build-Time Index

**Files:**
- Modify: `build.gradle.kts`
- Modify: `src/main/kotlin/br/com/sentinel/lore/LoreModels.kt`
- Create: `src/main/kotlin/br/com/sentinel/lore/FrontMatterParser.kt`
- Create: `src/main/kotlin/br/com/sentinel/lore/LoreIndexGenerator.kt`
- Create: `src/main/kotlin/br/com/sentinel/lore/GeneratedLoreIndex.kt`
- Modify: `src/main/kotlin/br/com/sentinel/lore/LoreFileReader.kt`
- Modify: `src/main/kotlin/br/com/sentinel/lore/LoreChunker.kt`
- Modify: `lore/sentinel-gate.md`
- Test: `src/test/kotlin/br/com/sentinel/lore/FrontMatterParserTest.kt`
- Test: `src/test/kotlin/br/com/sentinel/lore/GeneratedLoreIndexTest.kt`

- [ ] **Step 1: Write failing front matter parser tests**

```kotlin
package br.com.sentinel.lore

import kotlin.test.Test
import kotlin.test.assertEquals

class FrontMatterParserTest {
    @Test
    fun `parses metadata and body`() {
        val parsed = FrontMatterParser().parse(
            """
            ---
            type: lore
            id: sentinel-oath
            title: The Sentinel Oath
            npcId: sentinel
            visibility: public
            minTrust: 10
            tags:
              - gate
              - oath
            ---
            # Oath

            The oath text.
            """.trimIndent(),
        )

        assertEquals("lore", parsed.metadata.type)
        assertEquals("sentinel-oath", parsed.metadata.id)
        assertEquals("sentinel", parsed.metadata.npcId)
        assertEquals(10, parsed.metadata.minTrust)
        assertEquals(listOf("gate", "oath"), parsed.metadata.tags)
        assertEquals("# Oath\n\nThe oath text.", parsed.body)
    }
}
```

- [ ] **Step 2: Run failing parser test**

Run: `.\gradlew.bat test --tests br.com.sentinel.lore.FrontMatterParserTest`

Expected: FAIL because `FrontMatterParser` and metadata models do not exist.

- [ ] **Step 3: Implement metadata models and parser**

```kotlin
data class LoreMetadata(
    val type: String,
    val id: String,
    val title: String,
    val npcId: String?,
    val visibility: String,
    val minTrust: Int,
    val tags: List<String>,
)

data class ParsedLoreDocument(
    val metadata: LoreMetadata,
    val body: String,
)
```

```kotlin
package br.com.sentinel.lore

class FrontMatterParser {
    fun parse(text: String): ParsedLoreDocument {
        val normalized = text.replace("\r\n", "\n").trim()
        require(normalized.startsWith("---\n")) { "Lore document must start with front matter." }

        val end = normalized.indexOf("\n---", startIndex = 4)
        require(end > 0) { "Lore document front matter must be closed." }

        val metadataText = normalized.substring(4, end).trim()
        val body = normalized.substring(end + 4).trim()
        val lines = metadataText.lines()
        val values = mutableMapOf<String, String>()
        val tags = mutableListOf<String>()
        var readingTags = false

        for (line in lines) {
            val trimmed = line.trim()
            if (trimmed == "tags:") {
                readingTags = true
                continue
            }
            if (readingTags && trimmed.startsWith("- ")) {
                tags += trimmed.removePrefix("- ").trim()
                continue
            }
            readingTags = false
            val parts = trimmed.split(":", limit = 2)
            if (parts.size == 2) {
                values[parts[0].trim()] = parts[1].trim()
            }
        }

        return ParsedLoreDocument(
            metadata = LoreMetadata(
                type = values.getValue("type"),
                id = values.getValue("id"),
                title = values.getValue("title"),
                npcId = values["npcId"]?.ifBlank { null },
                visibility = values["visibility"] ?: "public",
                minTrust = values["minTrust"]?.toInt() ?: 0,
                tags = tags,
            ),
            body = body,
        )
    }
}
```

- [ ] **Step 4: Wire Gradle build-time index task**

Use a simple JavaExec task that runs `LoreIndexGenerator` from the compiled classes:

```kotlin
tasks.register<JavaExec>("indexLore") {
    dependsOn("classes")
    classpath = sourceSets["main"].runtimeClasspath
    mainClass.set("br.com.sentinel.lore.LoreIndexGeneratorKt")
    args("lore", layout.buildDirectory.file("generated-resources/lore/generated/lore-index.json").get().asFile.absolutePath)
}

sourceSets {
    main {
        resources {
            srcDir(layout.buildDirectory.dir("generated-resources/lore"))
        }
    }
}

tasks.named("processResources") {
    dependsOn("indexLore")
}
```

- [ ] **Step 5: Implement generator and runtime loader**

`LoreIndexGenerator` should read Markdown files, parse front matter, chunk body, and write JSON using Jackson. `GeneratedLoreIndex` should load `generated/lore-index.json` from the classpath and expose chunks.

Core generator entry point:

```kotlin
package br.com.sentinel.lore

import com.fasterxml.jackson.module.kotlin.jacksonObjectMapper
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.createDirectories
import kotlin.io.path.extension
import kotlin.io.path.isRegularFile
import kotlin.io.path.readText
import kotlin.io.path.writeText

fun main(args: Array<String>) {
    val input = Path.of(args.getOrElse(0) { "lore" })
    val output = Path.of(args.getOrElse(1) { "build/generated-resources/lore/generated/lore-index.json" })
    val parser = FrontMatterParser()
    val chunker = LoreChunker()

    val chunks = Files.walk(input).use { paths ->
        paths
            .filter { it.isRegularFile() && it.extension.lowercase() == "md" }
            .sorted()
            .flatMap { path ->
                val parsed = parser.parse(path.readText())
                chunker.chunk(
                    LoreDocument(
                        title = parsed.metadata.title,
                        path = input.relativize(path),
                        content = parsed.body.normalizedWhitespace(),
                        metadata = parsed.metadata,
                    ),
                ).stream()
            }
            .toList()
    }

    output.parent.createDirectories()
    output.writeText(jacksonObjectMapper().writeValueAsString(chunks))
}
```

- [ ] **Step 6: Add front matter to lore files**

At minimum, update `lore/sentinel-gate.md`:

```md
---
type: npc
id: sentinel
title: O Sentinela do Portao
npcId: sentinel
visibility: public
minTrust: 0
tags:
  - gate
  - sentinel
---
```

Keep the existing body below the front matter.

- [ ] **Step 7: Run tests, build, and commit**

Run: `.\gradlew.bat test`

Expected: PASS.

Run: `.\gradlew.bat processResources`

Expected: PASS and `build/generated-resources/lore/generated/lore-index.json` exists.

Commit:

```bash
git add build.gradle.kts lore src/main/kotlin/br/com/sentinel/lore src/test/kotlin/br/com/sentinel/lore
git commit -m "feat: generate lore index at build time"
```

## Task 6: Add Lore Visibility Filtering

**Files:**
- Create: `src/main/kotlin/br/com/sentinel/lore/LoreVisibilityFilter.kt`
- Modify: `src/main/kotlin/br/com/sentinel/lore/InMemoryLoreStore.kt`
- Test: `src/test/kotlin/br/com/sentinel/lore/LoreVisibilityFilterTest.kt`

- [ ] **Step 1: Write failing visibility tests**

```kotlin
package br.com.sentinel.lore

import br.com.sentinel.game.session.CharacterAttributes
import br.com.sentinel.game.session.GameSession
import br.com.sentinel.game.session.Life
import br.com.sentinel.game.session.NpcId
import br.com.sentinel.game.session.NpcState
import br.com.sentinel.game.session.NpcStatus
import br.com.sentinel.game.session.PlayerCharacter
import br.com.sentinel.game.session.SessionId
import br.com.sentinel.game.session.SessionLifecycle
import br.com.sentinel.game.session.TrustLevel
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class LoreVisibilityFilterTest {
    private val filter = LoreVisibilityFilter()
    private val npcId = NpcId("sentinel")

    @Test
    fun `allows public lore when trust is high enough`() {
        assertTrue(filter.isVisible(chunk(minTrust = 30), session(trust = 30), npcId))
    }

    @Test
    fun `hides trust gated lore when trust is too low`() {
        assertFalse(filter.isVisible(chunk(minTrust = 80), session(trust = 30), npcId))
    }

    @Test
    fun `dead npc reveals no lore`() {
        assertFalse(filter.isVisible(chunk(minTrust = 0), session(trust = 100, status = NpcStatus.DEAD), npcId))
    }

    private fun chunk(minTrust: Int) = LoreChunk(
        id = "sentinel#1",
        title = "Sentinel",
        sourcePath = kotlin.io.path.Path("sentinel.md"),
        content = "gate oath",
        ordinal = 1,
        metadata = LoreMetadata("lore", "sentinel-oath", "Sentinel", "sentinel", "public", minTrust, listOf("gate")),
    )

    private fun session(trust: Int, status: NpcStatus = NpcStatus.ALIVE) = GameSession(
        id = SessionId("s1"),
        player = PlayerCharacter("Ayla", Life(20), CharacterAttributes(3, 2, 1, 4)),
        npcs = mapOf(npcId to NpcState(npcId, Life(100), CharacterAttributes(5, 1, 0, 0), status)),
        memories = emptyMap(),
        trust = mapOf(npcId to TrustLevel(trust)),
        worldFlags = emptySet(),
        lifecycle = SessionLifecycle.CONVERSATION,
    )
}
```

- [ ] **Step 2: Implement visibility filter**

```kotlin
package br.com.sentinel.lore

import br.com.sentinel.game.session.GameSession
import br.com.sentinel.game.session.NpcId
import br.com.sentinel.game.session.NpcStatus

class LoreVisibilityFilter {
    fun isVisible(chunk: LoreChunk, session: GameSession, npcId: NpcId): Boolean {
        val npc = session.npcs[npcId] ?: return false
        if (npc.status == NpcStatus.DEAD) return false

        val metadataNpcId = chunk.metadata.npcId
        if (metadataNpcId != null && metadataNpcId != npcId.value) return false

        val trust = session.trust[npcId]?.value ?: 0
        return trust >= chunk.metadata.minTrust
    }
}
```

- [ ] **Step 3: Run tests and commit**

Run: `.\gradlew.bat test --tests br.com.sentinel.lore.LoreVisibilityFilterTest`

Expected: PASS.

Commit:

```bash
git add src/main/kotlin/br/com/sentinel/lore src/test/kotlin/br/com/sentinel/lore
git commit -m "feat: filter lore by npc state and trust"
```

## Task 7: Add Conversation Engine

**Files:**
- Create: `src/main/kotlin/br/com/sentinel/conversation/ConversationModels.kt`
- Create: `src/main/kotlin/br/com/sentinel/conversation/ConversationPlanner.kt`
- Create: `src/main/kotlin/br/com/sentinel/conversation/ConversationPromptBuilder.kt`
- Create: `src/main/kotlin/br/com/sentinel/conversation/ConversationEngine.kt`
- Test: `src/test/kotlin/br/com/sentinel/conversation/ConversationEngineTest.kt`
- Test: `src/test/kotlin/br/com/sentinel/conversation/ConversationPromptBuilderTest.kt`

- [ ] **Step 1: Write failing planner and prompt tests**

```kotlin
package br.com.sentinel.conversation

import kotlin.test.Test
import kotlin.test.assertEquals

class ConversationPlannerTest {
    private val planner = ConversationPlanner()

    @Test
    fun `normal talk command maps to talk intent`() {
        assertEquals(PlayerIntent.TALK, planner.plan(ConversationAction.Talk("Hello")).intent)
    }

    @Test
    fun `attack command maps to attack intent`() {
        assertEquals(PlayerIntent.ATTACK, planner.plan(ConversationAction.Attack("Fireball")).intent)
    }
}
```

- [ ] **Step 2: Implement conversation models and planner**

```kotlin
package br.com.sentinel.conversation

sealed class ConversationAction {
    data class Talk(val message: String) : ConversationAction()
    data class Attack(val flavor: String) : ConversationAction()
}

enum class PlayerIntent {
    TALK,
    ATTACK,
}

data class ConversationPlan(
    val intent: PlayerIntent,
    val text: String,
)
```

```kotlin
package br.com.sentinel.conversation

class ConversationPlanner {
    fun plan(action: ConversationAction): ConversationPlan =
        when (action) {
            is ConversationAction.Talk -> ConversationPlan(PlayerIntent.TALK, action.message.trim())
            is ConversationAction.Attack -> ConversationPlan(PlayerIntent.ATTACK, action.flavor.trim())
        }
}
```

- [ ] **Step 3: Write conversation engine tests**

Use a recording `ChatGateway`, fake session, one NPC, fake lore store, and assert:

```kotlin
assertEquals(2, updatedSession.memories.getValue(npcId).messages.size)
assertContains(gateway.lastPrompt, "The backend already decided mechanics.")
assertContains(response.answer, "narrated answer")
```

- [ ] **Step 4: Implement prompt builder and engine**

`ConversationEngine` should:

1. Load the session.
2. Reject missing session, missing player, unknown NPC, and dead NPC.
3. For `TALK`, retrieve visible lore, build prompt, call gateway, append player and NPC memory.
4. For `ATTACK`, call `RpgEngine`, update player/NPC state, end timeline if player died, build combat prompt, call gateway, append memory.
5. Save the updated session.

Prompt builder must include this exact rule:

```text
The backend already decided mechanics. Narrate the outcome, but do not recalculate damage, death, trust, or state.
```

- [ ] **Step 5: Run tests and commit**

Run: `.\gradlew.bat test --tests br.com.sentinel.conversation.*`

Expected: PASS.

Commit:

```bash
git add src/main/kotlin/br/com/sentinel/conversation src/test/kotlin/br/com/sentinel/conversation
git commit -m "feat: add session aware conversation engine"
```

## Task 8: Replace Prototype API With Release 1.0 Routes

**Files:**
- Modify: `src/main/kotlin/br/com/sentinel/web/ChatController.kt`
- Create: `src/main/kotlin/br/com/sentinel/web/WebModels.kt`
- Test: `src/test/kotlin/br/com/sentinel/web/ReleaseRoutesTest.kt`

- [ ] **Step 1: Write route tests**

Use Spring MVC test support to assert:

```kotlin
mockMvc.post("/api/session") {
    contentType = MediaType.APPLICATION_JSON
    content = """{"name":"Ayla","attack":3,"defense":2,"agility":1,"wisdom":4}"""
}.andExpect {
    status { isOk() }
    jsonPath("$.sessionId") { exists() }
}
```

Also assert `/api/lore/reindex` returns 404 after removal.

- [ ] **Step 2: Implement request and response models**

```kotlin
package br.com.sentinel.web

data class CreateSessionRequest(
    val name: String,
    val attack: Int,
    val defense: Int,
    val agility: Int,
    val wisdom: Int,
)

data class CreateSessionResponse(
    val sessionId: String,
)

data class ConversationRequest(
    val message: String,
)

data class AttackRequest(
    val flavor: String,
)

data class ConversationResponse(
    val answer: String,
    val sessionEnded: Boolean,
)
```

- [ ] **Step 3: Implement routes**

Keep routes player-facing:

```text
GET  /
POST /api/session
GET  /npcs
GET  /conversation/{npcId}
POST /api/session/{sessionId}/npc/{npcId}/talk
POST /api/session/{sessionId}/npc/{npcId}/attack
```

Remove:

```text
POST /api/lore/reindex
```

- [ ] **Step 4: Run tests and commit**

Run: `.\gradlew.bat test --tests br.com.sentinel.web.ReleaseRoutesTest`

Expected: PASS.

Commit:

```bash
git add src/main/kotlin/br/com/sentinel/web src/test/kotlin/br/com/sentinel/web
git commit -m "feat: add release 1 routes"
```

## Task 9: Build The Three Screens

**Files:**
- Create: `src/main/kotlin/br/com/sentinel/web/CharacterCreationPage.kt`
- Create: `src/main/kotlin/br/com/sentinel/web/NpcSelectionPage.kt`
- Create: `src/main/kotlin/br/com/sentinel/web/ConversationPage.kt`
- Modify: `src/main/resources/static/scripts/chat.js`
- Modify: `src/main/resources/static/styles/sentinel.css`
- Create: `src/main/resources/static/images/world-map.png`

- [ ] **Step 1: Create character creation page**

The page should render:

- Character name input.
- Four numeric inputs for attack, defense, agility, wisdom.
- Remaining point display.
- Submit button disabled unless total equals 10.

Use this form id and fields so JavaScript can bind predictably:

```html
<form id="character-form">
  <input id="character-name" name="name" />
  <input id="attack" name="attack" type="number" min="0" max="20" />
  <input id="defense" name="defense" type="number" min="0" max="20" />
  <input id="agility" name="agility" type="number" min="0" max="20" />
  <input id="wisdom" name="wisdom" type="number" min="0" max="20" />
  <button id="start-session" type="submit">Begin</button>
</form>
```

- [ ] **Step 2: Create NPC selection page**

Use the provided map image at:

```text
src/main/resources/static/images/world-map.png
```

Render a softly blurred map background and NPC cards from `NpcCatalog`. Cards should link to `/conversation/{npcId}`.

- [ ] **Step 3: Create conversation page**

Render:

- NPC name.
- Conversation transcript.
- Talk input.
- Attack flavor input or attack action.
- Back-to-hub link.

Do not render chunks, source counts, RAG status, files, or diagnostics.

- [ ] **Step 4: Update JavaScript**

Implement:

- Character form point counting and session creation.
- Store returned `sessionId` in `sessionStorage`.
- NPC card navigation.
- Talk submit.
- Attack submit.
- Markdown rendering with italic, bold, headings, blockquotes, lists, and code.

- [ ] **Step 5: Update CSS**

Use the AGENTS visual rules:

- Modern RPG atmosphere.
- Warm gold, amber, light brown, charcoal, black, white.
- Subtle map/manuscript/rune references.
- No highly saturated colors.
- Calm animations.
- Mobile and desktop responsive layout.

- [ ] **Step 6: Run app smoke test and commit**

Run: `.\gradlew.bat test`

Expected: PASS.

Run: `.\gradlew.bat bootRun`

Expected: app starts and `/` shows character creation.

Commit:

```bash
git add src/main/kotlin/br/com/sentinel/web src/main/resources/static
git commit -m "feat: add release 1 user interface"
```

## Task 10: Update Documentation And Remove Prototype Concepts

**Files:**
- Modify: `README.md`
- Modify or delete: `src/main/kotlin/br/com/sentinel/chat/SentinelChatService.kt`
- Modify or delete: `src/main/kotlin/br/com/sentinel/chat/SentinelPromptBuilder.kt`
- Modify or keep only if reused: `src/main/kotlin/br/com/sentinel/chat/ChatModels.kt`
- Update or remove obsolete tests under `src/test/kotlin/br/com/sentinel/chat`

- [ ] **Step 1: Remove runtime reindex language from README**

Replace prototype text with:

```md
## Release 1.0 Flow

The application has three screens:

1. Character Creation
2. NPC Selection
3. Conversation

Lore is indexed during the Gradle build. At runtime, the app loads the generated lore index from application resources.
```

- [ ] **Step 2: Remove obsolete chat service code**

Move useful prompt behavior into `conversation/ConversationPromptBuilder`. Delete or stop using global `SentinelChatService.history`.

- [ ] **Step 3: Update tests**

Remove tests that expect:

- Global chat history.
- Runtime reindexing.
- `/api/lore/reindex`.
- UI exposure of chunks or source counts.

Keep tests that still validate prompt safety and lore relevance after adapting them to `ConversationPromptBuilder`.

- [ ] **Step 4: Run full verification and commit**

Run: `.\gradlew.bat test`

Expected: PASS.

Commit:

```bash
git add README.md src/main/kotlin/br/com/sentinel src/test/kotlin/br/com/sentinel
git commit -m "chore: remove prototype chat concepts"
```

## Task 11: Final Release 1.0 Verification

**Files:**
- No planned source edits unless verification reveals a defect.

- [ ] **Step 1: Run full test suite**

Run: `.\gradlew.bat test`

Expected: PASS.

- [ ] **Step 2: Run build-time lore index task**

Run: `.\gradlew.bat processResources`

Expected: PASS and generated lore index is created under `build/generated-resources/lore/generated/lore-index.json`.

- [ ] **Step 3: Run application smoke test**

Run: `.\gradlew.bat bootRun`

Expected: app starts on port 8080.

Manual browser checks:

- `/` shows character creation.
- Valid 10-point character creation enters NPC selection.
- NPC selection shows the map-based hub and NPC cards.
- Selecting a live NPC opens conversation.
- Talking returns narrative Markdown without diagnostics.
- Attacking returns narrative Markdown based on backend combat result.
- Dead NPC cannot be selected for normal conversation.
- Player death sends the timeline back to character creation.

- [ ] **Step 4: Check git status**

Run: `git status --short`

Expected: no unexpected changes.

- [ ] **Step 5: Commit any verification fixes**

If verification required fixes:

```bash
git add <changed-files>
git commit -m "fix: complete release 1 verification"
```

If no fixes were needed, do not create an empty commit.

## Self-Review

Spec coverage:

- `GameSession` root aggregate is covered in Tasks 1, 3, and 4.
- RPG combat rules are covered in Task 2.
- World state, trust, lifecycle, and memory are covered in Task 3.
- Caffeine session storage is covered in Task 3.
- Content-driven NPCs are covered in Task 4.
- Build-time RAG is covered in Task 5.
- Lore visibility by NPC/trust/death is covered in Task 6.
- Conversation planner, prompt building, and LLM narration boundary are covered in Task 7.
- Release 1.0 routes are covered in Task 8.
- The three screens and map-based hub are covered in Task 9.
- Prototype cleanup and docs are covered in Task 10.
- Final verification is covered in Task 11.

Completeness scan:

- The plan contains no unresolved blanks or deferred decisions.
- Implementation notes are concrete enough to execute task-by-task.

Type consistency:

- Shared types use `SessionId`, `NpcId`, `Life`, `TrustLevel`, `CharacterAttributes`, `GameSession`, `NpcState`, and `ConversationMemory` consistently across tasks.
- Combat output uses `CombatResult` and `AttackResult`.
- Conversation commands use `ConversationAction`, `PlayerIntent`, and `ConversationPlan`.
