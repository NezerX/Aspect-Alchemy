# Changelog

## Aspect Alchemy 2.4.0 (Minecraft 1.20.1)

### Added
- **Modonomicon Guidebook Migration**: Replaced Patchouli with **Modonomicon** (`1.79.3`, strictly optional at runtime across Fabric & Forge). Preserved `aspectalchemy:alchemists_guide` item ID and recipe; added localized actionbar fallback (`message.aspectalchemy.modonomicon_missing`) when Modonomicon is not installed.
- **Starry Constellation Tree & Custom Visual Pages**: Rebuilt the guide with 10 entries (`intro`, `discovery`, `list`, `tipped_arrows`, `armor_infusion`, `flask_craft`, `fluid_flasks`, `bathing_dyeing`, `neutralization`, `automation`) on a midnight starry-sky parallax canvas with custom node frames, 3 detached left-column nodes (`tipped_arrows`, `armor_infusion`, `bathing_dyeing` at `x = -3`), and an optional twinkling-stars mixin (`@Pseudo`, `require = 0`, `JAVA_17`, scoped strictly to `aspectalchemy:alchemists_guide`).
- **16 Custom Visual Pages & 3 Interactive Multiblocks**: Added live 3D tinted cauldron previews (`drawTintedCauldron3D`), Tier I–III brewing examples (unlocking Tier I aspects on view via allowlisted C2S packet `aspectalchemy:discover_guide_example`), full-spread `5×5` + `5×5` Aspect Catalog (frozen open-time sort, 3 discovery states, golden unseen `!` badges, Standard Galactic Alphabet `minecraft:alt` cipher tooltips), icon-only opposing pairs, bathing/dyeing, arrow tipping, armor infusion (leather armor and `minecraft:leather_horse_armor` only — no wolf armor on `1.20.1`), bottle crafting, honey-block crafting, and dispenser/hopper setups, plus 3 multiblocks (`boiling_cauldron`, `dispenser_cauldron`, `neutralizer_hoppers`).
- **Progressive Silent Unlocks**: Added 3 hidden advancements under `data/aspectalchemy/advancements/guide/` (`picked_ingredient`, `brewed_potion`, `found_neutralizer`) that silently reveal guide nodes as players progress.
- **Heat Speed Multipliers & Lava Cauldron**: Brewing speed beneath a water cauldron now scales by heat source: **`1×`** (Fire, lit Campfire, Magma Block, active Create blaze burner), **`2×`** (Soul Fire, lit Soul Campfire), and **`3×`** (Lava, **Lava Cauldron**). Updated `CauldronBasicsPageRenderer`, `CauldronClientEffects`, and Jade 11 `AspectCauldronProvider` countdowns to reflect live heat speed.
- **5-Locale Synchronization**: Updated `en_us`, `ru_ru`, `de_de`, `es_es`, and `pt_br` with all 103 finalized guidebook & fallback message keys.

### Changed
- Removed Patchouli dependencies, metadata, Java compatibility classes, and book assets completely across `:common`, `:fabric`, and `:forge`.
- Scoped external Maven repositories cleanly and updated `publishMods` dependencies to optional `modonomicon` and `jade`.
- **CI Workflows**: Added Gradle caching to `.github/workflows/build.yml` and `release.yml` while keeping JDK 17 + 21 (`--release 17` compilation on Gradle 8.14), and ignored release tags in `build.yml` to avoid duplicate runs.

## Aspect Alchemy 2.3.0 (Minecraft 1.20.1 — Fabric & Forge)

### Added
- **10 Multi-Use Fluid Bottles**: Added `water_bottle_{small,medium,large}` (2/3/4 sips; extinguishes fire), `honey_bottle_{small,medium,large}` (2/3/4 sips; restores hunger and clears Poison), `milk_bottle_{small,medium,large}` (2/3/4 sips; clears active effects), and `lava_bottle_large` (4 sips, fire-resistant; burns/damages on drink, not recommended!). Supports milking cows, mooshrooms, and goats, collecting honey from hives, and turning dirt/coarse dirt/rooted dirt into mud.
- **Uniform Flask Controls & Full `4/4` World Placement**: Plain `RMB` scoops, fills, milks, collects honey, or drinks; `Shift+RMB` pours into cauldrons (cooling unfinished heated brews by 60 ticks/level, or hissing/smoking with lava on water) or places `water`, `lava`, or `honey_block` from a full `4/4` large bottle.
- **Honey Block & Milk Bottle Recipes**: Added `aspectalchemy:crafting_special_honey_block` (exact 4 honey sips, lowest-sip first, preserves remaining sips and returns empty flasks) plus 3 shapeless milk bucket-to-bottle recipes under `data/aspectalchemy/recipes/`.
- **Per-Sip Lava Bottle Furnace Fuel**: `lava_bottle_large` burns for `5000` ticks/sip (`2500` in blast furnaces/smokers = 25 items/sip, 100 total), preserving remaining sips until depleted and letting bottom hoppers extract only empty `glass_bottle_large`.
- **Temporary Spills & Dye Staining (`spilled_potion`)**: Added gravity-first water-like spill physics that extinguish fire/campfires/candles and wash fragile blocks while sparing doors/signs/chests/cauldrons, plus dye-only staining of adjacent stateless dyeable blocks.
- **6-Sided Dispenser & Generalized Returns**: Dispensers on any face of a cauldron now insert ingredients (returning empty buckets, bottles, and bowls via `getIngredientReturnContainer`), fill/scoop water buckets, fill vanilla glass bottles (comparator `1 → 2`), and dye plain water cauldrons.
- **Potion Neutralizer Automation & Rename**: Added furnace-like `WorldlyContainer` hopper routing (top → slot 0, sides → slot 2 & blaze fuel slot 4, bottom → finished potions/empty flasks only) and localized `block.minecraft.brewing_stand` to **Potion Neutralizer** with a searchable **Brewing Stand** alias tooltip.
- **Jade 11 Animated Water Bar**: Replaced plain cauldron bars with an animated tinted `water_still` sprite bar showing `Boiling · %ds` countdown, nearest OKLab dye name + volume, and suppressing duplicate `[ Empty 1B ]` fluid lines on dyed cauldrons.
- **Guidebook & Mod Compatibility**: Expanded the in-universe Patchouli guidebook across all 5 locales (`en_us`, `ru_ru`, `de_de`, `es_es`, `pt_br`) with `tipped_arrows`, `fluid_bottles`, and `automation` entries (`sortnum: 0..7`). Added Amendments early hooks and dual render-layer preservation, Create 0.5.1 fluid bottle support for all 16 bottles (including `upright_on_belt.json`), and soft-reflected Supplementaries `jar` transfers for water, honey, milk, lava, and potions.

### Changed
- **Heat-Free Cauldron Dyeing**: Unified `RMB` and `Q`-throw dyeing without requiring a heat source beneath the cauldron, with smooth 20-tick client color fades.
- Preserved existing `1.20.1` NBT item format, `MultiUsePotionItem`, `OpenEndFluidHandlerMixin`, and `book.json` configuration (`custom_book_item: "aspectalchemy:alchemists_guide"`, `dont_generate_book: true`).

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
