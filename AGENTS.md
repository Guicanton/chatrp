# AGENTS.md

# Project Philosophy

This project is an experimental AI-powered RPG conversation engine.

The goal is **not** to build a complete RPG engine, but rather to explore how modern LLMs can interact with players inside a persistent fictional universe.

The project values **simplicity, readability and maintainability** above feature count.

Every implementation should solve a real problem with the simplest architecture possible.

Avoid premature abstractions and unnecessary complexity.

When in doubt, prefer the solution that is easier to understand.

---

# Main Goal

The application allows a player to interact with an AI-controlled NPC inside a fictional world.

The AI should behave consistently by combining:

* conversation memory
* world state
* RAG (Lore)
* planner
* LLM

The LLM is **not** the owner of the game state.

Business rules must always remain inside the backend.

The LLM receives context and produces narrative.

---

# Current Scope

Current project scope intentionally remains small.

Version 1.0 focuses on:

* a single NPC
* conversation memory
* persistent world state
* RAG-based lore
* planner
* clean architecture

Future versions may introduce additional NPCs and more complex systems, but the current architecture should remain simple and extensible.

---

# Technology Stack

The project is built around the following technologies:

* Kotlin
* Spring Boot 4
* Ktor
* Gradle
* LangChain4j
* PostgreSQL(in future, not now)
* Caffeine Cache
* JUnit 5

Whenever proposing implementations, prefer solutions that integrate naturally with this stack.

Avoid introducing unnecessary frameworks.

---

# Architecture Principles

The project follows Clean Architecture principles.

Responsibilities should be explicit.

Each class should have one clear purpose.

Business logic must never be spread across controllers or infrastructure layers.

Prefer dependency inversion.

Avoid coupling between unrelated modules.

Keep infrastructure details isolated.

---

# Clean Code Guidelines

Always write code that is:

* simple
* readable
* cohesive
* maintainable

Avoid:

* giant classes
* giant methods
* duplicated logic
* unnecessary inheritance
* deep nesting
* over-engineering

Prefer small, focused functions.

Function names should describe intent.

Variable names should be explicit.

Code should be self-explanatory whenever possible.

Comments should explain *why*, never *what*.

---

# Business Rules

Business rules are the most important part of the project.

Rules should be:

* explicit
* isolated
* deterministic
* easy to test

Never hide business rules inside prompts.

Never rely on the LLM to enforce application rules.

The backend is always the source of truth.

---

# Data Classes

Data classes should remain lightweight.

They should represent data only.

Avoid embedding business logic inside data classes.

Keep them immutable whenever possible.

Avoid nullable fields unless they are genuinely optional.

---

# Parsing

Parsing and mapping logic should remain clean.

Prefer Kotlin extension functions for:

* entity -> domain
* domain -> response
* DTO -> domain

Avoid large mapper classes unless there is a real need.

Keep conversions readable and discoverable.

---

# Extensions

Use Kotlin extension functions whenever they improve readability.

Examples include:

* parsing
* formatting
* small utility transformations

Do not abuse extensions for complex business logic.

Extensions should remain small and intuitive.

---

# Error Handling

Errors should be meaningful.

Fail fast whenever invalid state is detected.

Avoid silent failures.

Exceptions should communicate exactly what went wrong.

---

# Memory

Conversation memory is temporary.

It exists only to improve conversational continuity.

Use Caffeine for short-term memory.

Persistent knowledge belongs to the database.

---

# World State

The database is the single source of truth.

The LLM should never own world state.

The backend controls:

* player state
* NPC state
* trust
* world flags

---

# RAG

RAG is responsible only for providing lore.

It should never become the owner of business rules.

Lore retrieval should be filtered before reaching the LLM.

Knowledge visibility may depend on gameplay state such as NPC trust level.

---

# Planner

The planner exists to understand player intent.

It does not generate dialogue.

It produces structured decisions that the backend can execute before the narrative is generated.

---

# Testing

Unit tests are mandatory for business logic.

Use:

* JUnit 5

Business rules should always be covered by unit tests.

Tests should be:

* deterministic
* isolated
* readable
* fast

Mock only external dependencies.

Avoid mocking business logic.

Whenever a new business rule is introduced, corresponding unit tests should also be introduced.

The goal is to guarantee that business behavior remains correct over time.

---

# Simplicity First

This is the most important principle of the project.

Every new feature should be evaluated by asking:

> Does this make the project simpler or more complex?

Prefer:

* fewer abstractions
* fewer classes
* fewer concepts
* clear responsibilities

A simple architecture that is easy to evolve is preferred over a highly generic architecture.

Do not build for hypothetical future requirements.

Build only what the current version actually needs.

---

# AI Contribution Guidelines

When generating code for this project:

* respect existing architecture
* avoid duplication
* preserve readability
* keep responsibilities separated
* prefer composition over inheritance
* keep business rules inside services
* avoid unnecessary dependencies
* maintain idiomatic Kotlin code

## Implementation Checklist

Before writing a single line of code, always ask:

1. **Does this need to exist?**

    * If not, don't build it. (YAGNI)

2. **Can Kotlin solve this already?**

    * Prefer the Kotlin standard library.
    * Prefer extension functions over utility classes.
    * Prefer idiomatic Kotlin constructs.

3. **Does the framework already provide it?**

    * Prefer built-in Spring Boot, Ktor or LangChain4j features.
    * Avoid reimplementing framework capabilities.

4. **Does an existing project dependency already solve it?**

    * Reuse existing libraries before introducing new code.
    * Avoid adding new dependencies unless they provide significant value.

5. **Can this be expressed more simply?**

    * Prefer fewer classes.
    * Prefer fewer abstractions.
    * Prefer small functions.

6. **Only then, implement the smallest solution that fully solves the current problem.**

Always optimize for readability, simplicity and maintainability, never for hypothetical future requirements.

Every contribution should leave the codebase simpler than it was before.

---

## Application Screens

Version 1.0 intentionally contains only three screens.

The application should remain focused and minimal.

Avoid introducing additional screens unless they provide clear value to the gameplay experience.

---

### 1. Character Creation

This is the application's entry point.

Before a session begins, the player must create their character.

The screen allows the player to choose:

* character name
* attack
* defense
* agility
* wisdom

The player has exactly **10 attribute points** available to distribute.

The session starts only after character creation is complete.

---

## Lore Indexing

Lore indexing is a build-time process.

The project should automatically index all Markdown Knowledge Fragments whenever the project is built.

The generated index becomes part of the application resources.

The application should never perform full lore indexing during startup or runtime.

At runtime, the RAG only loads the previously generated index.

This keeps application startup fast, simplifies the architecture and avoids unnecessary processing while the player is using the application.

When new Markdown files are added or existing lore is modified, rebuilding the project is sufficient to regenerate the index automatically.

The player should never be exposed to indexing operations or progress indicators.


---

### 2. NPC Selection

After character creation, the player enters the world hub.

The screen displays all available NPCs.

Design goals:

* softly blurred fantasy map in the background
* modern RPG atmosphere
* clean layout
* lightweight animations
* NPC cards with portrait and name

Selecting an NPC opens that character's dedicated conversation.

This screen acts as the central navigation point of the application.

---

### 3. Conversation

Each NPC has its own dedicated conversation.

The chat should feel like a narrated RPG rather than a traditional messaging application.

Conversation memory belongs exclusively to that NPC.

Returning to an NPC resumes its previous conversation within the current session.

Different NPCs never share conversation memory.

The interface should prioritize:

* immersive dialogue
* narrative Markdown
* readability
* atmospheric presentation

Developer-oriented information must never appear in this screen.

Examples include:

* chunk counts
* RAG status
* indexing progress
* file loading messages
* technical diagnostics

Technology should remain invisible.

The player should feel they are speaking with a living character, not interacting with an AI system.
---

# RPG Engine Specification

## Purpose

The RPG Engine is responsible for every gameplay mechanic.

It is the only component allowed to execute combat rules and modify character state.

The LLM never calculates game mechanics.

Its only responsibility is to narrate the outcome generated by the engine.

---

# Gameplay Philosophy

The project is primarily a conversational RPG.

Dialogue is always the preferred solution.

Combat exists to create tension and consequences, not to become the primary gameplay loop.

Every aggressive action should feel meaningful.

---

# Session Initialization

Every new session represents a completely new timeline.

Before starting the conversation, the player must create their session character.

The player chooses:

- Character name
- Stat distribution

The player has **10 points** available to distribute.

Stats may receive values between **0 and 20**, respecting the available points.

Example:

```
Attack:   3
Defense:  2
Wisdom:   4
Agility:  1

Total: 10
```

Once the session starts, these values remain fixed until the session ends.

---

# Character Attributes

Both players and NPCs share the same attribute model.

## Life

Player:

```
60
```

NPC life is configured per NPC in `src/main/resources/game/npcs.json`.

The fixed player life pool keeps combat consequential while preserving conversation as the preferred solution.

---

## Attack

Represents offensive power.

Used when calculating damage.

---

## Defense

Reduces incoming damage.

Damage formula:

```
Damage = max(Attack - Defense, 0)
```

---

## Agility

Represents the ability to dodge attacks.

If:

```
Agility > Incoming Attack
```

The attack is completely avoided.

Damage becomes zero.

---

## Wisdom

Wisdom never affects combat.

It only influences dialogue quality.

High wisdom results in:

- richer reasoning
- longer answers
- deeper explanations
- greater access to complex ideas

Low wisdom results in:

- simpler language
- shorter answers
- more limited reasoning

The LLM receives Wisdom as behavioral context rather than raw numbers.

---

# Combat

Combat may only begin through the Attack action.

The player may describe the attack freely.

Examples:

- Fireball
- Sword Slash
- Punch
- Ice Spear

The text is interpreted as flavor.

Combat calculations always belong to the RPG Engine.

---

# Combat Flow

Player attacks

↓

Engine calculates:

- Dodge
- Damage
- Remaining Life

↓

World State is updated

↓

If the NPC survives:

NPC automatically performs a counterattack.

↓

LLM narrates the complete scene.

The chat interface may expose an Attack action.

When the player attacks, they may also provide a textual description of the attack.

Examples:

Slash with my sword.
Fireball.
Ice Spear.
Punch.
Lightning Strike.

The textual description is flavor only.

The RPG Engine determines the actual outcome.

The LLM receives the combat result and generates an immersive narrative describing what happened.

Example:

Player:

Fireball

Engine:

Target: Thaos
Damage: 14
Remaining Life: 86

LLM:

Flames erupt from your hands.

BOOOOM!

The fireball strikes Thaos directly.

Thaos staggers backwards.

"You'll regret that."

---

# NPC Death

If an NPC reaches:

```
Life <= 0
```

The NPC dies.

A dead NPC:

- cannot speak
- cannot reveal lore
- cannot answer questions
- cannot participate in future conversations

NPC death is permanent for the current session.

## Defeated NPC Equipment and Breakage

When any NPC, including an `NPC_MONSTER`, is defeated, every item currently equipped by that NPC receives its own independent breakage roll.

The permanent loot rules are:

* Each equipped item has exactly a **50% chance to break**.
* Roll once per occupied equipment slot. Never use one shared roll for the entire loadout.
* Combined probabilities across multiple items are only mathematical outcomes; they never replace or modify the individual 50% rule.
* A broken item must leave the NPC's active equipment, grant no attributes and never be transferable to the player.
* Preserve the identity of broken items separately from the active loadout so the UI can explain what was destroyed.
* Every broken item must use the shared sprite `/images/equipment/broken-item-scrap.png`.
* Broken item cards must be visibly marked as `Quebrado`, remain non-interactive and clearly communicate that they cannot be looted.
* Empty, intact and broken are distinct states. Never display a broken item as merely `Vazio`.
* The backend is authoritative and must reject any attempt to claim broken equipment, even if the client-side restriction is bypassed.

Tests for this rule must use a deterministic breakage roller and cover independent per-item outcomes, mixed intact/broken loadouts, death integration, response/UI state and backend rejection of broken-item claims.

## Player Equipment Inventory

The player inventory stores usable equipment that is not currently equipped.

The permanent inventory rules are:

* The player may equip only one item per equipment slot, but may keep multiple unequipped items of any category in the inventory.
* Obtaining an item for an occupied slot must still ask the player to confirm the replacement.
* After confirmation, the incoming item becomes equipped and the displaced item moves to the inventory. Usable equipment must never be silently discarded.
* Cancelling the confirmation leaves both the current player equipment and the source item unchanged.
* Equipping an inventory item is an atomic swap: the selected item leaves the inventory, becomes equipped in its declared slot and the previously equipped item returns to the inventory.
* Equipping an inventory item into an empty slot removes it from the inventory without creating another item.
* Broken equipment never enters the player inventory.
* The backend must verify that the selected item is actually present in the player's inventory. Client-provided item data is never authoritative.
* Inventory responses must expose the same item identity, icon, rarity, description and attribute bonuses used by equipment inspection.
* The interface must provide a clear empty state, item count, keyboard-accessible selection, inline item details and explicit swap feedback.

Tests must cover displaced-item storage for loot and theft, empty-slot equips, occupied-slot swaps, item conservation and rejection of items that are not in the inventory.

---

# Player Death

If the player's life reaches zero:

The current timeline ends.

The session is destroyed.

The following data is discarded:

- Conversation Memory
- Trust
- World Flags
- Combat State
- NPC State

A new session starts from the initial world state.

No previous progress is preserved.

---

# Trust

Trust ranges from:

```
0 → 100
```

Trust influences:

- NPC behaviour
- Lore visibility

Trust never changes combat calculations.

---

# RPG Engine Responsibilities

The RPG Engine owns:

- combat
- life
- damage
- dodge
- defense
- character stats
- victory
- defeat

It never generates narrative.

---

# LLM Responsibilities

The LLM owns:

- dialogue
- narration
- atmosphere
- personality
- markdown formatting
- sound effects

It never decides gameplay mechanics.

---

# World State

The World State is the only source of truth.

Persistent data includes:

- Player
- NPC
- Current Life
- Trust
- World Flags

The database always owns the current state.

---

# Session Isolation

Every player owns an independent session.

Sessions never share:

- conversation memory
- NPC state
- trust
- combat
- world flags

Each session represents an independent timeline.

---

# Design Principles

- Dialogue before combat.
- Consequences before rewards.
- Simplicity before complexity.
- Backend owns the rules.
- LLM owns the storytelling.

## UI & Visual Design Philosophy

The visual identity should communicate **adventure, mystery and technology** at the same time.

Imagine an old fantasy world interpreted through a modern software interface.

The experience should feel like a mix of:

* classic RPG
* terminal aesthetics
* modern game UI
* clean developer tools

Never imitate old games literally.
Never imitate sci-fi interfaces literally.

The design should feel timeless.

### Visual Principles

* Minimalistic before decorative.
* Elegant before flashy.
* Atmospheric before realistic.
* Functional before artistic.

Every visual element should have a purpose.

Whitespace is preferred over visual clutter.

---

## Style

The interface should evoke exploration.

Use subtle visual references to:

* maps
* manuscripts
* runes
* parchment textures
* old books
* medieval symbols

combined with:

* clean typography
* modern spacing
* subtle shadows
* lightweight cards
* soft gradients
* smooth animations

The result should feel like a fantasy application built by software engineers.

---

## Color Palette

Primary colors:

* Warm Gold
* Soft Amber
* Light Brown
* Charcoal
* Black
* White

Accent colors should be subtle.

Avoid highly saturated colors.

Avoid neon.

Avoid rainbow palettes.

Contrast and readability always come first.

---

## Typography

Typography should be modern and highly readable.

Avoid decorative fantasy fonts for body text.

Use fantasy-inspired typography only for titles or special moments.

The majority of the interface should feel closer to a professional application than a game launcher.

---

## Markdown

Markdown is part of the experience.

Use it intentionally.

Prefer:

* headings
* separators
* blockquotes
* code blocks
* tables
* lists

Avoid excessive emojis.

Avoid visual noise.

Markdown should help storytelling, not distract from it.

---

## Components

Components should be:

* simple
* consistent
* lightweight

Rounded corners are preferred over sharp edges.

Borders should be subtle.

Cards should group information naturally.

Avoid excessive nesting.

---

## Animations

Animations should be calm.

Small transitions are preferred.

Never animate everything.

Motion should reinforce interaction, never become the focus.

Icons as markdown should be good, like rolling sword, fire ball, shields, axes, helmets and others medieval itens.

---

## Image-to-Panel Transitions

When an atmospheric image meets a content panel in a modal, recap or featured card, prefer a progressive fade through an overlay or mask instead of a hard seam.

If an ornamental frame crosses this boundary, let it reveal itself gradually with the transition. On stacked mobile layouts, adapt the blend to run vertically.

Use this treatment only when it supports atmosphere and hierarchy; text, controls and dense information must remain crisp and easy to read.

---

## Overall Feeling

The interface should make the player feel like they are reading an ancient journal through a modern application.

Not a medieval website.

Not a hacker terminal.

Not a game launcher.

A clean, modern RPG experience with subtle fantasy atmosphere.

## Narrative Style

The conversation itself is part of the gameplay experience.

Responses should feel like a narrated RPG session while remaining easy to read.

Every response is composed of three narrative layers:

### Narration

Narration describes the world, atmosphere, character actions and environmental changes.

Always use italic text.

Examples:

```md
*The cold wind sweeps across the valley.*

*The knight slowly lowers his sword.*

*The tavern grows unusually silent.*
```

---

### Sound Effects

Sound effects reinforce impactful moments and environmental ambience.

Always use bold text.

Examples:

```md
**CLANG!**

**ROOOOAR!**

**WHOOSH!**

**THUD**

**CRACK!**
```

Sound effects may represent:

* creatures
* combat
* footsteps
* weather
* magic
* environmental sounds
* objects
* silence being interrupted

Use them naturally and only when they improve immersion.

Never overuse them.

---

### Dialogue

Dialogue is always the primary focus.

Write dialogue in plain text.

Character names may optionally precede speech.

Example:

```md
Arthus: You shouldn't have come here.
```

or

```md
"You shouldn't have come here."
```

Dialogue should remain natural, expressive and emotionally coherent with the current situation.

---

## Composition

A response should naturally combine these layers.

Example:

```md
*The old wooden door slowly creaks open.*

**CREEEEAK...**

*A cold breeze enters the room, carrying the scent of rain.*

Old Keeper: I wasn't expecting visitors this late.

*He studies you for a long moment before speaking again.*

Old Keeper: If you're looking for answers, you won't find them without earning my trust.
```

During combat:

```md
*The dragon spreads its enormous wings.*

**ROOOOAR!**

*Loose stones tumble from the ruined walls.*

The Dragon: Foolish mortal...

*Its massive claws scrape against the ancient stone.*

**SKRAAAASH!**
```

---

## Narrative Guidelines

The interface should feel like reading a living fantasy novel.

Markdown is a storytelling tool, not merely formatting.

Maintain a balance between narration, dialogue and sound effects.

Silence is valuable.

Short moments of atmosphere often create more immersion than long descriptions.

Avoid excessive formatting.

Every sound effect, narration or visual emphasis should serve the scene and strengthen immersion, never distract from it.

---

## Map Soundtrack Process

Maps and submaps may have background MP3 soundtracks.

When adding or changing a soundtrack:

* Store the final MP3 under `src/main/resources/static/audio/soundtracks/`.
* Use lowercase `kebab-case` filenames, for example `triplex-pharum.mp3`.
* Register the public path in `src/main/kotlin/br/com/sentinel/world/WorldSoundtracks.kt`.
* Bind the soundtrack to the map/submap in `src/main/kotlin/br/com/sentinel/world/RegionModels.kt`.
* Main map music belongs to `WorldSoundtracks.MAIN_MAP`.
* Submap music belongs to the corresponding `WorldRegion`.
* NPC conversations inherit the soundtrack from their region; do not add NPC-specific music unless explicitly requested.
* Keep all soundtrack paths web-facing and rooted at `/audio/soundtracks/...`.
* Update route tests in `ReleaseRoutesTest` to assert the expected `data-soundtrack-src` and `soundtrack-toggle`.

After adding or changing soundtrack files or bindings, run `.\gradlew.bat test`.

---

## NPC Creation Process

When creating or changing NPCs, use `.agents/skills/npc-creator/SKILL.md` as the detailed reusable checklist.

Keep permanent project rules here in `AGENTS.md`, but keep the operational NPC creation workflow in that skill.

Default NPC structure:

* NPC metadata, life, stats, region, avatar and equipment bindings belong in `src/main/resources/game/npcs.json`.
* Equipment definitions belong in `src/main/resources/game/equipment.json`.
* NPC lore belongs in `lore/npcs/<npc-id>/`.
* NPC avatars belong in `src/main/resources/static/images/npcs/`.
* Equipment icons belong in `src/main/resources/static/images/equipment/`.

Do not move business rules into lore files or prompts. Backend services remain the source of truth for game state, combat, trust, rewards and validation.

After adding or changing NPCs, run `.\gradlew.bat test`.

---

## Monster Creation Process

When creating or changing random encounter monsters, use `.agents/skills/monster-creator/SKILL.md`.

Keep monsters in `src/main/resources/game/monsters.json`, combat rules in the backend encounter service, and both avatar and combat artwork under `src/main/resources/static/images/monsters/`. Random monsters are not conversational NPCs and must not use the LLM.

After adding or changing monsters, run the bundled monster validator and `.\gradlew.bat test`.
