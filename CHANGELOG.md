# Changelog

## Aspect Alchemy 2.2.0 (Minecraft 1.20.1)

### Added
- **Brewing Stand Potion Neutralizer**: Dedicated the vanilla Brewing Stand (fueled by Blaze Powder) exclusively to effect neutralization with a minimalist custom GUI (`neutralizer_stand.png`), suppressing vanilla bubbles and vertical arrows while adding a horizontal right-to-left progress bar.
- **2× Neutralization Speed**: Neutralization completes in `200` ticks (10 seconds per cycle) while keeping smooth progress bar scaling.
- **Level-by-Level Neutralization & Unstable Reactions**: Added symmetric opposing effect pairs (7 standard pairs plus soft pairs `wither ↔ regeneration` and `poison ↔ regeneration`). Over-strong neutralizers or unmatched impurity effects generate instability, triggering up to 3 random ±1 shifts on remaining effects with smoke, witch particles, and deeper audio cues.
- **Exact 1-Sip Drain**: Multi-use potion neutralizers in the right slot lose exactly 1 sip per cycle and remain reusable until depleted (`0` sips), returning their empty flask afterward. Recipient potions preserve `AspectSips`/`AspectMaxSips` and clear cleanly when no effects remain.
- **Smooth Cauldron Color Transitions**: Water color now smoothly interpolates from the previous/biome color to the target brew color as `heatTicks` progresses, synced to clients during boiling.
- **Piston State Preservation**: Moving water cauldrons with pistons preserves and relocates their saved brew/dye state without premature removal packets or ticking `Blocks.MOVING_PISTON`.
- **Milk Bucket Return**: Adding a milk bucket to a cauldron now returns an empty bucket on both right-click (respecting creative mode) and thrown item consumption.
- **Full-Cauldron & Horse Armor Infusion**: Armor infusion now requires a full cauldron (`LEVEL == 3`), consumes all 3 levels, and supports leather armor, leather horse armor, and `#aspectalchemy:infusible_animal_armor` items on horses (no wolf armor on 1.20.1).
- **Discovery Polish**: Added top-down fallback aspect discovery (`unlockNextUnknownFromTop`), advancement-style aspect discovery toasts, and unseen `!` badges in the Patchouli catalog.
- **Localization & Guidebook**: Added `neutralization.json` across all 5 locales (`en_us`, `ru_ru`, `de_de`, `es_es`, `pt_br`) plus translations for the neutralizer screen, discovery toast, and full-cauldron armor infusion hint.
- **Forward Compatibility**: Added common/Forge tag aspect definitions (`c:*` / `forge:*`) and quiet `DEBUG` skipping for missing items, empty tags, and unknown effects, plus conditional `alchemical_gunpowder_small.json` recipes.

### Changed
- Renamed `block.aspectalchemy.aspect_empty_cauldron` and `block.aspectalchemy.aspect_cauldron` to **Water Cauldron** (and localized equivalents) across all 5 locales.
- Removed legacy cauldron-based neutralization in favor of the dedicated Brewing Stand workflow.
