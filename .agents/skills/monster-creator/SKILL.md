---
name: monster-creator
description: Create or update random encounter monsters end to end in The Sentry. Use when adding or changing monster identity, lore summary, combat attributes, EXP, eligible subregions, movement or idle spawn probabilities, flee chance, avatar, battle background, balancing, catalog validation, encounter tests, or monster asset prompts.
---

# Monster Creator

Add monsters through the generic random encounter system. Keep monsters separate from conversational NPCs: the backend owns mechanics and no LLM participates in these combats.

## Workflow

1. Inspect `MonsterModels.kt`, `MonsterCatalog.kt`, `RandomEncounterService.kt`, `monsters.json`, and current encounter tests before editing.
2. Choose a lowercase kebab-case id and define the encounter in `src/main/resources/game/monsters.json`.
3. Associate at least one `WorldRegion`. Use independent movement and idle chances; keep idle chance lower than movement chance.
4. Balance life, attributes, EXP, and flee chance against existing monsters. Read [references/balance.md](references/balance.md) before changing combat numbers.
5. Create both required WebP assets under `src/main/resources/static/images/monsters/`:
   - `<id>-avatar.webp`: square, readable at 128 px.
   - `<id>-combat.webp`: 3:2 scene with the monster and a generic anonymous adventurer, without UI or text.
6. Start from [assets/monster-entry.json](assets/monster-entry.json), [assets/avatar-prompt.md](assets/avatar-prompt.md), and [assets/combat-background-prompt.md](assets/combat-background-prompt.md). Adapt identity, environment, silhouette, and palette; never leave template placeholders.
7. Add or update deterministic catalog, service, and route tests. Cover region eligibility, attack initiative, reward, and at least one terminal outcome.
8. Run:

```powershell
python .agents/skills/monster-creator/scripts/validate_monsters.py src/main/resources/game/monsters.json
.\gradlew.bat test
```

Use the bundled Python runtime when `python` is not on `PATH`.

## Guardrails

- Do not register random monsters in `npcs.json`.
- Do not add conversation, trust, attention, equipment, or lore fragments unless explicitly requested.
- Do not calculate combat or rewards in JavaScript.
- Keep probabilities in `0.0..1.0`, paths web-facing, and all monster images under `/images/monsters/`.
- Preserve the compact overlay contract. Only change shared encounter UI when the request requires it.
- Reuse `RpgEngine`, effective equipment attributes, progression, and session state.
- Fail fast on invalid configuration and keep business-rule tests deterministic.
