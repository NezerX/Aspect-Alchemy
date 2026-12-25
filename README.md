# Aspect Alchemy

> A deep, logic-based potion-making mod for Minecraft (Fabric & Forge)

**Latest release:** [GitHub Releases](https://github.com/NezerX/Aspect-Alchemy/releases)

---

## Overview

Aspect Alchemy is a Minecraft mod for **Fabric** and **Forge** (also available on newer Minecraft versions) that introduces a deep, logic-based potion-making system centered around the **Water Cauldron**, multi-use flasks, and the **Potion Neutralizer**.

---

## Features

### Aspect Brewing System

Every ingredient possesses hidden status effects known as **"aspects."** Players must combine ingredients to manifest these effects in a final brew.

- **Logic:** An effect is only added to the potion if it is present in **at least 2 different ingredients**.
- **Amplification:**
  - Effect appears in **2 ingredients** → Level I
  - Effect appears in **3 ingredients** → Level II
- **Capacity:** The Aspect Cauldron accepts up to **3 unique ingredients** per cycle.

---

## Mechanics

| Feature | Description |
|---|---|
| **Boiling** | Place a water cauldron over a heat source: `1×` (Fire, Campfire, Magma, or automatically in `ultraWarm` dimensions), `2×` (Soul Fire, Soul Campfire), or `3×` (Lava, Lava Cauldron). |
| **Visuals** | Water color dynamically blends based on the status effects of added ingredients; breaking clean full cauldrons in Survival drops source blocks. |
| **Absorption** | Players can stand inside the cauldron to apply effects instantly — no bottles needed. |
| **Compatibility** | Full support for Glass Bottles, Buckets, 6-sided Dispensers, and optional integrations for Modonomicon (**Biblos Alchemeia**), Jade, Amendments, Create 0.5.1, Supplementaries, EMI, JEI, REI, and KubeJS 6. |
| **Multi-Use Fluid Flasks** | 10 reusable flasks for Water, Honey, Milk, and Lava (`2`/`3`/`4` sips; Lava large-only, `5000` ticks/sip furnace fuel) with 3D held models (2D sprites in GUI/frames/ground). `RMB` scoops/uses/drinks; `Shift+RMB` pours or places `4`-sip blocks; `Left Alt + RMB` places up to `4` bottles on flat blocks. |
| **Insight & Bottle Enchantments** | `Potion of Insight` (`aspectalchemy:insight`, level-scaled Enchantment Table previews + bottom-up temporary catalog deciphering) and 4 bottle enchantments: `Capacity`, `Elongation`, `Frugality`, and `Quick Sip`. |
| **Biblos Alchemeia & Lecterns** | 12-node Modonomicon guidebook with `Ingredients ↔ Effects` reverse lookup, animated 3D book in hand, lectern placement with shared bookmark & live baked spreads, and floating cauldron signs while holding the book. |
| **Melee Tipped Arrows & Battle Oil** | Stab with tipped arrows (`2.0F` dmg, `4s` effect, `50%` plain arrow return) and coat swords/axes with brewed battle oil (up to `2` sips, blade bar, direct & Sweeping Edge hits). |
| **Creative Quality of Life** | `CreativePotionFilter` hides unobtainable vanilla potions across Creative tabs and EMI/JEI/REI sidebars, orders mod bottles beside vanilla counterparts, and adds a 4-size Creative potion picker. |
| **Potion Neutralizer** | Dedicated Brewing Stand workflow for level-by-level effect neutralization at `2×` speed with furnace-like hopper routing and reloadable opposing pairs. |
| **Heat-Free Dyeing & Flowing Spills** | Dye water cauldrons without heat with smooth color fades, plus flowing `1..8` sloped `spilled_potion` physics and dye staining. |

---

## Technical Information

| Property | Value |
|---|---|
| Mod Version | `2.5.0` |
| Minecraft Version | 1.20.1 |
| Mod Loaders | Fabric & Forge |
| Dependencies | Fabric API (Fabric) / Forge 47.3.0+ (Forge), Architectury API |
| Optional Integrations | Modonomicon (**Biblos Alchemeia**), Jade, Amendments, Create 0.5.1, Supplementaries, EMI, JEI, REI, KubeJS 6 |
| Environment | Required on both Client and Server |

---

## Installation

1. Ensure you have **Fabric Loader** or **Forge (47.3.0+)** installed for Minecraft **1.20.1**.
2. Download the matching **Aspect Alchemy `2.5.0`** `.jar` file from [Releases](https://github.com/NezerX/Aspect-Alchemy/releases).
3. Place the `.jar` file (plus **Architectury API**, and **Fabric API** on Fabric) into your `mods` folder.

---

## Building from Source

Clone the repository and run:

```bash
./gradlew build
```

The compiled `.jar` files will be located in `fabric/build/libs` and `forge/build/libs`.

---

## Planned Features

- [x] Configuration files for custom duration and amplifier rules
- [x] EMI / JEI / REI integration
- [x] Datapack & KubeJS 6 support for adding custom ingredient aspects and opposing pairs
- [ ] Aspect Lens for previewing brews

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
