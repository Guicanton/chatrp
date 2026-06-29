# Release 1.0 Architecture Design

## Goal

Release 1.0 turns the current prototype into a small, stable RPG conversation engine.

The application must support a complete gameplay path:

1. The player creates a session character.
2. The player selects an NPC from a map-based hub.
3. The player talks to that NPC.
4. The player may attack that NPC.
5. Backend rules update the session state.
6. The LLM narrates the outcome without owning the rules.

The project remains intentionally small. The goal is not to build a full RPG engine. The goal is to create a clean foundation where Kotlin owns deterministic gameplay, Markdown owns world content, and the LLM owns narration.

## Source Of Truth

`AGENTS.md` is the source of truth for Release 1.0.

If code, prompts, tests, UI behavior, or this design conflict with `AGENTS.md`, `AGENTS.md` wins.

The implementation should preserve these principles:

- Simplicity before flexibility.
- Business rules stay in backend services.
- The LLM never modifies game state.
- Runtime state belongs to a `GameSession`.
- NPCs and lore are content, not Kotlin-specific branches.
- Technical internals never appear in player-facing screens.

## Scope

Release 1.0 includes:

- One player session timeline at a time per browser session.
- Character creation with name and four attributes.
- A map-based NPC selection hub.
- Conversation with selected NPCs.
- Isolated conversation memory per NPC inside the current session.
- Deterministic combat through an RPG engine.
- NPC death inside the current session.
- Player death resets the whole session timeline.
- Markdown-driven lore with build-time indexing.
- Runtime lore loading from the generated index only.
- Unit tests for gameplay rules and state mutations.

Release 1.0 does not include:

- PostgreSQL.
- Multi-user authentication.
- Saved progress across app restarts.
- Full quest systems.
- Inventory.
- NPC-specific Kotlin business logic.
- Runtime lore indexing or reindex buttons.
- Developer diagnostics in the UI.

## Current Prototype Baseline

The current project is a useful prototype, but it does not yet match Release 1.0 boundaries.

Current behavior:

- `/chat` is the only screen.
- `SentinelChatService` owns a global in-memory chat history.
- `LoreIndexService` indexes lore during application startup.
- The UI exposes source and chunk counts.
- The UI exposes a manual reindex action.
- The conversation prompt is tied to a single sentinel persona.

Release 1.0 should keep the useful parts:

- Simple Kotlin/Spring Boot project shape.
- Existing LangChain4j Ollama gateway boundary.
- Existing lexical lore retrieval as an acceptable first RAG implementation.
- Existing lightweight server-rendered UI approach.
- Existing tests around parsing, retrieval, prompt building, and chat service behavior where still relevant.

Release 1.0 should replace the prototype boundaries that leak internals or global state.

## Architecture Overview

Release 1.0 uses one Spring Boot application with clean package boundaries.

Recommended package structure:

```text
br.com.sentinel
  ai
  conversation
  game
    rpg
    session
    world
  lore
  npc
  web
```

The main architectural units are:

- `GameSession`: root aggregate for runtime gameplay state.
- `RpgEngine`: deterministic gameplay and combat rules.
- `WorldStateEngine`: session state mutations, trust, NPC state, and world flags.
- `ConversationEngine`: planner, lore retrieval, prompt building, LLM call, and narrative response.
- `LoreIndex`: build-time generated resource loaded at runtime.
- `NpcCatalog`: content-derived NPC definitions.
- `SessionRepository`: repository boundary backed by in-memory Caffeine storage.

The high-level flow is:

```text
Web request
  -> Application service
  -> SessionRepository loads GameSession
  -> RPG or World State rules execute when needed
  -> ConversationEngine builds narrative context
  -> LLM returns narration
  -> SessionRepository saves GameSession
  -> Web response returns player-facing content only
```

## Game Session Core

`GameSession` is the root aggregate for runtime state.

It owns:

- Session id.
- Player character after creation is completed.
- NPC states.
- Conversation memories grouped by NPC id.
- Trust values grouped by NPC id.
- World flags.
- Session lifecycle state.

Suggested model:

```kotlin
data class GameSession(
    val id: SessionId,
    val player: PlayerCharacter?,
    val npcs: Map<NpcId, NpcState>,
    val memories: Map<NpcId, ConversationMemory>,
    val trust: Map<NpcId, TrustLevel>,
    val worldFlags: Set<WorldFlag>,
    val lifecycle: SessionLifecycle,
)
```

`player` is the only nullable field allowed in this aggregate because a session can exist while the player is still on the character creation screen. Services must require a player before entering NPC selection, conversation, or combat.

Data classes remain lightweight. Business rules should live in services such as `RpgEngine` and `WorldStateEngine`, not inside the data classes.

### Session Lifecycle

Allowed lifecycle states:

- `CHARACTER_CREATION`
- `NPC_SELECTION`
- `CONVERSATION`
- `ENDED`

Normal flow:

```text
CHARACTER_CREATION -> NPC_SELECTION -> CONVERSATION -> NPC_SELECTION
```

Player death flow:

```text
CONVERSATION -> ENDED -> new CHARACTER_CREATION session
```

The system should fail fast if a request attempts to skip required lifecycle steps.

Examples:

- A conversation request before character creation is invalid.
- Selecting an unknown NPC is invalid.
- Talking to a dead NPC is invalid.
- Attacking after session end is invalid.

## Session Storage

Release 1.0 uses in-memory storage only.

Use Caffeine behind a repository interface:

```kotlin
interface GameSessionRepository {
    fun findById(id: SessionId): GameSession?
    fun save(session: GameSession): GameSession
    fun delete(id: SessionId)
}
```

Implementation:

- `CaffeineGameSessionRepository`
- Expiration is acceptable because sessions are temporary.
- No database is introduced in Release 1.0.

This boundary exists because persistence will eventually move to PostgreSQL. Business services must depend on `GameSessionRepository`, not Caffeine directly.

## Player Character

Character creation collects:

- Name.
- Attack.
- Defense.
- Agility.
- Wisdom.

Rules:

- Total assigned points must equal 10.
- Each attribute must be between 0 and 20.
- Player life starts at 20.
- Values remain fixed until the session ends.
- Invalid character creation requests fail with meaningful errors.

Suggested model:

```kotlin
data class PlayerCharacter(
    val name: String,
    val life: Life,
    val attributes: CharacterAttributes,
)

data class CharacterAttributes(
    val attack: Int,
    val defense: Int,
    val agility: Int,
    val wisdom: Int,
)
```

The validation belongs to a character creation use case or service, not to the UI and not to the LLM.

## NPC System

NPCs are content.

The backend should support adding an NPC without adding Kotlin branches for that specific character.

NPC data should come from Markdown metadata in lore/content files. A minimal front matter format is enough:

```md
---
type: npc
npcId: sentinel
name: The Sentinel
portrait: /images/npcs/sentinel.png
location: gate
initialTrust: 30
---

# The Sentinel

...
```

Runtime NPC state belongs to the session:

```kotlin
data class NpcState(
    val id: NpcId,
    val life: Life,
    val status: NpcStatus,
)

enum class NpcStatus {
    ALIVE,
    DEAD,
}
```

Rules:

- NPC life starts at 100.
- Dead NPCs cannot speak.
- Dead NPCs cannot reveal lore.
- Dead NPCs cannot participate in future conversations in the same session.
- NPC death is permanent only for the current session timeline.

## World State Engine

`WorldStateEngine` owns deterministic state mutations that are not combat calculations.

Responsibilities:

- Create initial session state after character creation.
- Move lifecycle from character creation to NPC selection.
- Select active NPC for a conversation.
- Store and retrieve NPC-specific conversation memory.
- Mutate trust when deterministic backend rules require it.
- Add and check world flags.
- Reset the session timeline after player death.

Trust rules:

- Trust range is 0 to 100.
- Trust may influence NPC behavior.
- Trust may influence lore visibility.
- Trust never influences combat calculations.
- Trust changes must be explicit backend rules.

World flags:

- Flags are named deterministic facts about the current session.
- They should be used sparingly.
- They should not become a hidden scripting language.

## RPG Engine

`RpgEngine` is the only component allowed to execute combat rules.

It owns:

- Damage calculation.
- Dodge calculation.
- Life updates.
- Counterattacks.
- Victory.
- Defeat.
- NPC death.
- Player death.

It never generates narrative.

### Combat Input

Combat starts only through an attack action.

The player may provide free text such as:

- `Fireball`
- `Sword slash`
- `Punch`
- `Ice spear`

That text is flavor only. It should be preserved for narration context, but it must not alter damage, hit chance, or rules.

### Combat Rules

Player attacks NPC:

1. If NPC agility is greater than incoming attack, NPC dodges.
2. Otherwise damage is `max(attacker.attack - defender.defense, 0)`.
3. NPC life is reduced by damage.
4. If NPC life is less than or equal to 0, NPC dies.
5. If NPC survives, NPC automatically counterattacks.
6. Counterattack uses the same dodge and damage rules.
7. If player life is less than or equal to 0, the session timeline ends.

Damage formula:

```text
Damage = max(Attack - Defense, 0)
```

Dodge rule:

```text
If Defender Agility > Incoming Attack, damage is 0.
```

Wisdom:

- Never affects combat.
- Influences conversation style only.
- Should be converted into behavioral context for prompts.

### Combat Output

The RPG engine returns structured results:

```kotlin
data class CombatResult(
    val playerAttack: AttackResult,
    val npcCounterattack: AttackResult?,
    val npcDied: Boolean,
    val playerDied: Boolean,
)
```

The `ConversationEngine` receives this structured result and asks the LLM to narrate it. The LLM does not recalculate or reinterpret the result.

## Conversation Engine

`ConversationEngine` owns narrative production.

Responsibilities:

- Interpret player intent through a simple planner.
- Retrieve relevant lore from the runtime lore index.
- Filter lore by NPC, world state, and trust.
- Build prompts.
- Include NPC-specific conversation memory.
- Include player wisdom as behavioral guidance.
- Call the LLM gateway.
- Return narrative Markdown.

It does not:

- Change life.
- Calculate combat.
- Kill NPCs.
- Reset sessions.
- Mutate trust unless instructed by deterministic backend rules.

### Planner

The planner exists to classify intent, not to produce dialogue.

Release 1.0 intent types:

- `TALK`
- `ATTACK`

The first implementation can be simple and deterministic:

- Explicit UI attack action creates `ATTACK`.
- Normal chat submission creates `TALK`.

Natural language attack detection can come later if needed.

### Conversation Memory

Conversation memory is per session and per NPC.

Rules:

- NPCs never share memory.
- Returning to the same NPC resumes that NPC memory.
- Memory is temporary and disappears when the session ends.
- Memory should store only enough recent messages to preserve continuity.

Caffeine can be used at repository level. The session aggregate should still be the conceptual owner of memory.

### Prompt Requirements

Prompts must include:

- NPC identity and personality from content.
- Player name.
- Player wisdom translated into behavior guidance.
- Relevant session state.
- Relevant lore fragments filtered by visibility.
- Conversation memory for the selected NPC.
- Combat result when narrating combat.

Prompts must not ask the LLM to enforce gameplay rules.

Prompts must explicitly say:

- The LLM narrates only.
- The backend already decided mechanics.
- The LLM must not mention RAG, chunks, files, indexing, retrieval, prompts, or diagnostics.

## RAG And Lore

Lore exists to provide world knowledge.

It does not own:

- Business rules.
- Combat.
- State mutations.
- Trust calculations.
- Session lifecycle.

### Build-Time Indexing

Release 1.0 must remove runtime full indexing.

Required behavior:

1. Build scans Markdown knowledge fragments.
2. Build parses metadata.
3. Build chunks content.
4. Build writes a generated index into application resources.
5. Runtime loads the generated index.
6. Runtime never scans the full lore directory.
7. Runtime never exposes indexing state to the player.

Recommended generated file:

```text
build/generated-resources/lore/lore-index.json
```

Recommended packaged classpath resource:

```text
generated/lore-index.json
```

Recommended Gradle task:

```text
indexLore
```

The build should make resource processing depend on `indexLore`.

### Lore Metadata

Lore visibility should rely on metadata, not filenames.

Minimal metadata:

```md
---
type: lore
id: sentinel-oath
title: The Sentinel Oath
npcId: sentinel
visibility: public
minTrust: 0
tags:
  - gate
  - oath
---
```

Supported content types:

- `npc`
- `lore`
- `world`

Recommended chunk model:

```kotlin
data class LoreChunk(
    val id: String,
    val title: String,
    val content: String,
    val metadata: LoreMetadata,
    val ordinal: Int,
)
```

Visibility rules:

- `public` lore can be retrieved when relevant.
- NPC-specific lore should only be visible in that NPC context unless marked world-level.
- Trust-gated lore requires session trust to be high enough.
- Dead NPCs reveal nothing.

The first retrieval implementation may remain lexical. A future vector store can replace retrieval behind the same boundary.

## Web Screens

Release 1.0 has exactly three screens.

No extra player-facing screens should be introduced.

Navigation:

```text
Character Creation -> NPC Selection -> Conversation
```

### 1. Character Creation

Purpose:

- Start a new timeline.
- Collect player name.
- Collect attack, defense, agility, and wisdom.

UX rules:

- Show exactly 10 available points.
- Prevent or explain invalid distributions.
- Start session only after valid character creation.
- Keep the screen focused and minimal.

Player-facing text should feel like entering a world, not configuring a technical object.

### 2. NPC Selection

Purpose:

- Act as the world hub.
- Show available NPCs.
- Open the selected NPC conversation.

Visual direction:

- Use the attached fantasy map image as the visual reference.
- The screen should feel like a softly blurred fantasy map under a modern RPG interface.
- NPC cards should sit above the map with portrait and name.
- Motion should be calm and lightweight.
- The experience should suggest adventure and mystery without adding clutter.

The UI must not expose:

- Lore source counts.
- Chunk counts.
- Indexing progress.
- File paths.
- Reindex actions.
- Technical diagnostics.

Dead NPCs:

- May appear disabled or marked as unavailable.
- Must not open an active conversation.
- Should communicate the consequence narratively, not technically.

### 3. Conversation

Purpose:

- Let the player talk to one selected NPC.
- Let the player optionally attack.
- Display narrative Markdown.

Rules:

- Conversation memory belongs only to the selected NPC.
- Switching NPCs preserves separate NPC memories within the session.
- Developer-oriented details are hidden.
- Attack may be a dedicated action with optional flavor text.
- Dead NPCs cannot answer.

Narrative presentation:

- Narration uses italic Markdown.
- Sound effects use bold Markdown.
- Dialogue uses plain text.
- The UI should render Markdown clearly and calmly.
- The chat should feel like a narrated RPG scene, not a generic messaging app.

## API Shape

The API should support the three screens without exposing internals.

Suggested endpoints:

```text
GET  /
POST /api/session
GET  /npcs
POST /api/session/{sessionId}/npc/{npcId}/select
GET  /conversation/{npcId}
POST /api/session/{sessionId}/npc/{npcId}/talk
POST /api/session/{sessionId}/npc/{npcId}/attack
```

The exact URL shape may change during implementation, but the API must preserve these boundaries:

- Character creation creates a session.
- NPC selection requires an active session.
- Talk targets a specific NPC.
- Attack targets a specific NPC.
- No endpoint exposes reindexing.
- No endpoint exposes lore chunks directly to the UI.

## Error Handling

Errors should be meaningful and fail fast.

Backend errors:

- Invalid stat distribution.
- Missing session.
- Expired session.
- Unknown NPC.
- Dead NPC interaction.
- Invalid lifecycle transition.
- LLM unavailable.

Player-facing errors should be immersive where possible.

Examples:

- Missing session can send the player back to character creation.
- Dead NPC interaction can show a quiet narrative message.
- LLM failure can say the character falls silent for a moment.

Technical details should stay in logs, not screens.

## Testing

Unit tests are mandatory for business rules.

Required tests:

- Character creation accepts exactly 10 assigned points.
- Character creation rejects totals other than 10.
- Attributes reject values outside 0 to 20.
- Player starts with 20 life.
- NPC starts with 100 life.
- Damage uses `max(Attack - Defense, 0)`.
- Defender dodges when agility is greater than incoming attack.
- Wisdom does not affect combat.
- Surviving NPC counterattacks automatically.
- NPC death prevents future conversation.
- Player death ends and resets the session timeline.
- Conversation memory is isolated by NPC.
- Sessions do not share world state.
- Trust stays between 0 and 100.
- Trust affects lore visibility.
- Dead NPCs reveal no lore.
- Runtime RAG loads generated index instead of scanning Markdown files.

Tests must not depend on LLM output.

Mock only external dependencies:

- LLM gateway.
- Clock, if needed.
- Repository implementation, if needed for application service tests.

Do not mock business rules.

## Migration From Current Prototype

The migration should be small and direct.

1. Introduce `GameSession`, character models, NPC state, trust, world flags, and lifecycle models.
2. Add `RpgEngine` with deterministic tests before connecting it to the UI.
3. Add `GameSessionRepository` with Caffeine implementation.
4. Replace global `SentinelChatService.history` with session and NPC-specific memory.
5. Split chat responsibilities into `ConversationEngine`, prompt builder, planner, and LLM gateway.
6. Convert runtime lore indexing into a build-time Gradle task.
7. Replace runtime `LoreIndexService.reindex` with runtime loading of generated `lore-index.json`.
8. Remove `/api/lore/reindex` and all UI references to chunks, sources, files, and indexing.
9. Replace the single `/chat` page with the three required screens.
10. Add NPC metadata to Markdown content and build `NpcCatalog` from generated content.
11. Preserve existing simple retrieval where possible, now filtered by NPC, trust, and world state.
12. Update README so it describes Release 1.0 behavior instead of runtime reindexing.

## Acceptance Criteria

Release 1.0 is complete when:

- A player cannot access conversation before creating a valid character.
- A valid character always has exactly 10 assigned attribute points and 20 life.
- NPC selection shows content-defined NPCs without Kotlin-specific NPC branches.
- Each NPC conversation has isolated session memory.
- Attacks run through `RpgEngine`.
- Combat outcomes are deterministic and tested.
- NPC death persists for the current session.
- Player death resets the timeline.
- Lore is indexed during build and loaded from generated resources at runtime.
- Runtime never performs full lore indexing.
- The UI has only the three approved screens.
- The UI never exposes RAG, chunks, file loading, reindexing, or diagnostics.
- Business rule tests pass without requiring Ollama.
- LLM integration failures produce player-safe narrative fallback text.

## Open Implementation Notes

These details can be decided during implementation without changing the architecture:

- Exact Caffeine expiration duration.
- Exact generated JSON shape for `lore-index.json`.
- Exact Markdown front matter parser, as long as the solution stays simple.
- Exact NPC portrait assets.
- Exact CSS implementation for the map-based hub.
- Exact route names, as long as the three-screen flow remains intact.

Implementation should choose the simplest option that satisfies this design and `AGENTS.md`.
