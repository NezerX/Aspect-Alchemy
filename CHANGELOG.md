# Changelog

## Aspect Alchemy 2.5.0 (Minecraft 1.21.1)

### Added
- **Biblos Alchemeia 3D Book & Lectern Support**:
  - Renamed the guide's display title to **Biblos Alchemeia** across all 5 locales with a gray *Alchemist's Guide* alias tooltip (internal ID `aspectalchemy:alchemists_guide` unchanged).
  - Rendered an animated vanilla 3D `BookModel` in hand (smoothly opening whenever held in main or offhand, replaying from closed on re-equip) and on vanilla **Lecterns** (`#minecraft:lectern_books`, shared `GUIDE_BOOKMARK` persistence, `Shift + RMB` empty hand retrieval, comparator output).
  - Added lazy offscreen FBO baking of live Modonomicon double-page spreads (`GuideSpreadBakery`, `520×334` 2× scale) rendered onto both lectern and held 3D pages, backed by a pooled reusable `TextureTarget` cache (`MAX_CACHED_SPREADS = 32`) with retry cooldown and `renderGuidePagesOnLectern` / `renderGuidePagesInHand` toggles in `config/aspectalchemy.json`.
  - Added floating in-world cauldron signs above targeted active cauldrons while holding *Biblos Alchemeia*.
  - Added a dedicated **Effects** reverse-lookup node (`entries/guide/effects.json`) showing Effect → discovered ingredients, with a 1-click `Ingredients ↔ Effects` header toggle.
  - Added concise visual documentation pages covering all new `v2.5.0` mechanics across all 5 locales.
- **Potion of Insight (`aspectalchemy:insight`)**:
  - Registered custom `aspectalchemy:insight` status effect and brewed `ModPotions.INSIGHT` (with localized potion, splash, lingering, and tipped-arrow names across all 5 locales) plus Creative tab entry.
  - **Enchantment Table**: reveals vanilla's clue plus `insightLevel` extra hidden enchantments per slot in italic cyan while keeping remaining traits obfuscated in `minecraft:alt`.
  - **Biblos Alchemeia Catalog**: temporarily deciphers the last `insightLevel` undiscovered aspects per item from the bottom up without saving discoveries.
- **4 Data-Driven Bottle Enchantments**: Added `Capacity I–III`, `Elongation I–III`, rare drink-only `Frugality I–II`, and `Quick Sip I–II`, preserving `DataComponents.ENCHANTMENTS` across brewing, neutralization, honey blocks, milk recipes, furnace fuel, Create, Supplementaries jars, and world placement.
- **Combat — Battle Oil & Melee Tipped Arrows**:
  - **Melee `Items.TIPPED_ARROW` Pokes**: LMB without a bow deals `2.0F` damage with a uniform `4s` (`80`-tick) effect duration (bow shots keep `1/8` scaling), consuming the arrow with a `50%` chance to return a plain `minecraft:arrow` stacking into existing stacks first.
  - **Battle Oil Weapon Coating**: Coats `#aspectalchemy:coatable_weapons` via cauldron or shapeless crafting recipe, safely adding `+1` sip up to a 2-sip cap (`maxDuration / 4s` charges, or `4` strikes/sip for instant effects), `33%` refresh drain / `25%` sweep drain, a thin colored bar above durability, blade particles, and localized tooltips (no vanilla glint).
- **World, Liquids & Placed Bottles**:
  - **Flat-Top Bottle Placement**: Place up to 4 bottles on flat-topped blocks via `Left Alt + RMB` (rebindable), with candle-style asymmetric layout synced between rendering and hitboxes, enchanted glint on enchanted bottles, interaction cooldown, and `LAVA_COUNT` light emission (`12–15`).
  - **Nether/`ultraWarm` Boiling & Source Drops**: Cauldrons boil automatically at `1×` speed in `dimensionType().ultraWarm()` dimensions; breaking full clean `WATER_CAULDRON` / `LAVA_CAULDRON` blocks drops a water/lava source block (guarded against Creative mode and pistons).
  - **Flowing `spilled_potion` Upgrade**: Smooth height `1..8` flowing physics with `FALLING` state, non-recursive BFS slope seeking, and sloped animated `water_still` / `water_flow` rendering.
  - **Creative Tab Cleanup & 4-Size Potion Picker**: Hidden unobtainable splash/lingering/`long_*`/filler/`turtle_master` potions and matching arrows from Creative tabs via `CreativePotionFilter`; added a contextual 4-size potion picker popup in `CreativeModeInventoryScreen`.

### Changed
- **Aspect Roster & 5-Locale Parity**: Rebalanced to **64** active `1.21.1` items — expanded `minecraft:ender_eye` and replaced placeholder Trial Chambers entries (`stone`, `cracked_stone_bricks`, `slime_block`, `wind_charge`) with thematic survival items covering `wind_charged`, `weaving`, `oozing`, and `infested` (`31` clean pairs, `2` solo rare, `2` dirty pairs, `36/36` Neutralizer coverage). Synchronized exact `310/310` locale key parity across `en_us`, `ru_ru`, `de_de`, `es_es`, and `pt_br`.
- **Bottle Visuals & Creative Ordering**: Tuned honey and lava 2D inventory sprites and placed bottle textures, kept 2D sprites in GUI/frames with 3D `bottle3d` models in hand, and ordered `glass_bottle_{small,medium,large}` immediately after `Items.GLASS_BOTTLE` in Creative tabs.
- **Hardening & Networking**: Scoped cauldron update/removal/delta broadcasts to chunk-tracking players (`ChunkMap#getPlayers`); added `level.isLoaded`, namespace, page-index clamp (`0..256`), per-player throttle, and strict hand checks to `UpdateGuideBookmarkPayload`; hardened `PlaceBottlePayload` finite coordinate clamping and failed-slot cleanup; replaced sticky placed-bottle `suppressDrops` with a `ThreadLocal` break context; upgraded `PlayerMixin#attack` and `ServerPlayerGameModeMixin#destroyBlock` to MixinExtras `@WrapMethod` with `try/finally`; restored `GL_ACTIVE_TEXTURE` and separate blend factors in `GuideSpreadBakery`; reduced per-frame allocations in `SpilledPotionBlockEntityRenderer` and `CauldronFloatingSignsRenderer`.

### Fixed
- **Fabric `3×` Lava Cauldron Cell**: Fixed the blank 5th `3×` (`lava_cauldron`) cell on `Brewing Basics` (`CauldronBasicsPageRenderer`) on Fabric 1.21.1.
- **Book Model & Texture Polish**: Fixed in-hand and lectern 3D page orientation/mirroring, painted out missing edge pixels on `biblos_alchemeia_book.png`, and removed redundant client-side `sendBlockUpdated` calls in `SpilledPotionBlockEntity#loadAdditional`.
- **Creative Picker & Viewer Ordering**: Fixed click-through/deletion bugs in the 4-size Creative potion picker and ordered `Cauldron Brewing` before `Potion Neutralizer` across recipe viewers.
- **Classloading & Dev Runtime Fixes**: Moved `OilAttackContext` out of `nezerx.aspectalchemy.mixin.*` to prevent `IllegalClassLoadError` and added missing NeoForge KubeJS runtime libraries.

### Mod Compatibility
- **EMI / JEI / REI (Optional)**: Added isolated viewer plugins featuring dynamic `Cauldron Brewing` (1 Level I demo per effect), redesigned `Potion Neutralizer` matching `neutralizer_stand.png` (side-effect cleansing + opposing pairs + per-effect output demos), `Aspects` (with discovery fog-of-war controlled by `hideUndiscoveredInRecipeViewers`), `Honey Block`, `Weapon Oil`, `R`/`U` hover lookup inside the *Biblos Alchemeia* catalog, vanilla Brewing category and unobtainable potion/arrow sidebar hiding, and potion subtype isolation (including `Potion of Insight`).
- **KubeJS (Optional, NeoForge Only)**: Added `AspectAlchemyEvents.aspects` plugin for registering/overriding aspects, naming weights, and opposing pairs with `/reload` and S2C sync (universal JSON datapacks remain supported on both Fabric and NeoForge).

## Aspect Alchemy 2.4.0 (Minecraft 1.21.1)

### Added
- **Modonomicon Guidebook Migration**: Rebuilt the *Alchemist's Field Guide* (`aspectalchemy:alchemists_guide`) on **Modonomicon** as an optional runtime dependency across Fabric and NeoForge, preserving the existing item ID and crafting recipe.
- **Starry Constellation Overview (10 Entries)**: Organized all 10 entries (`intro`, `discovery`, `list`, `tipped_arrows`, `armor_infusion`, `flask_craft`, `fluid_flasks`, `bathing_dyeing`, `neutralization`, `automation`) on a midnight starry-sky parallax canvas with custom node frame shapes (`star`, `circle`, `octagon`), 3 detached left-column nodes (`tipped_arrows`, `armor_infusion`, `bathing_dyeing`), and an optional client twinkling-stars mixin (`require = 0`, pure-Java guard, scoped strictly to `aspectalchemy:alchemists_guide`).
- **Progressive Silent Unlocks**: Added 3 hidden advancements without toasts or tab clutter (`aspectalchemy:guide/picked_ingredient`, `aspectalchemy:guide/brewed_potion`, `aspectalchemy:guide/found_neutralizer`). `intro`, `automation`, and `bathing_dyeing` start unlocked; `discovery`/`list` unlock on picking up or holding any `AspectAlchemyData` ingredient (never from `DiscoverGuideExamplePayload`), `flask_craft`/`fluid_flasks`/`tipped_arrows`/`armor_infusion` unlock on brewing a potion, and `neutralization` unlocks on holding a blaze rod or obtaining/opening a brewing stand.
- **Custom Visual Guide Pages & 3D Tinted Cauldrons**: Replaced heavy prose pages with compact visual pages backed by a shared 3D tinted cauldron renderer (`drawTintedCauldron3D`): live Tier I–III brewing examples (unlocking Tier I aspects on view via the strictly allowlisted `DiscoverGuideExamplePayload` C2S packet), icon-only opposing pairs, bathing/dyeing, arrow tipping, armor infusion, real glass-bottle comparison, cycling honey-block crafting, and dispenser/hopper setups.
- **Interactive 3D Multiblocks**: Added 3 in-world multiblock previews (`boiling_cauldron`, `neutralizer_hoppers`, and `dispenser_cauldron`) with visualization support.
- **Full-Spread `5×5` + `5×5` Aspect Catalog**: Ported the aspect catalog to a native Modonomicon custom page (`aspectalchemy:aspect_catalog`) and client `PageRenderer` spanning 50 reagents per spread with synchronized `< / >` pagination only when needed, one-time sorting on screen open, discovery-state cell tinting (dimmed / parchment / gold), golden `!` unseen badges (cleared on hover), `/reload` generation safety, and undiscovered aspects rendered in the Standard Galactic Alphabet (`minecraft:alt`).
- **Heat-Based Brewing Speed & Lava Cauldron Support**: Cauldron boiling speed now scales with the heat source below (`1×` fire / lit campfire / magma block; `2×` soul fire / lit soul campfire; `3×` lava / `minecraft:lava_cauldron`), reflected with `1×/2×/3×` badges in the guide, subtler bubble/smoke scaling, and adjusted Jade boil-time estimates.
- **Optional Dependency Actionbar Fallback**: Using `aspectalchemy:alchemists_guide` without Modonomicon installed displays a localized actionbar message (`message.aspectalchemy.modonomicon_missing`) across all 5 locales.

### Changed
- **5-Locale Guidebook Sync**: Updated and synchronized all `103` guidebook and fallback keys (`102` `book.aspectalchemy.*` + `message.aspectalchemy.modonomicon_missing`) across `en_us`, `ru_ru`, `de_de`, `es_es`, and `pt_br`, matching each locale's real bottle item terminology and preserving an in-universe alchemist's journal voice.

### Fixed
- **Aspect Catalog Crash**: Fixed a `NullPointerException` in `AspectCatalogPage` caused by passing a null `RenderedBookTextHolder.getComponent()` into `new BookTextHolder((Component) null)` when opening `Ingredients`.

### Removed
- **Patchouli Integration**: Removed Patchouli dependencies, `PatchouliCompat`, `AspectCatalogComponent`, `AspectTooltipComponent`, `IngredientProcessor`, and `patchouli_books/` assets.

## Aspect Alchemy 2.3.0 (Minecraft 1.21.1)

### Added
- **Multi-Use Fluid Bottles (10 new items)**: Added Small (2 sips), Medium (3 sips), and Large (4 sips) **Water**, **Honey**, and **Milk** bottles, plus a fire-resistant **Large Lava Bottle** (4 sips), sharing the existing reinforced glass flasks and `sips_left` data component.
- **Uniform Fluid Bottle Controls & World Interactions**: Standardized controls across all fluid bottles (**RMB** = scoop, collect, drink, or use; **Shift + RMB** = pour or place). Supports world water/lava sources, plain water & lava cauldrons, beehives/bee nests (respecting campfire smoke & bee anger), milking cows/mooshrooms/goats, turning dirt/coarse dirt/rooted dirt into mud, and fluid drinking effects (water extinguishes fire, honey restores 6 hunger & cures Poison, milk clears active effects per sip, lava burns as an easter egg).
- **Full 4/4 Large-Bottle World Placement**: `Shift + RMB` with a full `4/4` Large bottle on non-cauldron blocks places a water source (waterlogs compatible blocks; evaporates in the Nether), a lava source (`Shift + RMB` on water cauldrons hisses safely without mixing), or a Honey Block (checking unobstructed space), returning an empty Large flask. Partial (`1–3/4`) and Small/Medium flasks refuse safely.
- **Honey Block Custom Recipe & Milk Bottle Recipes**: Added `HoneyBlockBottleRecipe` consuming exact `4` sips (draining lowest-sip bottles first, preserving leftover sips, returning empty flasks/bottles, and rejecting redundant extra bottles) plus shapeless `milk_bucket` + empty flask → `milk_bottle_*` recipes (returning an empty bucket).
- **Per-Sip Lava Bottle Furnace Fuel**: `lava_bottle_large` smelts `25` items per sip (`5000` ticks in a Furnace, `2500` in a Blast Furnace/Smoker — `100` items total), decrementing `sips_left` per burn cycle and leaving partially used bottles in the fuel slot until depleted.
- **Temporary Water-Like Cauldron Spills (`aspectalchemy:spilled_potion`)**: Breaking a brewed or dyed cauldron releases a temporary colored spill that falls straight down before spreading horizontally, extinguishes fire/soul fire, campfires, and candles in place, clears fire on entities, and washes fragile blocks (torches, redstone, repeaters, comparators, crops, etc.) with drops while sparing doors, signs, chests, and cauldrons.
- **Dye-Only Spill Staining**: Dye-only cauldron spills safely stain adjacent stateless dyeable blocks (wool, carpet, terracotta, concrete, glass/panes, candles) while sparing shulker boxes, banners, beds, candle cakes, and glazed terracotta.
- **6-Sided Dispenser Cauldron Support**: Dispensers now insert aspect ingredients into heated undyed cauldrons, dye plain water cauldrons without heat, fill/scoop water with `WATER_BUCKET` / `BUCKET`, and fill plain `GLASS_BOTTLE` into vanilla potions (enabling the timer-free comparator `1 → 2` trick). Invalid targets or full remainder slots trigger a safe dry click without ejecting items.
- **Generalized Empty-Container Returns**: Returning empty containers (`milk_bucket` → bucket, `honey_bottle` / `dragon_breath` → `glass_bottle`, vanilla stews/soups → bowl, and modded crafting remainders) now works uniformly across right-click, thrown-item absorption, and dispensers.
- **Potion Neutralizer Rename & Furnace-Like Hopper Routing**: Renamed `block.minecraft.brewing_stand` to **Potion Neutralizer** (via `assets/minecraft/lang/*` across all 5 locales) with a searchable `Brewing Stand` tooltip alias, and replaced vanilla Brewing Stand hopper rules with furnace-like `WorldlyContainer` routing (`UP` → slot `0`, sides → slots `2`/`4`, `DOWN` → smart extraction of finished recipients and empty neutralizer flasks).
- **Patchouli Guidebook Updates (All 5 Locales)**: Added dedicated `Multi-Use Fluid Bottles` (`fluid_bottles.json`) and vanilla-only `Automation` (`automation.json`) entries, and updated `intro.json`, `neutralization.json`, `crafting.json`, and `list.json` across `en_us`, `ru_ru`, `de_de`, `es_es`, and `pt_br`.

### Changed
- **Heat-Free Cauldron Dyeing & Smooth Fade**: Unified right-click and thrown-item `DyeItem` loading on plain water cauldrons without requiring heat, with a smooth 20-tick (~1s) client-side color transition.
- **Jade Cauldron Tooltip Overhaul**: Replaced the solid bar with an animated, RGB-tinted `water_still` sprite bar showing the dynamic potion name or nearest OKLab dye name (`%s Dyed Water`) and volume, compacted ingredients & effects onto a single horizontal row (`ingredients | effects`) with a live `Boiling · %ds` countdown, and removed the duplicate dye line.

### Fixed
- **Jade Fluid Bar Scissor Clipping**: Replaced `GuiGraphics.enableScissor` in `WaterFluidBarElement` with pose-transformed UV-clipped quads so the animated bar renders cleanly at any tooltip position and scale.
- **Blocked Dyed Cauldron `[ Empty 1B ]` Flash**: Returned `0L` capacity on blocked cauldrons in `CreateFabricCompat` and suppressed Jade's default `Water 1B` bar on active brewed/dyed cauldrons.
- **Missing Dye-Only Cauldron Spill**: Breaking a dye-only `Blocks.WATER_CAULDRON` now properly spawns a colored spill.
- **Brewing Stand Rename Override Order**: Moved `block.minecraft.brewing_stand` overrides to `assets/minecraft/lang/*.json` so vanilla language files cannot overwrite the **Potion Neutralizer** name.
- **NeoForge + Amendments Invisible Water Cauldron**: Guarded `RenderTypeRegistry.register(RenderType.translucent(), Blocks.WATER_CAULDRON)` in `AspectAlchemyClient` and merged `ChunkRenderTypeSet.union(cutout, translucent)` in `AspectAlchemyNeoForgeClient` so `Blocks.WATER_CAULDRON` never loses its `cutout` wall pass on NeoForge.
- **Amendments Dye Hijacking**: Registered early-priority RMB hooks (`EARLY_DYE_PHASE` on Fabric, `EventPriority.HIGH` on NeoForge) so plain `DyeItem` and fluid-bottle cauldron clicks are handled before Amendments intercepts them.

### Mod Compatibility
- **Create**: Extended `Item Drain` and `Spout` fluid handlers (`250 mB` / `20250` droplets per sip) and `#create:upright_on_belt` to all 16 multi-use bottles (empty flasks, potions, water, honey, milk, and large lava bottles) using soft registry/tag lookup (`c:honey`, `c:milk`, `minecraft:milk`, `create:honey`, `milk:still_milk`).
- **Supplementaries**: Extended `supplementaries:jar` universal **RMB** (scoop 1 sip) / **Shift + RMB** (pour 1 sip) transfer to water, honey, milk, and lava (when accepted by the jar's tank) across all compatible bottle sizes with zero compile-time dependency.
- **Amendments**: Added `overrideAmendments` config (`true` by default) with full `BlockColors`, render-layer, and early interaction parity on Fabric and NeoForge while preserving clean yielding when disabled.

## Aspect Alchemy 2.2.0 (Minecraft 1.21.1)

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
