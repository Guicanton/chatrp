---
name: ChatRP
description: A modern RPG conversation interface where AI narration feels like a living fantasy encounter.
colors:
  charcoal: "#211d19"
  ink: "#31271f"
  gold: "#c8943b"
  amber: "#e1b768"
  paper: "#f7efe0"
  paper-strong: "#fff8ea"
  moss: "#405142"
  wine: "#7e2f25"
  parchment-ground: "#eee1c8"
  parchment-light: "#f4ead7"
  parchment-mid: "#d9c39b"
  royal-blue: "#234870"
  attack-warm: "#b65335"
  oak-hover: "#3a2d22"
typography:
  display:
    fontFamily: "Georgia, Times New Roman, serif"
    fontSize: "clamp(2.2rem, 7vw, 4.7rem)"
    fontWeight: 700
    lineHeight: 0.96
    letterSpacing: "normal"
  headline:
    fontFamily: "Georgia, Times New Roman, serif"
    fontSize: "clamp(2rem, 5vw, 3.8rem)"
    fontWeight: 700
    lineHeight: 0.96
  title:
    fontFamily: "Segoe UI, Trebuchet MS, sans-serif"
    fontSize: "1.15rem"
    fontWeight: 700
    lineHeight: 1.25
  body:
    fontFamily: "Segoe UI, Trebuchet MS, sans-serif"
    fontSize: "1rem"
    fontWeight: 400
    lineHeight: 1.6
  label:
    fontFamily: "Segoe UI, Trebuchet MS, sans-serif"
    fontSize: "0.78rem"
    fontWeight: 800
    lineHeight: 1.2
    letterSpacing: "0.12em"
rounded:
  xs: "4px"
  sm: "6px"
  md: "8px"
  lg: "12px"
  panel: "14px"
  modal: "18px"
  pill: "999px"
spacing:
  xs: "4px"
  sm: "8px"
  md: "12px"
  lg: "16px"
  xl: "18px"
  xxl: "24px"
  panel: "clamp(22px, 5vw, 48px)"
components:
  button-primary:
    backgroundColor: "{colors.charcoal}"
    textColor: "{colors.paper-strong}"
    rounded: "{rounded.pill}"
    padding: "0 22px"
    height: "48px"
  button-primary-hover:
    backgroundColor: "{colors.oak-hover}"
    textColor: "{colors.paper-strong}"
    rounded: "{rounded.pill}"
  button-danger:
    backgroundColor: "{colors.wine}"
    textColor: "{colors.paper-strong}"
    rounded: "{rounded.pill}"
    padding: "0 16px"
  field-input:
    backgroundColor: "{colors.paper-strong}"
    textColor: "{colors.ink}"
    rounded: "{rounded.sm}"
    padding: "0 14px"
    height: "48px"
  journal-panel:
    backgroundColor: "{colors.paper}"
    textColor: "{colors.ink}"
    rounded: "{rounded.panel}"
    padding: "{spacing.panel}"
  message-player:
    backgroundColor: "#ead39d"
    textColor: "{colors.ink}"
    rounded: "{rounded.md}"
    padding: "14px 16px"
  message-npc:
    backgroundColor: "{colors.paper-strong}"
    textColor: "{colors.ink}"
    rounded: "{rounded.md}"
    padding: "14px 16px"
---

# Design System: ChatRP

## 1. Overview

**Creative North Star: "The Living Journal".**

ChatRP should feel like an ancient journal rendered through a disciplined modern product interface. The user is not managing AI, RAG, prompts, chunks, or diagnostics; they are entering a fragile RPG timeline where conversation, combat, theft, equipment, trust, and lore feel like one continuous encounter.

The system uses fantasy materials without becoming ornamental theater. Parchment, ink, wine, moss, gold, map haze, serif titles, and journal panels create atmosphere, while restrained spacing, clear grids, readable sans-serif body text, and consistent controls keep it usable as a product. Mystery is allowed; confusion is not.

It explicitly rejects the product's anti-references: it must not look like a technical AI/RAG panel, generic game launcher, sci-fi neon interface, overdecorated medieval website, or theme-heavy app that sacrifices legibility.

**Key Characteristics:**
- Warm parchment surfaces with dark ink and sparse gold emphasis.
- Product-like structure: predictable controls, sticky panels, clear feedback cards.
- Fantasy tone reserved for titles, states, map context, and narrative moments.
- Gameplay consequences expressed through structured visual summaries, not raw mechanics.
- Technology hidden from player-facing UI.

## 2. Colors

The palette is a restrained fantasy-product system: parchment and ink carry the app, gold marks attention, wine marks danger, moss marks grounded state, and blue appears only as rare item flavor.

### Primary
- **Charcoal Ink**: Primary action and deep UI color. Use for main buttons, strong headings, and high-emphasis text.
- **Sealed Gold**: Primary accent. Use for eyebrows, item emphasis, borders on important cards, and subtle focus/hover moments. Keep it sparse.

### Secondary
- **Oath Wine**: Danger, attack, player damage, active attack mode, and death-state emphasis. This is a consequence color, not decoration.
- **Moss Ground**: Safe readiness, quiet state text, and grounded positive feedback.

### Tertiary
- **Rare Blue**: Reserved for rare equipment borders/backgrounds. Do not promote it into navigation or primary actions.
- **Attack Ember**: Used only inside life and damage gradients where physical harm needs warmth.

### Neutral
- **Parchment Ground**: Body background and base environmental field.
- **Parchment Light**: Atmospheric radial background highlight.
- **Parchment Mid**: Ambient map/journal depth layer.
- **Paper**: Panel and card body surface.
- **Strong Paper**: Message surfaces and high-readability fields.
- **Ink**: Main body text, labels, and readable UI copy.

### Named Rules
**The Gold Is Earned Rule.** Gold is not decoration. Use it for state, hierarchy, rarity, or navigation focus; if everything glows gold, nothing matters.

**The Consequence Color Rule.** Wine belongs to attack, damage, death, active aggression, and failed theft. Never use it as a casual accent.

## 3. Typography

**Display Font:** Georgia with Times New Roman fallback.
**Body Font:** Segoe UI with Trebuchet MS fallback.
**Label/Mono Font:** Segoe UI for product labels; code snippets inherit compact inline styling when needed.

**Character:** The pairing is journal-like but product-safe. Serif is reserved for world titles and major narrative moments; the sans-serif carries all controls, labels, stats, forms, and long text so the interface remains readable.

### Hierarchy
- **Display** (700, `clamp(2.2rem, 7vw, 4.7rem)`, 0.96): Character creation and NPC hub page titles.
- **Headline** (700, `clamp(2rem, 5vw, 3.8rem)`, 0.96): Conversation NPC title and high-emphasis modal titles.
- **Title** (700, `1.15rem`, 1.25): NPC card names and compact card headings.
- **Body** (400, `1rem`, 1.6): Narrative messages, descriptions, helper copy, and markdown prose. Keep prose near 65-75ch when possible.
- **Label** (800, `0.78rem`, `0.12em`, uppercase): Eyebrows, panel headers, item metadata, stat labels, and combat result labels.

### Named Rules
**The Serif Has Meaning Rule.** Use Georgia only for world identity, NPC names, death, loot, and high-stakes headings. Never use decorative serif treatment on buttons, labels, or dense stats.

**The Label Must Still Read Rule.** Uppercase labels may be tracked, but they must stay short and high contrast. If a label wraps awkwardly, rewrite it before shrinking it.

## 4. Elevation

The system uses a hybrid of tonal layering and soft shadows. Panels feel like translucent journal leaves over a map-like environment; cards sit above panels through low-contrast borders and restrained ambient shadows. Elevation should separate interaction layers, not create glossy floating tiles.

### Shadow Vocabulary
- **Panel Ambient** (`0 26px 80px rgba(20, 16, 12, 0.28)`): Main journal panels and screen containers.
- **Card Low** (`0 10px 28px rgba(49, 39, 31, 0.1)`): Chat messages and feedback cards.
- **Card Medium** (`0 14px 36px rgba(49, 39, 31, 0.12)`): NPC cards and interactive cards over the map.
- **Control Lift** (`0 10px 24px rgba(33, 29, 25, 0.16)`): Primary action buttons.
- **Death Deep** (`0 30px 90px rgba(0, 0, 0, 0.42)`): Timeline-ended card only.

### Named Rules
**The Journal Layer Rule.** Large surfaces may blur and layer softly; small controls should stay crisp. Do not turn every card into glass.

**The Shadow Has A Job Rule.** Shadows communicate hierarchy or consequence. If removing a shadow does not reduce clarity, remove it.

## 5. Components

### Buttons
- **Shape:** Pill by default for primary actions (`999px`), square-free and tactile.
- **Primary:** Charcoal background, strong paper text, `48px` minimum height, `0 22px` padding, bold label.
- **Hover / Focus:** Hover lifts `-1px` and warms to oak. Focus should remain visible through outline or clear border contrast.
- **Mode / Attack:** Mode buttons live inside a segmented pill. Active attack uses a wine gradient and white text.
- **Disabled:** Opacity drops to `0.48`; disabled controls must not imply readiness.

### Chips
- **Style:** Rarity and metadata chips are textual: uppercase, compact, high-weight labels.
- **State:** Rarity uses color-coded border/background. Common stays neutral; uncommon moss; rare blue; epic wine; legendary gold.

### Cards / Containers
- **Corner Style:** Main panels use `14px`; cards use `8px` to `12px`; death uses `18px`.
- **Background:** Journal panels combine semi-transparent paper gradients and blur. Standard cards use strong paper or translucent white.
- **Shadow Strategy:** Use Card Low for messages, Card Medium for map/NPC cards, Panel Ambient for screen containers.
- **Border:** Borders are thin and low contrast. Avoid thick colored side stripes.
- **Internal Padding:** Messages use `14px 16px`; equipment cards use `12px`; major panels use responsive clamp padding.

### Inputs / Fields
- **Style:** Light paper background, dark ink text, subtle outline or border, compact radius for creation fields and full pill for chat input.
- **Focus:** Gold-tinted outline. Focus must be visible against parchment backgrounds.
- **Error / Disabled:** Errors should use narrative copy plus state color. Disabled should reduce opacity and cursor affordance.

### Navigation
- **Style:** The floating map nav is a compact pill, fixed at top-right, with paper translucency, small uppercase label, and subtle shadow.
- **Hover:** Slight lift and stronger gold border, never a large color fill.
- **Mobile:** Remains visible but compact; avoid duplicating navigation buttons.

### Journal Panel
The signature container. It is parchment-toned, lightly translucent, softly blurred, bordered, and lifted. It should make the app feel like reading a living journal through modern software, not like a medieval website.

### NPC Card
NPC cards are compact path choices. They use a portrait mark, title, location, and short action label. Hover should feel like selecting a path on the map: lift slightly, warm the paper, and show gold border emphasis.

### Equipment Card
Equipment cards are textual item objects, not inventory thumbnails. They show slot/category, item name, description, rarity, and optionally steal/equipment bonus actions. Rarity is visible through color but never color-only; text must still name the rarity.

### Combat And Theft Result
Combat and theft summaries use structured stat tiles. They must always make the result readable at a glance: damage caused, damage suffered, enemy life, player life, result, slot, and state. Never collapse mechanics into a single narrative paragraph when a summary is available.

### Life Bar
The life bar is compact and functional. Use wine-to-amber fill, muted track, and text `current / 20`. Do not rely on the fill alone; always show the numeric value.

### Death Card
Death is the one allowed dramatic modal-like moment. It uses charcoal/wine depth, strong paper text, and a clear restart button. Keep the copy short and final.

## 6. Do's and Don'ts

### Do:
- **Do** keep UI technology silent. Player-facing screens must not expose chunks, embeddings, reindex, prompts, backend, LLM, diagnostics, or file paths.
- **Do** use gold sparingly for attention, rarity, focus, and hierarchy.
- **Do** keep narrative text readable with strong ink contrast and comfortable line height.
- **Do** separate consequences into structured result cards for combat, theft, death, and loot.
- **Do** preserve the three-screen rhythm: character creation, NPC map selection, conversation.
- **Do** make equipment and stats sticky or nearby when they affect decisions.
- **Do** honor reduced motion; transitions should communicate state and stay brief.

### Don't:
- **Don't** make the product look like painel tecnico de IA, painel de RAG, playground de prompt, dashboard de diagnostico, or ferramenta de indexacao.
- **Don't** make it look like launcher generico de game, interface sci-fi neon, template medieval decorativo demais, or site de fantasia carregado de ornamentos.
- **Don't** use medieval decoration at the expense of legibility.
- **Don't** use wine as a generic accent. Wine means danger or consequence.
- **Don't** add thick side-stripe card accents, gradient text, glassmorphism as default, or repeated decorative card grids.
- **Don't** show raw mechanical/prompt text in NPC narration.
- **Don't** duplicate navigation controls for the same action on the same screen.
