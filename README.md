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
| **Boiling** | Place a water cauldron over a heat source: `1×` (Fire, Campfire, Magma), `2×` (Soul Fire, Soul Campfire), or `3×` (Lava, Lava Cauldron). |
| **Visuals** | Water color dynamically blends based on the status effects of added ingredients. |
| **Absorption** | Players can stand inside the cauldron to apply effects instantly — no bottles needed. |
| **Compatibility** | Full support for Glass Bottles, Buckets, 6-sided Dispensers, and optional integrations for Modonomicon, Jade, Amendments, Create 0.5.1, and Supplementaries. |
| **Multi-Use Fluid Flasks** | 10 reusable flasks for Water, Honey, Milk, and Lava (`2`/`3`/`4` sips; Lava large-only, `5000` ticks/sip furnace fuel). `RMB` scoops/uses/drinks; `Shift+RMB` pours or places full `4/4` blocks. |
| **Potion Neutralizer** | Dedicated Brewing Stand workflow for level-by-level effect neutralization at `2×` speed with furnace-like hopper routing. |
| **Heat-Free Dyeing & Spills** | Dye water cauldrons without heat, smoothly fading colors, plus temporary `spilled_potion` physics and dye staining. |

---

## Technical Information

| Property | Value |
|---|---|
| Mod Version | `2.4.0` |
| Minecraft Version | 1.20.1 |
| Mod Loaders | Fabric & Forge |
| Dependencies | Fabric API (Fabric) / Forge 47.3.0+ (Forge), Architectury API |
| Optional Integrations | Modonomicon, Jade, Amendments, Create, Supplementaries |
| Environment | Required on both Client and Server |

---

## Installation

1. Ensure you have **Fabric Loader** or **Forge (47.3.0+)** installed for Minecraft **1.20.1**.
2. Download the matching **Aspect Alchemy `2.4.0`** `.jar` file from [Releases](https://github.com/NezerX/Aspect-Alchemy/releases).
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

- [ ] Configuration files for custom duration and amplifier rules
- [ ] EMI / JEI / REI integration
- [ ] Datapack support for adding custom ingredient aspects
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
