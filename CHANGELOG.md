# Changelog

## 2.4.0 (Minecraft 26.4)

### Added
- **Modonomicon Guidebook Migration (`2.29.0`)**: Rebuilt the *Alchemist's Field Guide* (`aspectalchemy:alchemists_guide`) on **Modonomicon** as an optional runtime dependency across Fabric and NeoForge, preserving the existing item ID and crafting recipe.
- **Starry Constellation Overview (10 Entries)**: Organized all 10 entries (`intro`, `discovery`, `list`, `tipped_arrows`, `armor_infusion`, `flask_craft`, `fluid_flasks`, `bathing_dyeing`, `neutralization`, `automation`) on a midnight starry-sky parallax canvas with custom node frames (`star`, `circle`, `octagon`), 3 detached left-column nodes (`tipped_arrows`, `armor_infusion`, `bathing_dyeing`), and an optional client twinkling-stars mixin (`require = 0`, pure-Java guard, scoped strictly to `aspectalchemy:alchemists_guide`).
- **Progressive Silent Unlocks**: Added 3 hidden advancements (`aspectalchemy:guide/picked_ingredient`, `aspectalchemy:guide/brewed_potion`, `aspectalchemy:guide/found_neutralizer`) wired through custom `aspectalchemy:advancement` book condition (`BookConditionTypeRegistry`, restoring advancement gating after Modonomicon `2.29.0` removed `modonomicon:advancement`). `intro`, `automation`, and `bathing_dyeing` start unlocked; `discovery`/`list` unlock on picking up or holding any `AspectAlchemyData` ingredient (never from `DiscoverGuideExamplePayload`), `flask_craft`/`fluid_flasks`/`tipped_arrows`/`armor_infusion` unlock on brewing a potion, and `neutralization` unlocks on holding a blaze rod or obtaining/opening a brewing stand.
- **Custom Visual Guide Pages & Native 3D Previews (`GuiMultiblockRenderState`)**: Ported all 16 custom codec-backed pages and `GuiGraphicsExtractor` renderers: live Tier I–III brewing examples (unlocking Tier I aspects on view via allowlisted `DiscoverGuideExamplePayload`), icon-only opposing pairs, bathing/dyeing, arrow tipping, armor infusion, real glass-bottle comparison, cycling honey-block crafting, and dispenser/hopper setups.
- **Interactive 3D Multiblocks**: Added 3 in-world multiblock previews (`boiling_cauldron`, `neutralizer_hoppers`, and `dispenser_cauldron`) with visualization support.
- **Full-Spread `5×5` + `5×5` Aspect Catalog**: Native Modonomicon custom page spanning 50 reagents per spread with synchronized `< / >` pagination only when needed, one-time sorting on screen open, discovery-state cell tinting (dimmed / parchment / gold), golden `!` unseen badges (cleared on hover), `/reload` generation safety, and undiscovered aspects in Standard Galactic Alphabet (`minecraft:alt`).
- **Heat-Based Brewing Speed & Lava Cauldron Support**: Cauldron boiling speed scales with the heat source below (`1×` fire / lit campfire / magma block / active blaze burner; `2×` soul fire / lit soul campfire; `3×` lava / `minecraft:lava_cauldron`), reflected with `1×/2×/3×` guide badges, scaled boiling particles, and adjusted Jade boil-time estimates.
- **Optional Dependency Actionbar Fallback**: Using `aspectalchemy:alchemists_guide` without Modonomicon installed displays a localized overlay message (`message.aspectalchemy.modonomicon_missing`) across all 5 locales.

### Changed
- **5-Locale Guidebook Sync**: Synchronized all `103` guidebook and fallback keys (`102` `book.aspectalchemy.*` + `message.aspectalchemy.modonomicon_missing`) across `en_us`, `ru_ru`, `de_de`, `es_es`, and `pt_br`, preserving every `26.4`-native aspect, recipe, and lang key untouched.
- **CI & Publishing**: Updated `publishMods` to mark `modonomicon` optional (replacing `patchouli`), aligned `build.yml` (`java-version: '25'`, `tags-ignore: ["v*"]`, Fabric/NeoForge JAR artifacts), and added Gradle caching to `release.yml`.

### Removed
- **Patchouli Integration**: Removed Patchouli dependencies, `PatchouliCompat`, `AspectCatalogComponent`, `AspectTooltipComponent`, `IngredientProcessor`, and `patchouli_books/` assets.

## 2.3.0 (Minecraft 26.4)

### Added
- **Multi-Use Fluid Bottles (10 new items)**: Added Small (2 sips), Medium (3 sips), and Large (4 sips) **Water**, **Honey**, and **Milk** bottles, plus a fire-resistant **Large Lava Bottle** (4 sips), sharing the existing reinforced glass flasks and `sips_left` data component with 26.4 `DataComponents.CONSUMABLE` support (without double-applying effects).
- **Uniform Fluid Bottle Controls & World Placement**: Standardized controls (**RMB** = scoop/collect/drink/use; **Shift + RMB** = pour/place) across world water/lava sources, plain water & lava cauldrons, beehives/bee nests (respecting campfire smoke & bee anger), milking cows/mooshrooms/goats, dirt/coarse dirt/rooted dirt → mud, and full `4/4` Large-bottle world placement (water with waterlogging & Nether evaporation via `EnvironmentAttributes.WATER_EVAPORATES`, lava, and Honey Blocks).
- **Honey Block Custom Recipe & Milk Bottle Recipes**: Added `HoneyBlockBottleRecipe` consuming exact `4` sips (lowest-sip first, rejecting redundant extras, returning empty flasks/bottles) plus 3 shapeless `milk_bottle_{small,medium,large}_from_bucket.json` recipes in 26.4 inline ingredient syntax.
- **Per-Sip Lava Bottle Furnace Fuel**: `lava_bottle_large` smelts `25` items per sip (`5000` ticks in a Furnace, `2500` in a Blast Furnace/Smoker — `100` items total), decrementing `sips_left` per burn cycle via `ThreadLocal` snapshots and exposing empty `GLASS_BOTTLE_LARGE` to bottom hoppers.
- **Temporary Water-Like Cauldron Spills (`aspectalchemy:spilled_potion`)**: Breaking a brewed or dyed cauldron spawns a temporary colored spill that falls straight down before spreading horizontally, extinguishes fire/campfires/candles in place, washes fragile blocks with drops while sparing doors/signs/chests/cauldrons, and stains adjacent stateless dyeables for dye-only spills.
- **6-Sided Dispenser Support & Container Returns**: Dispensers insert aspect ingredients, dye plain water cauldrons without heat, fill/scoop water buckets, and fill plain `GLASS_BOTTLE` into vanilla potions (enabling the comparator `1 → 2` trick), with dry-click fallbacks and unified empty-container returns across RMB, Q-throw, and dispensers.
- **Potion Neutralizer Rename & Furnace-Like Hopper Routing**: Renamed `block.minecraft.brewing_stand` to **Potion Neutralizer** (via `assets/minecraft/lang/*.json` across all 5 locales) with a searchable `Brewing Stand` tooltip alias, and added `WorldlyContainer` hopper routing (`UP` → slot `0`, sides → slots `2`/`4`, `DOWN` → smart extraction leaving partial flasks and unfinished brews inside).
- **Patchouli Guidebook & Lang Sync (All 5 Locales)**: Ported the polished in-universe `v2.3.0` guidebook entries (`intro`, `tipped_arrows`, `armor_infusion`, `neutralization`, `crafting`, `fluid_bottles`, `automation`, `list`) and synced all new lang keys across `en_us`, `ru_ru`, `de_de`, `es_es`, and `pt_br`.

### Changed
- **Heat-Free Cauldron Dyeing & Smooth Fade**: Unified RMB and Q-throw dyeing with no heat required and a smooth 20-tick client-side color fade.
- **Jade 26.4 Animated Water Bar**: Replaced the solid bar with an animated, tinted `block/water_still` sprite bar using `GuiGraphicsExtractor`, showing dynamic potion/OKLab dye names (`jade.aspectalchemy.dyed_water`) and `Boiling · %ds` countdown, while suppressing Jade's default `[ Empty 1B ]` line on active/dyed cauldrons.
- **Preserved 26.4-Native Content**: All 26.4-native aspects (`ice_ball`, `cinnabar`, `potent_sulfur`, `golden_dandelion`, `nautilus_shell`, etc.), `freezing` / `breath_of_the_nautilus` lang keys, `alchemical_gunpowder_small.json`, and `alchemical_gunpowder_bulk.json` are preserved untouched.

### Mod Compatibility
- **Create (26.4)**: Added `CreateFluidBottleHelper`, extended `Item Drain` / `Spout` (`250 mB` / `20250` droplets per sip) to all 16 multi-use bottles while preserving NeoForge 26.4 `Capabilities.Fluid` / `ResourceHandler<FluidResource>` / `ItemAccess` / `SnapshotJournal` APIs, returned `0L` capacity on blocked cauldrons, and updated `#create:upright_on_belt` to all 16 bottles.
- **Supplementaries**: Expanded soft-reflection `supplementaries:jar` RMB / `Shift + RMB` transfers to water, honey, milk, lava (only when accepted by the jar), and potions with zero compile-time dependency.
- **Amendments**: Added `overrideAmendments` config (`true` by default) and early-priority interaction hooks on Fabric (`EARLY_DYE_PHASE`) and NeoForge (`EventPriority.HIGH`), while preserving both cutout and translucent render passes on `Blocks.WATER_CAULDRON`.

## 2.2.0 (Minecraft 26.4)

### Added
- **Brewing Stand Potion Neutralizer**: Dedicated the vanilla Brewing Stand (fueled by Blaze Powder) exclusively to effect neutralization with a minimalist custom GUI (`neutralizer_stand.png`), suppressing vanilla bubbles and vertical arrows while adding a horizontal right-to-left progress bar.
- **2× Neutralization Speed**: Neutralization completes in `200` ticks (10 seconds per cycle) while keeping smooth progress bar scaling.
- **Level-by-Level Neutralization & Unstable Reactions**: Added symmetric opposing effect pairs (7 standard pairs plus soft pairs `wither ↔ regeneration` and `poison ↔ regeneration`). Over-strong neutralizers or unmatched impurity effects generate instability, triggering up to 3 random ±1 shifts on remaining effects with smoke, witch particles, and deeper audio cues.
- **Exact 1-Sip Drain**: Multi-use potion neutralizers in the right slot lose exactly 1 sip per cycle and remain reusable until depleted (`0` sips), returning their empty flask afterward. Recipient potions preserve `sips_left` and clear cleanly when no effects remain.
- **Smooth Cauldron Color Transitions**: Water color now smoothly interpolates from the previous/biome color to the target brew color as `heatTicks` progresses, synced to clients during boiling.
- **Piston State Preservation**: Moving water cauldrons with pistons preserves and relocates their saved brew/dye state without premature removal packets or ticking `Blocks.MOVING_PISTON`.
- **Milk Bucket Return**: Adding a milk bucket to a cauldron now returns an empty bucket on both right-click (respecting creative mode) and thrown item consumption.
- **Full-Cauldron & Animal Armor Infusion**: Armor infusion now requires a full cauldron (`LEVEL == 3`), consumes all 3 levels, and supports leather horse armor, wolf armor, and `#aspectalchemy:infusible_animal_armor` items on mobs wearing body armor.
- **Discovery Polish**: Added top-down fallback aspect discovery (`unlockNextUnknownFromTop`), advancement-style aspect discovery toasts, and unseen `!` badges in the Patchouli catalog.
- **Localization & Guidebook**: Added `neutralization.json` across all 5 locales (`en_us`, `ru_ru`, `de_de`, `es_es`, `pt_br`) plus translations for the neutralizer screen, discovery toast, and full-cauldron armor infusion hint.

### Changed
- Renamed `block.aspectalchemy.aspect_empty_cauldron` and `block.aspectalchemy.aspect_cauldron` to **Water Cauldron** (and localized equivalents) across all 5 locales.
- Removed legacy cauldron-based neutralization in favor of the dedicated Brewing Stand workflow.
