---
name: npc-creator
description: Create or update ChatRP NPCs end to end. Use when adding a new NPC, changing NPC metadata, lore, region placement, avatar, equipment, item sprites, combat stats, trust/attention settings, UI availability, or tests in the Kotlin/Spring Boot RPG conversation project.
---

# NPC Creator

Use this workflow to create or change NPCs in ChatRP without rediscovering the codebase. Keep business metadata in JSON, lore in Markdown, rules in Kotlin, and assets in static resource folders.

## Quick Checklist

1. Work in the `release-1-0` worktree unless the user requests another branch.
2. Choose an existing region/submap, NPC kind and map position, or create the region first.
3. Prepare the NPC avatar and equipment icons.
4. Add equipment definitions to `src/main/resources/game/equipment.json`.
5. Add the NPC definition to `src/main/resources/game/npcs.json`.
6. Add a short player-facing NPC `summary` to `npcs.json`.
7. Add lore files under `lore/npcs/<npc-id>/`.
8. Add new enum/category support only when existing values do not fit.
9. Set the NPC `mapPosition` in `npcs.json`; do not rely on CSS marker index classes.
10. Verify the NPC appears in the correct submap and opens `/conversation/<npc-id>`.
11. Add or update tests for catalog loading, equipment compatibility, routes, and equipment endpoint.
12. Run `.\gradlew.bat test`.

## Files To Check

- `src/main/resources/game/npcs.json`: NPC metadata, stats, region, avatar and equipment bindings.
- `src/main/resources/game/equipment.json`: item definitions, bonuses, rarity, icon paths and lore references.
- `lore/npcs/<npc-id>/*.md`: personality, behavior, local knowledge, equipment knowledge and dialogue constraints.
- `src/main/resources/static/images/npcs/`: NPC avatars.
- `src/main/resources/static/images/equipment/`: item icons/sprites.
- `src/main/kotlin/br/com/sentinel/world/RegionModels.kt`: region enum and route metadata.
- `src/main/kotlin/br/com/sentinel/world/RegionCatalog.kt`: region display data and map pin positions.
- `src/main/kotlin/br/com/sentinel/world/WorldSoundtracks.kt`: region soundtrack, inherited by NPC conversations.
- `src/main/kotlin/br/com/sentinel/game/equipment/EquipmentModels.kt`: slots, categories and rarity enums.
- `src/main/kotlin/br/com/sentinel/game/equipment/EquipmentCatalog.kt`: category-to-slot compatibility validation.
- `src/main/kotlin/br/com/sentinel/npc/NpcCatalog.kt`: JSON loading and NPC validation.
- `src/main/kotlin/br/com/sentinel/web/NpcSelectionPage.kt`: submap NPC display.
- `src/main/kotlin/br/com/sentinel/web/ConversationPage.kt`: chat display, avatar and region soundtrack.
- Tests under `src/test/kotlin/br/com/sentinel/`.

## NPC JSON Pattern

Add one object to `npcs.json`:

```json
{
  "id": "ivann",
  "name": "Ivann, o Bardo",
  "portrait": "/images/npcs/ivann-avatar.png",
  "avatar": "/images/npcs/ivann-avatar.png",
  "location": "Mortem Selium",
  "summary": "Um bardo de sorriso facil e alma ferida, carregando musica onde a arena so espera sangue.",
  "region": "MORTEM_SELIUM",
  "life": 60,
  "initialTrust": 45,
  "attention": 22,
  "attributes": {
    "attack": 2,
    "defense": 1,
    "agility": 4,
    "wisdom": 3
  },
  "equipment": {
    "handWeapon": "violence_lute",
    "shield": "scratched_leather_shield",
    "armor": "green_black_garb",
    "helmet": "green_feather_hat"
  },
  "mapPosition": {
    "left": 60,
    "top": 190
  }
}
```

Rules:

- Use a stable lowercase `id`, preferably one short token for NPCs.
- Keep display names with accents in `name`, never in ids.
- Use `kind: "MONSTER"` for hostile creatures and `kind: "MERCHANT"` for NPCs that can trade. Omit `kind` only for ordinary `CHARACTER` NPCs.
- `region` must match `WorldRegion`.
- `summary` is the short text shown in the NPC detail card. Keep it sublime, singelo and about the character's identity, mood or wound. Do not repeat the subregion, explain mechanics or write generic text like "Um encontro registrado somente nesta linha do tempo."
- `life` is the NPC's starting hitpoints for each new session and must be greater than zero.
- `initialTrust` is a 0 to 100 starting trust value.
- `attention` is the NPC's alertness/chaos pressure, currently expected from 0 to 50.
- Player-facing life is initialized by game state. NPC life comes from `npcs.json`; do not hardcode it in session initialization.
- Stats are `attack`, `defense`, `agility`, `wisdom`.
- `portrait` and `avatar` should usually point to the same standardized avatar unless the UI later needs separate art.
- `mapPosition.left` and `mapPosition.top` are percentage coordinates inside the draggable submap canvas.
- `mapPosition` belongs to the NPC, not to the region and not to CSS classes. Two NPCs in different regions can safely use different positions even if they are both first in their region list.
- Current valid `mapPosition` range is `0..220` for both axes. Values above `100` are allowed because the maps are rendered zoomed and draggable.
- Do not put `region`, `avatar`, `portrait`, `summary`, stats or equipment metadata in Markdown frontmatter.

### Merchant NPC additions

- A merchant still supports ordinary conversation, combat, death and loot. `MERCHANT` adds trade capability; it does not replace normal NPC behavior.
- Prices, pending offers, ownership validation, merchant stock and player gold belong to `MerchantTradeEngine` and session state. Never implement them in lore or prompts.
- Item values are private outside trade responses. Do not add `goldValue` to ordinary equipment cards or `EquipmentItemResponse`.
- A trade selector must distinguish `EQUIPPED` from `INVENTORY`, including when identical item ids exist in both places.
- If the merchant dies or the player selects another NPC, clear any pending proposal.
- Add route tests for the merchant flag, `Negociar` mode, gold balance, pending offer and the inline accept/decline artifact.

## Lore Markdown Pattern

Create `lore/npcs/<npc-id>/<meaningful-name>.md`:

```markdown
---
type: lore
id: ivann-bard
title: Ivann, o Bardo de Mortem Selium
npcIds:
  - ivann
visibility: public
minTrust: 0
tags:
  - mortem-selium
  - bard
  - violence
---

# Ivann, o Bardo de Mortem Selium

...
```

Required body sections for a complete NPC:

- Identity: who they are, where they live, what they want.
- Age or life stage: young, old, ancient, immortal, etc.
- Personality: tone, humor, formality, emotional range.
- Behavior rules: what they refuse, protect, fear, hide or pursue.
- Region knowledge: what they know about their submap and surrounding world.
- Equipment knowledge: every equipped item by exact English name, with what it is and why it matters.
- Combat posture: whether they avoid, provoke, punish or fear violence.
- Trust boundaries: what low-trust and high-trust answers may reveal.
- Dialogue style: how they should sound in ordinary conversation.

Write lore as world truth, not code instructions. Still include explicit behavioral constraints when consistency matters, such as "The Sentinel never allows anyone through the gate willingly."

## Equipment Pattern

Add each item to `equipment.json`:

```json
{
  "id": "violence_lute",
  "name": "Violence",
  "slot": "HAND_WEAPON",
  "category": "LUTE",
  "rarity": "UNCOMMON",
  "attackBonus": 2,
  "defenseBonus": 0,
  "goldValue": 420,
  "description": "A warm wooden lute whose name promises trouble before its strings offer comfort.",
  "icon": "/images/equipment/violence-lute.webp",
  "loreRef": "items.violence_lute"
}
```

Rules:

- Item names are always in English.
- Item ids use `snake_case`.
- Icon filenames use `kebab-case.webp`.
- Use slots: `HAND_WEAPON`, `SHIELD`, `ARMOR`, `HELMET`, `LEGS`.
- Every item needs `goldValue` from 1 to 10000, even when no merchant currently owns it. The catalog validates this range.
- Use existing categories when possible. If a category is new, add it to `EquipmentCategory` and map it in `EquipmentCatalog.compatibleSlot()`.
- Keep bonuses modest unless the NPC is intentionally dangerous.
- Use `loreRef: "items.<item_id>"` so prompts can reference item lore consistently.
- Do not assign the same equipment id to two NPCs; catalog validation expects ownership to be unique.
- If an item should become a reward, steal target or special object, implement that as backend rule first, not only in lore.

## Image Conventions

NPC avatars:

- Source can be PNG or WebP, but store the final avatar as `src/main/resources/static/images/npcs/<npc-id>-avatar.png`.
- Use a square image, ideally 1024x1024 source or cleanly cropped square.
- Keep the character centered, readable at small card sizes, and on a dark/black background when possible.

Equipment icons:

- Store under `src/main/resources/static/images/equipment/<item-id-kebab>.webp`.
- Use 160x160 WebP for current UI slots.
- Use a black or very dark background. Fine square crops are acceptable; do not spend time on delicate transparent cutouts unless the UI requires transparency.
- Keep the item centered with padding so it fits the equipment card.

Suggested sprite workflow:

1. Generate or receive a 2x2 sheet of item icons on a black background.
2. Crop by quadrants.
3. Resize each crop to 160x160.
4. Save as WebP quality around 88.
5. Build a quick contact sheet or inspect with `view_image` before finalizing.

Example crop script:

```python
from pathlib import Path
from PIL import Image

source = Path(r"C:\path\to\equipment-sheet.png")
out_dir = Path(r"src/main/resources/static/images/equipment")
items = {
    "violence-lute.webp": (0, 0),
    "scratched-leather-shield.webp": (1, 0),
    "green-black-garb.webp": (0, 1),
    "green-feather-hat.webp": (1, 1),
}

image = Image.open(source).convert("RGB")
cell_w = image.width // 2
cell_h = image.height // 2

for filename, (col, row) in items.items():
    crop = image.crop((col * cell_w, row * cell_h, (col + 1) * cell_w, (row + 1) * cell_h))
    crop.resize((160, 160), Image.Resampling.LANCZOS).save(out_dir / filename, "WEBP", quality=88)
```

Use the bundled Python from `codex_app.load_workspace_dependencies` when `python` is not on PATH.

## Region And Submap Binding

NPCs are bound to regions through `npcs.json`:

```json
"region": "MORTEM_SELIUM"
```

NPCs are positioned inside their own submap through `mapPosition` in the same JSON object:

```json
"mapPosition": {
  "left": 60,
  "top": 190
}
```

The submap page uses `npcCatalog.inRegion(region.id)`, so the NPC card appears automatically when:

- The region enum exists.
- The route/submap exists.
- The NPC JSON uses the same `region`.
- The avatar path resolves to a static image.
- The NPC JSON has a `mapPosition` appropriate for that submap.

Coordinate rules:

- `left` moves the card horizontally; higher values move it right.
- `top` moves the card vertically; higher values move it down.
- Coordinates are percentages relative to the draggable map canvas, not viewport pixels.
- Fine tune by changing only `mapPosition` in `npcs.json`, then refreshing the submap.
- Avoid editing `.npc-marker-1`, `.npc-marker-2`, etc. for NPC placement. Those classes are only visual/fallback hooks and can accidentally affect the first NPC of every region.
- Add route assertions for the rendered inline style when a placement matters, for example `style="left: 60%; top: 190%"`.

NPC conversations inherit the region soundtrack from `ConversationPage`; do not add a separate NPC soundtrack unless the product requirement changes.

To reposition region pins on the main map, edit `RegionCatalog.kt` display coordinates. This is region work, not NPC work.

## UI Availability

After JSON and assets are correct:

- The submap renders the NPC card with avatar, name and location.
- The card links to `/conversation/<npc-id>`.
- The chat header shows the NPC avatar and display name.
- Clicking the chat avatar opens an NPC detail card using `summary`; this text should feel personal to the NPC, never like a repeated region description.
- The left panel shows NPC equipment.
- The right panel shows player state and equipment.

Avoid adding one-off UI branches for a specific NPC. Prefer catalog-driven data.

## Conversation, Memory, Trust, Lore And Combat

- Conversation memory is scoped by session and NPC id.
- `CharacterCreationService` initializes NPC state and equipment for every catalog NPC.
- `WorldStateEngine.selectNpc` validates the target NPC and alive state.
- `ConversationEngine` handles talk, attack, steal, trust context and narrative calls.
- Lore retrieval uses Markdown fragments filtered by `npcIds`, `visibility` and `minTrust`.
- Combat rules belong to the RPG engine. Lore may describe behavior, but cannot own mechanics.
- Theft/reward behavior must be deterministic backend logic. Lore may explain the object, not enforce ownership rules.

When a response quality issue appears, inspect both lore content and prompt/context construction. Do not expose RAG, indexing, memory mechanics or developer internals to the player.

## Validation

Run or add focused tests when adding a NPC:

- `NpcCatalogTest`: loads NPC, region, avatar, summary, life, attention, stats and equipment binding.
- `NpcCatalogTest`: loads independent `mapPosition` values and rejects out-of-range coordinates.
- `EquipmentCatalogTest`: loads items, validates category/slot compatibility and bonuses.
- Route/web tests such as `ReleaseRoutesTest`: submap contains the NPC card and `/conversation/<npc-id>` works.
- Equipment endpoint tests: `/api/session/{sessionId}/npc/{npcId}/equipment` returns the NPC loadout.
- Lore/prompt tests when adding strict behavior, item knowledge, or trust-gated secrets.

Always run:

```powershell
.\gradlew.bat test
```

Use `.\gradlew.bat build` when lore indexing or generated resources need broader verification.

## Common Mistakes

- Putting gameplay metadata in Markdown frontmatter instead of JSON.
- Forgetting `npcIds` in lore frontmatter, which prevents NPC-specific retrieval.
- Forgetting to mention equipped item names in lore, which makes the NPC answer weakly about its own items.
- Adding a new equipment category without `compatibleSlot()` mapping.
- Reusing an equipment id across NPCs.
- Saving icons outside `static/images/equipment` or avatars outside `static/images/npcs`.
- Using spaces, accents or uppercase letters in ids and filenames.
- Expecting the UI to show an NPC whose `region` does not match the current submap.
- Positioning NPCs by shared CSS marker classes such as `.npc-marker-1`; this can move NPCs in unrelated regions.
- Forgetting `mapPosition`, causing the NPC to use the default/fallback position instead of an intentional submap location.
- Forgetting `summary`, or writing a summary that describes only the region instead of the NPC.
- Changing prompts to enforce business rules instead of changing backend services.
- Forgetting that NPCs inherit region soundtrack.
- Not running tests after JSON edits; many mistakes are caught by catalog validation.
