# Aspect Alchemy

> A deep, logic-based potion-making mod for Minecraft (Fabric & NeoForge)

**Latest release:** [GitHub Releases](https://github.com/NezerX/Aspect-Alchemy/releases)

---

## Overview

Aspect Alchemy turns the vanilla **Water Cauldron** into a logic-based alchemy vessel. Place any Water Cauldron over a heat source (campfire, soul campfire, fire, soul fire, magma block, lava, or active Create blaze burner), toss or right-click up to 3 unique ingredients in, and brew custom potions, tipped arrows, and infused armor.

---

## Features

### Aspect Brewing System
- **Logic:** An effect manifests only if it appears in **at least 2 unique ingredients** (up to 3 per brew cycle; `76` unique items in the default `26.4` roster, incl. `freezing`, `breath_of_the_nautilus`, and `insight`).
- **Amplification:** 2 matching aspects → Level I; 3 → Level II; Level III requires a rare double-aspect reagent.
- **World Heat & Source Drops:** Heat scales `1×` (fire/campfire/magma/blaze burner/`ultraWarm` dimensions), `2×` (soul fire/soul campfire), and `3×` (lava/lava cauldron). Full clean water/lava cauldrons release source blocks when broken in survival.
- **Container Returns, Spills & Pistons:** Empty containers return cleanly across RMB, Q-throw, and dispensers; flowing `1..8` `aspectalchemy:spilled_potion` extinguishes fire, washes fragile blocks, and stains dyeables; pistons move active cauldrons atomically.

### Insight, Enchantments, Battle Oil & Melee Tipped Arrows
- **Potion of Insight (`aspectalchemy:insight`):** Level-scaled Enchantment Table preview (vanilla clue + `insightLevel` extra traits in cyan) and bottom-up temporary deciphering in the Aspect Catalog.
- **4 Bottle Enchantments:** `Capacity`, `Elongation`, `Frugality`, and `Quick Sip` apply across all 16 multi-use bottles and lifecycles (cauldrons, furnaces, neutralizers, crafting, Create, Supplementaries).
- **Battle Oil & Melee Tipped Arrows:** Coat weapons via cauldron or crafting table (oil bar above durability, blade particles, `4s` strikes, Sweeping Edge wear); LMB poke with `Items.TIPPED_ARROW` deals `2.0F` dmg with `4s` effects and `50%` plain arrow return (bow shots stay `1/8`).

### Potion Neutralizer (Effect Neutralization)
The vanilla Brewing Stand is renamed to the **Potion Neutralizer** (searchable as `Brewing Stand` via subtitle tooltip, fueled by Blaze Powder):
- Completes in `200` ticks (10s), subtracting opposing effects level by level without adding new ones.
- Multi-use neutralizers lose `1` sip per cycle; recipient potions preserve `sips_left`.
- Furnace-like hopper routing: `UP` → slot `0`, sides → slots `2` / `4`, `DOWN` → smart extraction leaving partial flasks and unfinished brews inside.

### Multi-Use Fluid Bottles, Placed Bottles, Dyeing & Automation
- **10 Multi-Use Fluid Bottles:** Small (2), Medium (3), and Large (4 sips) Water, Honey, and Milk bottles, plus fire-resistant **Large Lava Bottle** (4 sips, smelts `25` items/sip or `100` total in furnaces), with brightened 2D overlays and 3D in-hand `bottle3d` models.
- **Uniform Controls & Placement:** **RMB** scoops/collects/drinks/uses (water/lava sources, cauldrons, beehives, cows/mooshrooms/goats, dirt → mud); **Shift + RMB** pours or places full `4/4` sources/Honey Blocks; **`Left Alt + RMB`** places up to 4 bottles on a block (with `LAVA_COUNT` light `12..15`).
- **Recipes:** Exact 4-sip `HoneyBlockBottleRecipe` (lowest-sip first) and shapeless `milk_bucket` → `milk_bottle_*` recipes.
- **Heat-Free Dye Cauldrons & 6-Sided Dispensers:** Dye plain water cauldrons without heat (~1s smooth fade); dispensers insert ingredients/dyes, fill/scoop water buckets, and bottle vanilla potions (comparator `1 → 2`).
- **Creative UX:** Filtered `FOOD_AND_DRINKS`/`COMBAT`/`SEARCH` tabs with a contextual 4-size Creative potion picker.

---

## Optional Integrations

| Mod | Integration |
|---|---|
| **Modonomicon** | **Biblos Alchemeia** (5 locales, 12 entries) — starry constellation overview, 3D in-hand/lectern book with live baked spreads, floating cauldron signs, progressive unlocks, `Effects` reverse-lookup catalog, and 3D multiblocks. |
| **JEI / REI** | Bidirectional `Aspects`, dynamic `Cauldron Brewing`, `Potion Neutralizer`, `Honey Block`, `Weapon Oil`, `CatalogHoverState` `R`/`U`, filtered sidebar, and potion subtype isolation (`EMI` & `KubeJS` deferred until `26.4` builds exist). |
| **Jade** | Animated tinted `block/water_still` sprite bar with potion/OKLab dye name, volume, and `Boiling · %ds` countdown. |
| **Create** | `Item Drain` / `Spout` (`250 mB` / `20250` droplets per sip) and `#create:upright_on_belt` for all 16 bottles, plus cauldron fluid handling. |
| **Supplementaries / Amendments** | Universal `supplementaries:jar` RMB / `Shift + RMB` transfers (potions, water, honey, milk, lava), faucet potion support, and `overrideAmendments` / `cauldronDyeingMode` config parity. |

---

## Technical Information

| Property | Value |
|---|---|
| Minecraft Version | **26.4** (Java 25, Fabric & NeoForge) |
| Version | **2.5.0** |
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
