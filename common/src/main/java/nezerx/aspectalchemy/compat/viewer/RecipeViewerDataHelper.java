package nezerx.aspectalchemy.compat.viewer;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.Potion;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import nezerx.aspectalchemy.AspectAlchemyMod;
import nezerx.aspectalchemy.alchemy.AlchemyEngine;
import nezerx.aspectalchemy.alchemy.BattleOilHelper;
import nezerx.aspectalchemy.client.ClientDiscoveryCache;
import nezerx.aspectalchemy.config.AlchemyConfig;
import nezerx.aspectalchemy.data.AspectAlchemyData;
import nezerx.aspectalchemy.init.ModEffects;
import nezerx.aspectalchemy.init.ModItems;
import nezerx.aspectalchemy.item.MultiUsePotionItem;
import nezerx.aspectalchemy.item.PotionStackAdapter;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Pure-common snapshot &amp; rendering helper shared by optional {@code EMI}, {@code JEI}, and
 * {@code REI} integrations. Contains zero viewer or Modonomicon imports.
 */
public final class RecipeViewerDataHelper {
    public static final ResourceLocation UNKNOWN_ASPECT_ID =
            ResourceLocation.fromNamespaceAndPath(AspectAlchemyMod.MOD_ID, "unknown_aspect");

    public static final ResourceLocation CATEGORY_CAULDRON_BREWING =
            ResourceLocation.fromNamespaceAndPath(AspectAlchemyMod.MOD_ID, "cauldron_brewing");
    public static final ResourceLocation CATEGORY_ASPECTS =
            ResourceLocation.fromNamespaceAndPath(AspectAlchemyMod.MOD_ID, "aspects");
    public static final ResourceLocation CATEGORY_NEUTRALIZER =
            ResourceLocation.fromNamespaceAndPath(AspectAlchemyMod.MOD_ID, "neutralizer");
    public static final ResourceLocation CATEGORY_HONEY_CRAFT =
            ResourceLocation.fromNamespaceAndPath(AspectAlchemyMod.MOD_ID, "honey_block_craft");
    public static final ResourceLocation CATEGORY_WEAPON_OIL =
            ResourceLocation.fromNamespaceAndPath(AspectAlchemyMod.MOD_ID, "weapon_oil");

    // Exact cropped layout from assets/aspectalchemy/textures/gui/container/neutralizer_stand.png (256x256)
    public static final ResourceLocation NEUTRALIZER_TEXTURE =
            ResourceLocation.fromNamespaceAndPath(AspectAlchemyMod.MOD_ID, "textures/gui/container/neutralizer_stand.png");
    public static final int NEUTRALIZER_TEX_U = 16;
    public static final int NEUTRALIZER_TEX_V = 16;
    public static final int NEUTRALIZER_TEX_W = 103;
    public static final int NEUTRALIZER_TEX_H = 52;
    public static final int NEUTRALIZER_PAD = 4;
    public static final int NEUTRALIZER_FUEL_ITEM_X = NEUTRALIZER_PAD + 1;        // 5 (border at 4,4)
    public static final int NEUTRALIZER_FUEL_ITEM_Y = NEUTRALIZER_PAD + 1;        // 5
    public static final int NEUTRALIZER_RECIP_ITEM_X = NEUTRALIZER_PAD + 40;      // 44 (border at 43,38)
    public static final int NEUTRALIZER_RECIP_ITEM_Y = NEUTRALIZER_PAD + 35;      // 39
    public static final int NEUTRALIZER_NEUT_ITEM_X = NEUTRALIZER_PAD + 86;       // 90 (border at 89,38)
    public static final int NEUTRALIZER_NEUT_ITEM_Y = NEUTRALIZER_PAD + 35;       // 39
    public static final int NEUTRALIZER_FUEL_BAR_X = NEUTRALIZER_PAD + 44;        // 48 (60 - 16 + 4)
    public static final int NEUTRALIZER_FUEL_BAR_Y = NEUTRALIZER_PAD + 28;        // 32 (44 - 16 + 4)
    public static final int NEUTRALIZER_FUEL_BAR_W = 18;
    public static final int NEUTRALIZER_FUEL_BAR_H = 4;
    public static final int NEUTRALIZER_PROG_BAR_X = NEUTRALIZER_PAD + 61;        // 65 (77 - 16 + 4)
    public static final int NEUTRALIZER_PROG_BAR_Y = NEUTRALIZER_PAD + 41;        // 45 (57 - 16 + 4)
    public static final int NEUTRALIZER_PROG_BAR_W = 20;
    public static final int NEUTRALIZER_PROG_BAR_H = 4;
    public static final int NEUTRALIZER_DURATION_MS = 10000;
    public static final int NEUTRALIZER_DURATION_TICKS = 200;

    public record AspectDisplay(
            ResourceLocation id,
            @Nullable Holder<MobEffect> effect,
            int power,
            boolean masked
    ) {
        public static AspectDisplay masked(int power) {
            return new AspectDisplay(UNKNOWN_ASPECT_ID, null, Math.max(1, power), true);
        }
    }

    public record ItemAspectDisplay(
            ResourceLocation recipeId,
            ItemStack item,
            List<AspectDisplay> aspects
    ) {}

    public record CauldronBrewDisplay(
            ResourceLocation recipeId,
            Holder<MobEffect> targetEffect,
            List<ItemStack> inputs,
            boolean soloRare,
            List<ItemStack> outputs,
            boolean clean
    ) {}

    public record NeutralizerDisplay(
            ResourceLocation recipeId,
            List<ItemStack> recipientOptions,
            List<ItemStack> neutralizerOptions,
            ItemStack fuel,
            List<ItemStack> resultOptions,
            Component label
    ) {}

    public record HoneyCraftDisplay(
            ResourceLocation recipeId,
            List<ItemStack> inputs,
            ItemStack output,
            List<ItemStack> remainders
    ) {}

    public record WeaponOilDisplay(
            ResourceLocation recipeId,
            ItemStack weapon,
            ItemStack bottle,
            ItemStack output
    ) {}

    private RecipeViewerDataHelper() {}

    public static boolean shouldShowAspect(ResourceLocation itemId, ResourceLocation effectId) {
        return !AlchemyConfig.get().hideUndiscoveredInRecipeViewers
                || ClientDiscoveryCache.isDiscovered(itemId, effectId);
    }

    public static List<ItemAspectDisplay> buildItemAspectDisplays() {
        List<ItemAspectDisplay> result = new ArrayList<>();
        List<Item> items = new ArrayList<>(AspectAlchemyData.getAspectMap().keySet());
        items.sort(Comparator.comparing(item -> {
            ResourceLocation id = BuiltInRegistries.ITEM.getKey(item);
            return id != null ? id.toString() : "";
        }));

        for (Item item : items) {
            ResourceLocation itemId = BuiltInRegistries.ITEM.getKey(item);
            if (itemId == null) {
                continue;
            }
            List<AspectAlchemyData.AspectEntry> grouped = AspectAlchemyData.getGroupedAspects(item);
            if (grouped.isEmpty()) {
                continue;
            }
            List<AspectDisplay> displays = new ArrayList<>(grouped.size());
            for (AspectAlchemyData.AspectEntry entry : grouped) {
                ResourceLocation effId = BuiltInRegistries.MOB_EFFECT.getKey(entry.effect().value());
                if (effId != null && shouldShowAspect(itemId, effId)) {
                    displays.add(new AspectDisplay(effId, entry.effect(), entry.power(), false));
                } else {
                    displays.add(AspectDisplay.masked(entry.power()));
                }
            }
            ResourceLocation recipeId = ResourceLocation.fromNamespaceAndPath(
                    AspectAlchemyMod.MOD_ID,
                    "aspect/" + itemId.getNamespace() + "_" + itemId.getPath()
            );
            result.add(new ItemAspectDisplay(recipeId, new ItemStack(item), List.copyOf(displays)));
        }
        return result;
    }

    public static List<Holder<MobEffect>> buildVisibleEffects() {
        Set<Holder<MobEffect>> visible = new LinkedHashSet<>();
        boolean revealAll = !AlchemyConfig.get().hideUndiscoveredInRecipeViewers;
        for (var mapEntry : AspectAlchemyData.getAspectMap().entrySet()) {
            ResourceLocation itemId = BuiltInRegistries.ITEM.getKey(mapEntry.getKey());
            if (itemId == null) {
                continue;
            }
            for (Holder<MobEffect> eff : mapEntry.getValue()) {
                ResourceLocation effId = BuiltInRegistries.MOB_EFFECT.getKey(eff.value());
                if (effId != null && (revealAll || ClientDiscoveryCache.isDiscovered(itemId, effId))) {
                    visible.add(eff);
                }
            }
        }
        List<Holder<MobEffect>> sorted = new ArrayList<>(visible);
        sorted.sort(Comparator.comparing(h -> {
            ResourceLocation id = BuiltInRegistries.MOB_EFFECT.getKey(h.value());
            return id != null ? id.toString() : "";
        }));
        return sorted;
    }

    public static List<CauldronBrewDisplay> buildCauldronBrewDisplays() {
        Map<Item, List<Holder<MobEffect>>> aspectMap = AspectAlchemyData.getAspectMap();
        if (aspectMap.isEmpty()) {
            return List.of();
        }

        List<Item> sortedItems = new ArrayList<>(aspectMap.keySet());
        sortedItems.sort(Comparator.comparing(RecipeViewerDataHelper::itemIdString));

        Map<Item, Map<Holder<MobEffect>, Integer>> itemEffectCounts = new HashMap<>(sortedItems.size());
        Set<Holder<MobEffect>> targetEffects = new LinkedHashSet<>();
        for (Item item : sortedItems) {
            List<Holder<MobEffect>> effs = aspectMap.getOrDefault(item, List.of());
            Map<Holder<MobEffect>, Integer> counts = new HashMap<>();
            for (Holder<MobEffect> eff : effs) {
                counts.merge(eff, 1, Integer::sum);
                targetEffects.add(eff);
            }
            itemEffectCounts.put(item, counts);
        }

        List<Holder<MobEffect>> sortedEffects = new ArrayList<>(targetEffects);
        sortedEffects.sort(Comparator.comparing(RecipeViewerDataHelper::effectIdString));

        List<CauldronBrewDisplay> displays = new ArrayList<>(sortedEffects.size());
        for (Holder<MobEffect> target : sortedEffects) {
            ResourceLocation targetId = BuiltInRegistries.MOB_EFFECT.getKey(target.value());
            if (targetId == null) {
                continue;
            }

            CauldronCandidate bestCleanPair = null;
            CauldronCandidate bestSoloRare = null;
            CauldronCandidate bestDirtyPair = null;

            // Evaluate solo rare items (single item carrying target at power >= 2)
            for (Item item : sortedItems) {
                int count = itemEffectCounts.get(item).getOrDefault(target, 0);
                if (count < 2) {
                    continue;
                }
                List<ItemStack> inputs = List.of(new ItemStack(item));
                AlchemyEngine.BrewResult brew = AlchemyEngine.brew(inputs);
                Integer targetAmp = findEffectAmplifier(brew.activeEffects(), target);
                if (targetAmp == null || targetAmp != 0) {
                    continue;
                }
                int sideEffects = brew.activeEffects().size() - 1;
                int totalAspects = aspectMap.get(item).size();
                CauldronCandidate cand = new CauldronCandidate(
                        inputs, true, brew, sideEffects, true, totalAspects,
                        itemIdString(item), ""
                );
                if (bestSoloRare == null || cand.compareSolo(bestSoloRare) < 0) {
                    bestSoloRare = cand;
                }
            }

            // Evaluate distinct 2-item pairs
            for (int i = 0; i < sortedItems.size(); i++) {
                Item itemA = sortedItems.get(i);
                int countA = itemEffectCounts.get(itemA).getOrDefault(target, 0);
                if (countA == 0) {
                    continue;
                }
                int aspectsA = aspectMap.get(itemA).size();
                String idA = itemIdString(itemA);
                for (int j = i + 1; j < sortedItems.size(); j++) {
                    Item itemB = sortedItems.get(j);
                    int countB = itemEffectCounts.get(itemB).getOrDefault(target, 0);
                    if (countB == 0) {
                        continue;
                    }
                    List<ItemStack> inputs = List.of(new ItemStack(itemA), new ItemStack(itemB));
                    AlchemyEngine.BrewResult brew = AlchemyEngine.brew(inputs);
                    Integer targetAmp = findEffectAmplifier(brew.activeEffects(), target);
                    if (targetAmp == null || targetAmp != 0) {
                        continue;
                    }
                    int sideEffects = brew.activeEffects().size() - 1;
                    boolean hasRare = countA >= 2 || countB >= 2;
                    int totalAspects = aspectsA + aspectMap.get(itemB).size();
                    CauldronCandidate cand = new CauldronCandidate(
                            inputs, false, brew, sideEffects, hasRare, totalAspects,
                            idA, itemIdString(itemB)
                    );
                    if (sideEffects == 0) {
                        if (bestCleanPair == null || cand.comparePair(bestCleanPair) < 0) {
                            bestCleanPair = cand;
                        }
                    } else if (bestDirtyPair == null || cand.comparePair(bestDirtyPair) < 0) {
                        bestDirtyPair = cand;
                    }
                }
            }

            // Strict priority: 1) clean 2-item pair -> 2) solo rare -> 3) min-side-effect 2-item pair
            CauldronCandidate chosen = bestCleanPair != null
                    ? bestCleanPair
                    : (bestSoloRare != null ? bestSoloRare : bestDirtyPair);
            if (chosen == null) {
                continue;
            }

            List<ItemStack> outputs = buildCauldronOutputStacks(target, chosen.brew);
            ResourceLocation recipeId = ResourceLocation.fromNamespaceAndPath(
                    AspectAlchemyMod.MOD_ID,
                    "cauldron_brew/" + targetId.getNamespace() + "_" + targetId.getPath()
            );
            displays.add(new CauldronBrewDisplay(
                    recipeId,
                    target,
                    chosen.inputs,
                    chosen.soloRare,
                    outputs,
                    chosen.sideEffects == 0
            ));
        }
        return displays;
    }

    private static List<ItemStack> buildCauldronOutputStacks(
            Holder<MobEffect> target,
            AlchemyEngine.BrewResult brew
    ) {
        List<ItemStack> outputs = new ArrayList<>(5);
        boolean cleanSingleLevel1 = brew.activeEffects().size() == 1
                && brew.activeEffects().get(0).getAmplifier() == 0;
        if (cleanSingleLevel1) {
            findStandardVanillaPotion(target).ifPresent(vanillaPotion ->
                    outputs.add(PotionContents.createItemStack(Items.POTION, vanillaPotion))
            );
        }
        outputs.add(PotionStackAdapter.createPotionStack(Items.POTION, brew));
        outputs.add(createFullBrewedMultiUse(ModItems.POTION_SMALL.get(), brew));
        outputs.add(createFullBrewedMultiUse(ModItems.POTION_MEDIUM.get(), brew));
        outputs.add(createFullBrewedMultiUse(ModItems.POTION_LARGE.get(), brew));
        return List.copyOf(outputs);
    }

    private static ItemStack createFullBrewedMultiUse(Item item, AlchemyEngine.BrewResult brew) {
        ItemStack stack = PotionStackAdapter.createPotionStack(item, brew);
        if (item instanceof MultiUsePotionItem multi) {
            int maxSips = multi.getMaxSips(stack);
            PotionStackAdapter.setSipsLeft(stack, maxSips, maxSips);
        }
        return stack;
    }

    private static Optional<Holder.Reference<Potion>> findStandardVanillaPotion(Holder<MobEffect> target) {
        Holder.Reference<Potion> best = null;
        int bestScore = Integer.MAX_VALUE;
        String bestId = "";
        for (Holder.Reference<Potion> holder : BuiltInRegistries.POTION.holders().toList()) {
            List<MobEffectInstance> effects = holder.value().getEffects();
            if (effects.size() != 1) {
                continue;
            }
            MobEffectInstance eff = effects.get(0);
            if (!eff.getEffect().equals(target) || eff.getAmplifier() != 0) {
                continue;
            }
            ResourceLocation id = holder.key().location();
            String path = id.getPath();
            int score;
            if (!path.startsWith("long_") && !path.startsWith("strong_")) {
                score = 0;
            } else if (path.startsWith("long_")) {
                score = 1;
            } else {
                score = 2;
            }
            String idStr = id.toString();
            if (best == null || score < bestScore || (score == bestScore && idStr.compareTo(bestId) < 0)) {
                best = holder;
                bestScore = score;
                bestId = idStr;
            }
        }
        return Optional.ofNullable(best);
    }

    private static @Nullable Integer findEffectAmplifier(List<MobEffectInstance> effects, Holder<MobEffect> target) {
        for (MobEffectInstance inst : effects) {
            if (inst.getEffect().equals(target)) {
                return inst.getAmplifier();
            }
        }
        return null;
    }

    private static String itemIdString(Item item) {
        ResourceLocation id = BuiltInRegistries.ITEM.getKey(item);
        return id != null ? id.toString() : "";
    }

    private static String effectIdString(Holder<MobEffect> effect) {
        ResourceLocation id = BuiltInRegistries.MOB_EFFECT.getKey(effect.value());
        return id != null ? id.toString() : "";
    }

    private record CauldronCandidate(
            List<ItemStack> inputs,
            boolean soloRare,
            AlchemyEngine.BrewResult brew,
            int sideEffects,
            boolean hasRare,
            int totalAspects,
            String idA,
            String idB
    ) {
        int comparePair(CauldronCandidate other) {
            int cmp = Integer.compare(this.sideEffects, other.sideEffects);
            if (cmp != 0) return cmp;
            cmp = Boolean.compare(this.hasRare, other.hasRare);
            if (cmp != 0) return cmp;
            cmp = Integer.compare(this.totalAspects, other.totalAspects);
            if (cmp != 0) return cmp;
            cmp = this.idA.compareTo(other.idA);
            if (cmp != 0) return cmp;
            return this.idB.compareTo(other.idB);
        }

        int compareSolo(CauldronCandidate other) {
            int cmp = Integer.compare(this.sideEffects, other.sideEffects);
            if (cmp != 0) return cmp;
            cmp = Integer.compare(this.totalAspects, other.totalAspects);
            if (cmp != 0) return cmp;
            return this.idA.compareTo(other.idA);
        }
    }

    public static List<NeutralizerDisplay> buildNeutralizerDisplays() {
        List<NeutralizerDisplay> displays = new ArrayList<>();
        Set<String> seenKeys = new LinkedHashSet<>();
        Component label = Component.literal("10s");

        // 1. 4 side-effect cleansing showcase cards first (computed via live AlchemyEngine)
        addNeutralizerEntry(
                displays, seenKeys, "showcase_strength_poison",
                List.of(effectSpec(ResourceLocation.withDefaultNamespace("strength"), 0),
                        effectSpec(ResourceLocation.withDefaultNamespace("poison"), 0)),
                List.of(effectSpec(ResourceLocation.withDefaultNamespace("regeneration"), 0)),
                label, false
        );
        addNeutralizerEntry(
                displays, seenKeys, "showcase_blindness_poison",
                List.of(effectSpec(ResourceLocation.withDefaultNamespace("blindness"), 0),
                        effectSpec(ResourceLocation.withDefaultNamespace("poison"), 0)),
                List.of(effectSpec(ResourceLocation.withDefaultNamespace("regeneration"), 0)),
                label, false
        );
        addNeutralizerEntry(
                displays, seenKeys, "showcase_bad_omen_levitation",
                List.of(effectSpec(ResourceLocation.withDefaultNamespace("bad_omen"), 0),
                        effectSpec(ResourceLocation.withDefaultNamespace("levitation"), 0)),
                List.of(effectSpec(ResourceLocation.withDefaultNamespace("slow_falling"), 0)),
                label, false
        );
        addNeutralizerEntry(
                displays, seenKeys, "showcase_insight_poison",
                List.of(effectSpec(ModEffects.INSIGHT_ID, 1),
                        effectSpec(ResourceLocation.withDefaultNamespace("poison"), 0)),
                List.of(effectSpec(ResourceLocation.withDefaultNamespace("regeneration"), 0)),
                label, false
        );

        // 2. 1 level-by-level cancellation demo per active opposing pair (with vanilla inputs first for 'U' lookup)
        List<AlchemyEngine.OpposingPair> pairs = AlchemyEngine.getOpposingPairs();
        int index = 0;
        for (AlchemyEngine.OpposingPair pair : pairs) {
            if (addNeutralizerEntry(
                    displays, seenKeys,
                    index + "_" + pair.first().getPath() + "_" + pair.second().getPath(),
                    List.of(effectSpec(pair.first(), 0)),
                    List.of(effectSpec(pair.second(), 0)),
                    label, true
            )) {
                index++;
            }
        }

        // 3. Per-effect cleansing demo for EVERY effect present in AspectAlchemyData (incl. Insight & vanilla potions)
        Set<ResourceLocation> targetEffectIds = new LinkedHashSet<>();
        for (List<Holder<MobEffect>> effs : AspectAlchemyData.getAspectMap().values()) {
            for (Holder<MobEffect> eff : effs) {
                ResourceLocation id = BuiltInRegistries.MOB_EFFECT.getKey(eff.value());
                if (id != null) {
                    targetEffectIds.add(id);
                }
            }
        }
        // Include Insight even if datapack happens to be empty during early inspection
        if (ModEffects.getInsightHolder().isPresent()) {
            targetEffectIds.add(ModEffects.INSIGHT_ID);
        }

        // Build ordered preference list of (sideEffect, cleanser) candidates from active opposing pairs
        List<AlchemyEngine.OpposingPair> orientedPairs = buildPreferredCleansingPairs(pairs);
        List<ResourceLocation> sortedEffects = new ArrayList<>(targetEffectIds);
        sortedEffects.sort(Comparator.comparing(ResourceLocation::toString));

        for (ResourceLocation targetId : sortedEffects) {
            Optional<Holder.Reference<MobEffect>> targetOpt = BuiltInRegistries.MOB_EFFECT.getHolder(targetId);
            if (targetOpt.isEmpty()) {
                continue;
            }
            for (AlchemyEngine.OpposingPair sc : orientedPairs) {
                ResourceLocation sideId = sc.first();
                ResourceLocation cleanserId = sc.second();
                if (sideId.equals(targetId) || cleanserId.equals(targetId)) {
                    continue;
                }
                Optional<Holder.Reference<MobEffect>> sideOpt = BuiltInRegistries.MOB_EFFECT.getHolder(sideId);
                Optional<Holder.Reference<MobEffect>> cleanserOpt = BuiltInRegistries.MOB_EFFECT.getHolder(cleanserId);
                if (sideOpt.isEmpty() || cleanserOpt.isEmpty()) {
                    continue;
                }
                MobEffectInstance targetInst = createBrewEffectInstance(targetOpt.get(), 0);
                MobEffectInstance sideInst = createBrewEffectInstance(sideOpt.get(), 0);
                MobEffectInstance cleanserInst = createBrewEffectInstance(cleanserOpt.get(), 0);
                AlchemyEngine.NeutralizeResult test = AlchemyEngine.neutralizeEffects(
                        List.of(targetInst, sideInst),
                        List.of(cleanserInst)
                );
                if (!test.changed()
                        || test.remainingEffects().size() != 1
                        || !test.remainingEffects().get(0).getEffect().equals(targetOpt.get())
                        || test.remainingEffects().get(0).getAmplifier() != 0) {
                    continue;
                }
                addNeutralizerEntry(
                        displays, seenKeys,
                        "cleanse_" + targetId.getNamespace() + "_" + targetId.getPath(),
                        List.of(effectSpec(targetId, 0), effectSpec(sideId, 0)),
                        List.of(effectSpec(cleanserId, 0)),
                        label, false
                );
                break;
            }
        }

        return displays;
    }

    private static List<AlchemyEngine.OpposingPair> buildPreferredCleansingPairs(List<AlchemyEngine.OpposingPair> pairs) {
        ResourceLocation poison = ResourceLocation.withDefaultNamespace("poison");
        ResourceLocation regen = ResourceLocation.withDefaultNamespace("regeneration");
        ResourceLocation slowness = ResourceLocation.withDefaultNamespace("slowness");
        ResourceLocation speed = ResourceLocation.withDefaultNamespace("speed");

        List<AlchemyEngine.OpposingPair> ordered = new ArrayList<>();
        // Prefer poison->regeneration, then slowness->speed, then any active pair in both orientations
        for (AlchemyEngine.OpposingPair p : pairs) {
            if ((p.first().equals(poison) && p.second().equals(regen))
                    || (p.first().equals(regen) && p.second().equals(poison))) {
                ordered.add(new AlchemyEngine.OpposingPair(poison, regen));
                break;
            }
        }
        for (AlchemyEngine.OpposingPair p : pairs) {
            if ((p.first().equals(slowness) && p.second().equals(speed))
                    || (p.first().equals(speed) && p.second().equals(slowness))) {
                ordered.add(new AlchemyEngine.OpposingPair(slowness, speed));
                break;
            }
        }
        for (AlchemyEngine.OpposingPair p : pairs) {
            ordered.add(new AlchemyEngine.OpposingPair(p.first(), p.second()));
            ordered.add(new AlchemyEngine.OpposingPair(p.second(), p.first()));
        }
        return ordered;
    }

    private record EffectSpec(ResourceLocation id, int amplifier) {}

    private static EffectSpec effectSpec(ResourceLocation id, int amplifier) {
        return new EffectSpec(id, amplifier);
    }

    private static boolean addNeutralizerEntry(
            List<NeutralizerDisplay> out,
            Set<String> seenKeys,
            String pathSuffix,
            List<EffectSpec> recipientSpecs,
            List<EffectSpec> neutralizerSpecs,
            Component label,
            boolean includeVanillaOnInputs
    ) {
        List<MobEffectInstance> recEffects = resolveEffectSpecs(recipientSpecs);
        List<MobEffectInstance> neutEffects = resolveEffectSpecs(neutralizerSpecs);
        if (recEffects == null || neutEffects == null) {
            return false;
        }
        AlchemyEngine.NeutralizeResult neutralized = AlchemyEngine.neutralizeEffects(recEffects, neutEffects);
        if (!neutralized.changed()) {
            return false;
        }
        String key = effectListKey(recEffects) + "|" + effectListKey(neutEffects) + "|" + effectListKey(neutralized.remainingEffects());
        if (!seenKeys.add(key)) {
            return false;
        }

        List<ItemStack> recOptions = includeVanillaOnInputs
                ? buildSingleOrBrewedOptions(recEffects, false)
                : List.of(createBrewedPotion(recEffects));
        List<ItemStack> neutOptions = includeVanillaOnInputs
                ? buildSingleOrBrewedOptions(neutEffects, false)
                : List.of(createBrewedPotion(neutEffects));
        List<ItemStack> resultOptions = neutralized.remainingEffects().isEmpty()
                ? List.of(PotionContents.createItemStack(Items.POTION, Potions.WATER))
                : buildSingleOrBrewedOptions(neutralized.remainingEffects(), true);

        ResourceLocation id = ResourceLocation.fromNamespaceAndPath(
                AspectAlchemyMod.MOD_ID,
                "neutralizer/" + pathSuffix
        );
        out.add(new NeutralizerDisplay(id, recOptions, neutOptions, new ItemStack(Items.BLAZE_POWDER), resultOptions, label));
        return true;
    }

    private static List<ItemStack> buildSingleOrBrewedOptions(List<MobEffectInstance> effects, boolean includeAllSizes) {
        AlchemyEngine.BrewResult brew = AlchemyEngine.buildBrewResult(effects, null);
        if (includeAllSizes && effects.size() == 1 && effects.get(0).getAmplifier() == 0) {
            return buildCauldronOutputStacks(effects.get(0).getEffect(), brew);
        }
        List<ItemStack> list = new ArrayList<>(includeAllSizes ? 4 : 2);
        if (effects.size() == 1 && effects.get(0).getAmplifier() == 0) {
            findStandardVanillaPotion(effects.get(0).getEffect()).ifPresent(vanillaPotion ->
                    list.add(PotionContents.createItemStack(Items.POTION, vanillaPotion))
            );
        }
        list.add(PotionStackAdapter.createPotionStack(Items.POTION, brew));
        if (includeAllSizes) {
            list.add(createFullBrewedMultiUse(ModItems.POTION_SMALL.get(), brew));
            list.add(createFullBrewedMultiUse(ModItems.POTION_MEDIUM.get(), brew));
            list.add(createFullBrewedMultiUse(ModItems.POTION_LARGE.get(), brew));
        }
        return List.copyOf(list);
    }

    private static String effectListKey(List<MobEffectInstance> effects) {
        if (effects.isEmpty()) {
            return "empty";
        }
        List<String> parts = new ArrayList<>(effects.size());
        for (MobEffectInstance inst : effects) {
            ResourceLocation id = BuiltInRegistries.MOB_EFFECT.getKey(inst.getEffect().value());
            parts.add((id != null ? id.toString() : "unknown") + "@" + inst.getAmplifier());
        }
        parts.sort(String::compareTo);
        return String.join(",", parts);
    }

    private static @Nullable List<MobEffectInstance> resolveEffectSpecs(List<EffectSpec> specs) {
        List<MobEffectInstance> list = new ArrayList<>(specs.size());
        for (EffectSpec spec : specs) {
            Optional<Holder.Reference<MobEffect>> holder = BuiltInRegistries.MOB_EFFECT.getHolder(spec.id());
            if (holder.isEmpty()) {
                return null;
            }
            list.add(createBrewEffectInstance(holder.get(), spec.amplifier()));
        }
        return list;
    }

    private static MobEffectInstance createBrewEffectInstance(Holder<MobEffect> effect, int amplifier) {
        int duration = effect.value().isInstantenous() ? 1 : AlchemyConfig.get().baseEffectDuration;
        return new MobEffectInstance(effect, duration, amplifier, false, true, true);
    }

    private static ItemStack createBrewedPotion(List<MobEffectInstance> effects) {
        AlchemyEngine.BrewResult brew = AlchemyEngine.buildBrewResult(effects, null);
        return PotionStackAdapter.createPotionStack(Items.POTION, brew);
    }

    public static void renderNeutralizerBackground(GuiGraphics graphics, int x, int y) {
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
        graphics.blit(
                NEUTRALIZER_TEXTURE,
                x + NEUTRALIZER_PAD,
                y + NEUTRALIZER_PAD,
                NEUTRALIZER_TEX_U,
                NEUTRALIZER_TEX_V,
                NEUTRALIZER_TEX_W,
                NEUTRALIZER_TEX_H,
                256,
                256
        );

        // Filled blaze-powder fuel bar matching neutralizer_stand.png slot channel (60,44..77,47)
        int fx = x + NEUTRALIZER_FUEL_BAR_X;
        int fy = y + NEUTRALIZER_FUEL_BAR_Y;
        graphics.fill(fx, fy, fx + NEUTRALIZER_FUEL_BAR_W, fy + 1, 0xFFFFD84A);
        graphics.fill(fx, fy + 1, fx + NEUTRALIZER_FUEL_BAR_W, fy + 3, 0xFFFF981A);
        graphics.fill(fx, fy + 3, fx + NEUTRALIZER_FUEL_BAR_W, fy + NEUTRALIZER_FUEL_BAR_H, 0xFFC25C0C);
    }

    public static void renderNeutralizerProgress(GuiGraphics graphics, int x, int y) {
        float progress = (System.currentTimeMillis() % NEUTRALIZER_DURATION_MS) / (float) NEUTRALIZER_DURATION_MS;
        int fillWidth = Mth.clamp(Math.round(NEUTRALIZER_PROG_BAR_W * progress), 0, NEUTRALIZER_PROG_BAR_W);
        if (fillWidth <= 0) {
            return;
        }
        // Fill right-to-left (neutralizer slot 2 flowing into recipient slot 0), matching BrewingStandScreenMixin
        int endX = x + NEUTRALIZER_PROG_BAR_X + NEUTRALIZER_PROG_BAR_W;
        int startX = endX - fillWidth;
        int startY = y + NEUTRALIZER_PROG_BAR_Y;
        graphics.fill(startX, startY, endX, startY + 1, 0xFF7CEBE2);
        graphics.fill(startX, startY + 1, endX, startY + 3, 0xFF39B5AE);
        graphics.fill(startX, startY + 3, endX, startY + NEUTRALIZER_PROG_BAR_H, 0xFF237D7A);
    }

    public static List<HoneyCraftDisplay> buildHoneyBlockDisplays() {
        ItemStack honeyBlock = new ItemStack(Items.HONEY_BLOCK);
        List<HoneyCraftDisplay> list = new ArrayList<>(3);

        // 4 x 1-sip vanilla honey bottles
        list.add(new HoneyCraftDisplay(
                ResourceLocation.fromNamespaceAndPath(AspectAlchemyMod.MOD_ID, "honey_craft/vanilla_x4"),
                List.of(
                        new ItemStack(Items.HONEY_BOTTLE),
                        new ItemStack(Items.HONEY_BOTTLE),
                        new ItemStack(Items.HONEY_BOTTLE),
                        new ItemStack(Items.HONEY_BOTTLE)
                ),
                honeyBlock.copy(),
                List.of(new ItemStack(Items.GLASS_BOTTLE, 4))
        ));

        // 2 x 2-sip small honey bottles
        list.add(new HoneyCraftDisplay(
                ResourceLocation.fromNamespaceAndPath(AspectAlchemyMod.MOD_ID, "honey_craft/small_x2"),
                List.of(
                        new ItemStack(ModItems.HONEY_BOTTLE_SMALL.get()),
                        new ItemStack(ModItems.HONEY_BOTTLE_SMALL.get())
                ),
                honeyBlock.copy(),
                List.of(new ItemStack(ModItems.GLASS_BOTTLE_SMALL.get(), 2))
        ));

        // 1 x 4-sip large honey bottle
        list.add(new HoneyCraftDisplay(
                ResourceLocation.fromNamespaceAndPath(AspectAlchemyMod.MOD_ID, "honey_craft/large_x1"),
                List.of(new ItemStack(ModItems.HONEY_BOTTLE_LARGE.get())),
                honeyBlock.copy(),
                List.of(new ItemStack(ModItems.GLASS_BOTTLE_LARGE.get()))
        ));

        return list;
    }

    public static List<WeaponOilDisplay> buildWeaponOilDisplays() {
        List<WeaponOilDisplay> list = new ArrayList<>(2);

        ItemStack sword = new ItemStack(Items.IRON_SWORD);
        ItemStack swiftBottle = createSingleEffectPotion(MobEffects.MOVEMENT_SPEED, 3600, 0);
        ItemStack coatedSword = sword.copy();
        BattleOilHelper.applyOilSip(
                coatedSword,
                List.of(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 3600, 0)),
                swiftBottle.getOrDefault(DataComponents.POTION_CONTENTS, PotionContents.EMPTY).getColor(),
                1.0F
        );
        list.add(new WeaponOilDisplay(
                ResourceLocation.fromNamespaceAndPath(AspectAlchemyMod.MOD_ID, "weapon_oil/sword_swiftness"),
                sword,
                swiftBottle,
                coatedSword
        ));

        ItemStack axe = new ItemStack(Items.DIAMOND_AXE);
        MobEffectInstance strEffect = new MobEffectInstance(MobEffects.DAMAGE_BOOST, 3600, 0);
        ItemStack strBottle = new ItemStack(ModItems.POTION_SMALL.get());
        int strColor = MobEffects.DAMAGE_BOOST.value().getColor() & 0x00FFFFFF;
        strBottle.set(DataComponents.POTION_CONTENTS, new PotionContents(Optional.empty(), Optional.of(strColor), List.of(strEffect)));
        PotionStackAdapter.setSipsLeft(strBottle, 2, 2);
        ItemStack coatedAxe = axe.copy();
        BattleOilHelper.applyOilSip(
                coatedAxe,
                List.of(strEffect),
                strColor,
                1.0F
        );
        list.add(new WeaponOilDisplay(
                ResourceLocation.fromNamespaceAndPath(AspectAlchemyMod.MOD_ID, "weapon_oil/axe_strength"),
                axe,
                strBottle,
                coatedAxe
        ));

        return list;
    }

    private static ItemStack createSingleEffectPotion(Holder<MobEffect> effect, int duration, int amplifier) {
        ItemStack stack = new ItemStack(Items.POTION);
        MobEffectInstance inst = new MobEffectInstance(effect, duration, amplifier);
        int color = effect.value().getColor() & 0x00FFFFFF;
        PotionContents contents = new PotionContents(Optional.empty(), Optional.of(color), List.of(inst));
        stack.set(DataComponents.POTION_CONTENTS, contents);
        return stack;
    }

    public static void renderAspectSprite(
            GuiGraphics graphics,
            @Nullable Holder<MobEffect> effect,
            boolean masked,
            int x,
            int y,
            int size,
            int power
    ) {
        if (masked || effect == null) {
            graphics.fill(x, y, x + size, y + size, 0xFF282038);
            graphics.fill(x, y, x + size, y + 1, 0xFF6B5A8E);
            graphics.fill(x, y + size - 1, x + size, y + size, 0xFF6B5A8E);
            graphics.fill(x, y, x + 1, y + size, 0xFF6B5A8E);
            graphics.fill(x + size - 1, y, x + size, y + size, 0xFF6B5A8E);
            var font = Minecraft.getInstance().font;
            String q = "?";
            graphics.drawString(font, q, x + (size - font.width(q)) / 2, y + (size - 8) / 2 + 1, 0xFFD0C4F0, true);
        } else {
            ResourceLocation id = BuiltInRegistries.MOB_EFFECT.getKey(effect.value());
            if (id != null) {
                ResourceLocation tex = ResourceLocation.fromNamespaceAndPath(
                        id.getNamespace(),
                        "textures/mob_effect/" + id.getPath() + ".png"
                );
                RenderSystem.enableBlend();
                RenderSystem.defaultBlendFunc();
                RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
                graphics.blit(tex, x, y, 0, 0, size, size, size, size);
                RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
            }
        }

        if (power >= 2) {
            var font = Minecraft.getInstance().font;
            String badge = "\u00D7" + power;
            var pose = graphics.pose();
            pose.pushPose();
            pose.translate(x + size - 1.0F, y + size - 5.0F, 200.0F);
            pose.scale(0.65F, 0.65F, 1.0F);
            graphics.drawString(font, badge, -font.width(badge), 0, 0xFFFFD54A, true);
            pose.popPose();
        }
    }

    public static List<Component> buildAspectTooltip(@Nullable Holder<MobEffect> effect, boolean masked, int power) {
        if (masked || effect == null) {
            return List.of(Component.literal("???").withStyle(s -> s.withColor(0x9A8CB8)));
        }
        Component name = effect.value().getDisplayName();
        if (power >= 2) {
            return List.of(name.copy().append(" (\u00D7" + power + ")"));
        }
        return List.of(name);
    }

    /**
     * Deterministic subtype/comparison key for potion bottles across EMI, JEI, and REI.
     * Uses effective (effectId:amplifier) pairs from both base {@code potion} and {@code customEffects}
     * so sips left, custom names, and minor duration differences do not split recipe lookups.
     */
    public static String getPotionSubtypeKey(ItemStack stack) {
        if (stack.isEmpty()) {
            return "";
        }
        PotionContents contents = stack.get(DataComponents.POTION_CONTENTS);
        if (contents == null) {
            return "";
        }
        List<String> effects = new ArrayList<>();
        for (MobEffectInstance inst : contents.getAllEffects()) {
            ResourceLocation id = BuiltInRegistries.MOB_EFFECT.getKey(inst.getEffect().value());
            if (id != null) {
                effects.add(id + ":" + inst.getAmplifier());
            }
        }
        if (!effects.isEmpty()) {
            effects.sort(String::compareTo);
            return String.join(",", effects);
        }
        return contents.potion()
                .flatMap(Holder::unwrapKey)
                .map(k -> k.location().toString())
                .orElse("");
    }
}
