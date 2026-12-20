# Aspect Alchemy

> A deep, logic-based potion-making mod for Minecraft (Fabric & NeoForge / Forge)

**Latest release:** [GitHub Releases](https://github.com/NezerX/Aspect-Alchemy/releases)

---

## Overview

Aspect Alchemy turns the vanilla **Water Cauldron** into a logic-based alchemy vessel. No separate cauldron block is required — place any Water Cauldron over a heat source (campfire, soul campfire, fire, soul fire, magma block, lava, or active Create blaze burner), toss or right-click up to 3 unique ingredients in, and brew custom potions, tipped arrows, and infused armor.

---

## Features

### Aspect Brewing System

Every ingredient holds hidden status effects called **"aspects."** Combine ingredients in a boiling vanilla Water Cauldron to manifest matching effects:

- **Logic:** An effect manifests only if it appears in **at least 2 ingredients**.
- **Amplification & Caps:**
  - **2 matching aspects** → Level I
  - **3 matching aspects** → Level II (cap for regular ingredients)
  - **Level III** → Requires a rare double-aspect ingredient (e.g., Echo Shard, Wither Rose, Torchflower, or Pitcher Plant)
- **Capacity:** Up to **3 unique ingredients** per brew cycle.
- **Full-Cauldron Completion:** Brewing completes only when the cauldron is full (`LEVEL == 3`); adding cold water cools unfinished brews by `60` ticks per level.
- **Container Returns:** Container ingredients (`Milk Bucket`, `Honey Bottle`, `Dragon's Breath`, vanilla stews/soups, and modded crafting remainders) return their empty containers on right-click, Q-throw, and dispenser insertion.
- **Smooth Transitions, Spills & Pistons:** Water color interpolates smoothly during boiling and dyeing; breaking a brewed or dyed cauldron releases a temporary water-like spill (extinguishing fire/campfires/candles, washing fragile blocks with drops, and staining adjacent dyeables for dye-only spills); pushing/pulling cauldrons with pistons preserves all contents and state.

### Potion Neutralizer (Effect Neutralization)

The vanilla Brewing Stand is renamed to the **Potion Neutralizer** (still searchable as `Brewing Stand` via its subtitle tooltip, fueled by Blaze Powder) and dedicated exclusively to neutralizing unwanted potion effects:

- **2× Speed & Level-by-Level Subtraction:** Completes in `200` ticks (10s), subtracting opposing effects level by level (e.g., Strength III + Weakness I → Strength II) — **never adds new effects**.
- **Exact 1-Sip Drain & Unstable Reactions:** Multi-use neutralizers in the right slot lose `1` sip per cycle; recipient potions in the left slot preserve their sips. Over-strong neutralizers or unmatched impurities generate instability, triggering up to 3 random ±1 shifts on remaining effects.
- **Standard pairs:** Speed ↔ Slowness, Strength ↔ Weakness, Instant Health ↔ Instant Damage, Night Vision ↔ Blindness, Haste ↔ Mining Fatigue, Luck ↔ Unluck, Levitation ↔ Slow Falling.
- **Soft pairs:** Wither ↔ Regeneration, Poison ↔ Regeneration.

### Bathing, Multi-Use Bottles, Arrows, Dyeing & Automation

| Feature | Description |
|---|---|
| **Bathing** | Players standing inside a brewed cauldron stack effect duration (`+15s/s`, up to 3 min) with gradual water drain. Mobs receive refreshing effects without draining water. Instant effects drain 1 level per pulse on players. |
| **Multi-Use Potion & Fluid Bottles** | Reinforced Small (2), Medium (3), and Large (4 sips) flasks hold potions, **Water**, **Honey**, **Milk**, and fire-resistant **Lava** (Large only). Uniform controls: **RMB** scoops/collects/drinks/uses (beehives, cows/goats, dirt → mud); **Shift + RMB** pours into cauldrons or places full `4/4` water/lava sources or Honey Blocks. Includes exact 4-sip Honey Block crafting, Milk Bucket → Milk Bottle recipes, and per-sip Large Lava Bottle furnace fuel (`25` items/sip, `100` total). |
| **Tipped Arrows** | Right-click or drop regular arrows into a brewed cauldron to tip up to 32 arrows per water level (configurable). |
| **Heat-Free Dye Cauldrons** | Right-click or throw dyes into plain Water Cauldrons without heat (~1s smooth fade) to mix colors and dye armor, wool, terracotta, banners, candles, carpets, and shulker boxes. |
| **Vanilla Automation** | 6-sided **Dispensers** load ingredients/dyes, fill/scoop water buckets, and bottle vanilla potions (supporting the timer-free comparator `1 → 2` trick). **Potion Neutralizers** use furnace-like hopper sides with smart bottom extraction, furnaces accept `lava_bottle_large` via hoppers, and **Pistons** move active cauldrons atomically. |

### Armor Infusion

- Infuse **player leather armor** and **dyeable animal armor** (`minecraft:leather_horse_armor`, `minecraft:wolf_armor`, plus an extensible `aspectalchemy:infusible_animal_armor` item tag supporting newer armor such as nautilus armor).
- **Requires a full cauldron (`LEVEL == 3`)** and **consumes all 3 levels** at once, tinting the armor to match the brew.
- Applies the **-1 potency rule** (requires Level II+ non-instant effects: Level II → I, Level III → II).
- Effects refresh periodically with subtle/hidden particles on both players and armored mobs (`EquipmentSlot.BODY`).

### Data-Driven Aspects & Discovery System

- **Datapack Aspects:** Define or override ingredient aspects via `data/<namespace>/aspects/*.json` (supporting item tags), reload live with `/reload`, and sync automatically S2C to clients.
- **Unified Discovery Storage:** Stored in `DiscoverySavedData` (overworld `SavedData`) with automatic legacy advancement migration.
- **Unlock Progression:** First aspect unlocks on item pickup. Brewing unlocks effects manifested in the final potion directly, or unlocks the next unknown aspect from top to bottom when the last (or a matched) aspect is already known.
- **Feedback:** Advancement-style toast notifications on new unlocks and gold `!` badges on unseen entries in the Patchouli guidebook catalog (cleared when hovered).
- **Admin Commands:** `/aspectalchemy discovery grant|revoke|reset`.

---

## Optional Integrations

| Mod | Integration |
|---|---|
| **Patchouli** | *Alchemist's Guide* (5 locales) covering cauldron basics, tipped arrows, armor infusion, effect neutralization, equipment crafting, multi-use fluid bottles, vanilla automation, and a dynamic ingredient catalog with `!` unseen badges. |
| **Jade** | Animated RGB-tinted `water_still` fluid bar with dynamic potion/dye name & volume, single-row `ingredients \| effects` layout, and a live `Boiling · Xs` countdown timer. |
| **Create** | Heated Blaze Burners as cauldron heat sources, cauldron pipe/tank integration, `#create:upright_on_belt`, and `Item Drain` / `Spout` support (`250 mB` / `20250` droplets per sip) for all 16 multi-use bottles. |
| **Supplementaries / Amendments** | Universal `supplementaries:jar` RMB / Shift+RMB transfer for potions, water, honey, milk, and lava; faucet potion draining/filling; soap cleaning; and configurable Amendments override/yield parity (`overrideAmendments` & `cauldronDyeingMode` in `config/aspectalchemy.json`). |

---

## Technical Information

| Property | Value |
|---|---|
| Minecraft Versions & Loaders | **1.21.1** (Fabric & NeoForge) · **26.4** (Fabric & NeoForge) · **1.20.1** (Fabric & Forge) |
| Dependencies (1.21.1) | Architectury API 13.0.8, Fabric API (Fabric) |
| Configuration | `config/aspectalchemy.json` |
| Environment | Required on both Client and Server |

---

## Installation

1. Install **Fabric Loader** (+ **Fabric API**) or **NeoForge** / **Forge** for your Minecraft version, along with **Architectury API**.
2. Download the matching **Aspect Alchemy** `.jar` from [Releases](https://github.com/NezerX/Aspect-Alchemy/releases).
3. Place the `.jar` files into your `mods` folder.

---

## Building from Source

Clone the repository and run:

```bash
./gradlew build
```

Compiled `.jar` files are placed in `fabric/build/libs/` and `neoforge/build/libs/`.

---

## Contributing

Contributions are welcome! Please follow these steps:

1. **Fork** the repository.
2. Create a **feature branch**.
3. Submit a **Pull Request** with a detailed description of your changes.

> For bug reports, please use the [GitHub Issues](https://github.com/NezerX/Aspect-Alchemy/issues) tab and include logs via Pastebin.

---

## License

This project is licensed under the **MIT License**.
You are free to use the code with proper attribution.
