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
- **Full-Cauldron Completion:** Brewing completes only when the cauldron is full (`LEVEL == 3`).
- **Smooth Transitions & Pistons:** Water color interpolates smoothly when adding a new ingredient to an already brewed cauldron, and pushing/pulling cauldrons with pistons preserves all contents and brew state.

### Effect Neutralization

Right-click a brewed Water Cauldron with **exactly 1 bottle** of a vanilla potion carrying an opposing effect to purify the brew:

- Consumes 1 potion into an empty Glass Bottle without increasing the cauldron's water level.
- Removes only the matching opposing effect(s) — **never adds new effects**.
- Plays a fizz sound with smoke/steam particles and persists across saves/reloads.
- **Standard pairs:** Speed ↔ Slowness, Strength ↔ Weakness, Instant Health ↔ Instant Damage, Night Vision ↔ Blindness, Haste ↔ Mining Fatigue, Luck ↔ Unluck, Levitation ↔ Slow Falling.
- **Soft pairs:** Wither ↔ Regeneration, Poison ↔ Regeneration.

### Bathing, Bottles, Arrows & Dyeing

| Feature | Description |
|---|---|
| **Bathing** | Players standing inside a brewed cauldron stack effect duration (`+15s/s`, up to 3 min) with gradual water drain. Mobs receive refreshing effects without draining water. Instant effects drain 1 level per pulse on players. |
| **Multi-Use Bottles** | Craftable Small, Medium, and Large Alchemical Bottles hold multiple sips from a single potion brew. |
| **Tipped Arrows** | Right-click or drop regular arrows into a brewed cauldron to tip up to 32 arrows per water level (configurable). |
| **Dye Cauldrons** | Load dyes into plain Water Cauldrons to mix colors and dye armor, wool, terracotta, banners, candles, carpets, and shulker boxes (automatically defers to Amendments when installed). |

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
| **Patchouli** | *Alchemist's Guide* covering cauldron basics, tipped arrows, armor infusion, effect neutralization, equipment crafting, and a dynamic ingredient catalog with `!` unseen badges. |
| **Jade** | Shows boiling status, full-cauldron prompt, loaded ingredients, dye hex swatch, and active effects with icons and Roman numerals. |
| **Create** | Supports heated Blaze Burners as cauldron heat sources and potion fluid pipe/tank integration. |
| **Supplementaries / Amendments** | Faucet potion draining/filling, soap cauldron cleaning, and automatic dyeing compat mode (`AUTO` / `ENABLED` / `DISABLED` in `config/aspectalchemy.json`). |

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
