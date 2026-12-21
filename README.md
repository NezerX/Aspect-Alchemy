# Aspect Alchemy

> A deep, logic-based potion-making mod for Minecraft (Fabric & NeoForge)

**Latest release:** [GitHub Releases](https://github.com/NezerX/Aspect-Alchemy/releases)

---

## Overview

Aspect Alchemy turns the vanilla **Water Cauldron** into a logic-based alchemy vessel. Place any Water Cauldron over a heat source (campfire, soul campfire, fire, soul fire, magma block, lava, or active Create blaze burner), toss or right-click up to 3 unique ingredients in, and brew custom potions, tipped arrows, and infused armor.

---

## Features

### Aspect Brewing System
- **Logic:** An effect manifests only if it appears in **at least 2 unique ingredients** (up to 3 per brew cycle).
- **Amplification:** 2 matching aspects → Level I; 3 → Level II; Level III requires a rare double-aspect reagent.
- **Full-Cauldron Completion:** Brews complete at `LEVEL == 3`; cold water cools unfinished brews by `60` ticks/level.
- **Container Returns:** Empty buckets, glass bottles, bowls, and crafting remainders return cleanly across RMB, Q-throw, and dispensers.
- **Smooth Transitions, Spills & Pistons:** Smooth color fading during boiling and dyeing; temporary water-like spills (`aspectalchemy:spilled_potion`) extinguish fire/campfires/candles, wash fragile blocks with drops, and stain adjacent dyeables on dye-only spills; pistons move active cauldrons atomically.

### Potion Neutralizer (Effect Neutralization)
The vanilla Brewing Stand is renamed to the **Potion Neutralizer** (searchable as `Brewing Stand` via subtitle tooltip, fueled by Blaze Powder):
- Completes in `200` ticks (10s), subtracting opposing effects level by level without adding new ones.
- Multi-use neutralizers lose `1` sip per cycle; recipient potions preserve `sips_left`.
- Furnace-like hopper routing: `UP` → slot `0`, sides → slots `2` / `4`, `DOWN` → smart extraction leaving partial flasks and unfinished brews inside.

### Multi-Use Fluid Bottles, Dyeing, Arrows & Automation
- **10 Multi-Use Fluid Bottles:** Small (2), Medium (3), and Large (4 sips) Water, Honey, and Milk bottles, plus fire-resistant **Large Lava Bottle** (4 sips, smelts `25` items/sip or `100` total in furnaces).
- **Uniform Controls:** **RMB** scoops/collects/drinks/uses (water/lava sources, cauldrons, beehives, cows/mooshrooms/goats, dirt → mud); **Shift + RMB** pours into cauldrons or places full `4/4` water sources, lava sources, or Honey Blocks.
- **Recipes:** Exact 4-sip `HoneyBlockBottleRecipe` (lowest-sip first) and shapeless `milk_bucket` → `milk_bottle_*` recipes.
- **Heat-Free Dye Cauldrons:** Dye plain water cauldrons without heat (~1s smooth fade) for armor, wool, terracotta, banners, candles, carpets, and shulker boxes.
- **6-Sided Dispensers:** Insert ingredients/dyes, fill/scoop water buckets, and bottle vanilla potions (comparator `1 → 2`).
- **Armor Infusion & Tipped Arrows:** Coat up to 32 arrows/level or infuse leather and animal armor (`LEVEL == 3`, -1 amplifier rule).

---

## Optional Integrations

| Mod | Integration |
|---|---|
| **Modonomicon** | *Alchemist's Field Guide* (5 locales) — starry constellation overview with progressive unlocks, 3D multiblocks, custom visual pages, and full-spread `5×5` aspect catalog (optional dependency). |
| **Jade** | Animated tinted `block/water_still` sprite bar with potion/OKLab dye name, volume, and `Boiling · %ds` countdown. |
| **Create** | `Item Drain` / `Spout` (`250 mB` / `20250` droplets per sip) and `#create:upright_on_belt` for all 16 bottles, plus cauldron fluid handling. |
| **Supplementaries / Amendments** | Universal `supplementaries:jar` RMB / `Shift + RMB` transfers (potions, water, honey, milk, lava), faucet potion support, and `overrideAmendments` / `cauldronDyeingMode` config parity. |

---

## Technical Information

| Property | Value |
|---|---|
| Minecraft Version | **26.4** (Java 25, Fabric & NeoForge) |
| Version | **2.3.0** |
| Dependencies | Architectury API 23.2.3, Fabric API (Fabric) |
| Configuration | `config/aspectalchemy.json` |
| Environment | Required on both Client and Server |

---

## Building from Source

```bash
./gradlew build
```

Compiled `.jar` files are placed in `fabric/build/libs/` and `neoforge/build/libs/`.

---

## Contributing

Contributions are welcome! Please fork the repository, create a feature branch, and submit a Pull Request. For bug reports, use the [GitHub Issues](https://github.com/NezerX/Aspect-Alchemy/issues) tab and include logs via Pastebin.

---

## License

This project is licensed under the **MIT License**. You are free to use the code with proper attribution.
