package nezerx.aspectalchemy.compat.viewer;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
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
 * Pure-common snapshot &amp; rendering helper shared by optional {@code JEI} and {@code REI}
 * integrations on Minecraft 26.4. Contains zero viewer or Modonomicon imports.
 */
public final class RecipeViewerDataHelper {
    public static final Identifier UNKNOWN_ASPECT_ID =
            Identifier.fromNamespaceAndPath(AspectAlchemyMod.MOD_ID, "unknown_aspect");

    public static final Identifier CATEGORY_CAULDRON_BREWING =
            Identifier.fromNamespaceAndPath(AspectAlchemyMod.MOD_ID, "cauldron_brewing");
    public static final Identifier CATEGORY_ASPECTS =
            Identifier.fromNamespaceAndPath(AspectAlchemyMod.MOD_ID, "aspects");
    public static final Identifier CATEGORY_NEUTRALIZER =
            Identifier.fromNamespaceAndPath(AspectAlchemyMod.MOD_ID, "neutralizer");
    public static final Identifier CATEGORY_HONEY_CRAFT =
            Identifier.fromNamespaceAndPath(AspectAlchemyMod.MOD_ID, "honey_block_craft");
    public static final Identifier CATEGORY_WEAPON_OIL =
            Identifier.fromNamespaceAndPath(AspectAlchemyMod.MOD_ID, "weapon_oil");

    // Exact cropped layout from assets/aspectalchemy/textures/gui/container/neutralizer_stand.png (256x256)
    public static final Identifier NEUTRALIZER_TEXTURE =
            Identifier.fromNamespaceAndPath(AspectAlchemyMod.MOD_ID, "textures/gui/container/neutralizer_stand.png");
    public static final int NEUTRALIZER_TEX_U = 16;
    public static final int NEUTRALIZER_TEX_V = 16;
    public static final int NEUTRALIZER_TEX_W = 103;
    public static final int NEUTRALIZER_TEX_H = 52;
    public static final int NEUTRALIZER_PAD = 4;
    public static final int NEUTRALIZER_FUEL_ITEM_X = NEUTRALIZER_PAD + 1;
    public static final int NEUTRALIZER_FUEL_ITEM_Y = NEUTRALIZER_PAD + 1;
    public static final int NEUTRALIZER_RECIP_ITEM_X = NEUTRALIZER_PAD + 40;
    public static final int NEUTRALIZER_RECIP_ITEM_Y = NEUTRALIZER_PAD + 35;
    public static final int NEUTRALIZER_NEUT_ITEM_X = NEUTRALIZER_PAD + 86;
    public static final int NEUTRALIZER_NEUT_ITEM_Y = NEUTRALIZER_PAD + 35;
    public static final int NEUTRALIZER_FUEL_BAR_X = NEUTRALIZER_PAD + 44;
    public static final int NEUTRALIZER_FUEL_BAR_Y = NEUTRALIZER_PAD + 28;
    public static final int NEUTRALIZER_FUEL_BAR_W = 18;
    public static final int NEUTRALIZER_FUEL_BAR_H = 4;
    public static final int NEUTRALIZER_PROG_BAR_X = NEUTRALIZER_PAD + 61;
    public static final int NEUTRALIZER_PROG_BAR_Y = NEUTRALIZER_PAD + 41;
    public static final int NEUTRALIZER_PROG_BAR_W = 20;
    public static final int NEUTRALIZER_PROG_BAR_H = 4;
    public static final int NEUTRALIZER_DURATION_MS = 10000;
    public static final int NEUTRALIZER_DURATION_TICKS = 200;

    public record AspectDisplay(
            Identifier id,
            @Nullable Holder<MobEffect> effect,
            int power,
            boolean masked
    ) {
        public static AspectDisplay masked(int power) {
            return new AspectDisplay(UNKNOWN_ASPECT_ID, null, Math.max(1, power), true);
        }
    }

    public record ItemAspectDisplay(
            Identifier recipeId,
            ItemStack item,
            List<AspectDisplay> aspects
    ) {}

    public record CauldronBrewDisplay(
            Identifier recipeId,
            Holder<MobEffect> targetEffect,
            List<ItemStack> inputs,
            boolean soloRare,
            List<ItemStack> outputs,
            boolean clean
    ) {}

    public record NeutralizerDisplay(
            Identifier recipeId,
            List<ItemStack> recipientOptions,
            List<ItemStack> neutralizerOptions,
            ItemStack fuel,
            List<ItemStack> resultOptions,
            Component label
    ) {}

    public record HoneyCraftDisplay(
            Identifier recipeId,
            List<ItemStack> inputs,
            ItemStack output,
            List<ItemStack> remainders
    ) {}

    public record WeaponOilDisplay(
            Identifier recipeId,
            ItemStack weapon,
            ItemStack bottle,
            ItemStack output
    ) {}

    private RecipeViewerDataHelper() {}

    public static boolean shouldShowAspect(Identifier itemId, Identifier effectId) {
        return !AlchemyConfig.get().hideUndiscoveredInRecipeViewers
                || ClientDiscoveryCache.isDiscovered(itemId, effectId);
    }

    public static List<ItemAspectDisplay> buildItemAspectDisplays() {
        List<ItemAspectDisplay> result = new ArrayList<>();
        List<Item> items = new ArrayList<>(AspectAlchemyData.getAspectMap().keySet());
        items.sort(Comparator.comparing(RecipeViewerDataHelper::itemIdString));

        for (Item item : items) {
            Identifier itemId = BuiltInRegistries.ITEM.getKey(item);
            if (itemId == null) {
                continue;
            }
            List<AspectAlchemyData.AspectEntry> grouped = AspectAlchemyData.getGroupedAspects(item);
            List<AspectDisplay> displays = new ArrayList<>(grouped.size());
            for (AspectAlchemyData.AspectEntry entry : grouped) {
                Identifier effId = BuiltInRegistries.MOB_EFFECT.getKey(entry.effect().value());
                if (effId != null && shouldShowAspect(itemId, effId)) {
                    displays.add(new AspectDisplay(effId, entry.effect(), entry.power(), false));
                } else {
                    displays.add(AspectDisplay.masked(entry.power()));
                }
            }
            Identifier recipeId = Identifier.fromNamespaceAndPath(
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
            Identifier itemId = BuiltInRegistries.ITEM.getKey(mapEntry.getKey());
            if (itemId == null) {
                continue;
            }
            for (Holder<MobEffect> eff : mapEntry.getValue()) {
                Identifier effId = BuiltInRegistries.MOB_EFFECT.getKey(eff.value());
                if (effId != null && (revealAll || ClientDiscoveryCache.isDiscovered(itemId, effId))) {
                    visible.add(eff);
                }
            }
        }
        List<Holder<MobEffect>> sorted = new ArrayList<>(visible);
        sorted.sort(Comparator.comparing(RecipeViewerDataHelper::effectIdString));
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
            Identifier targetId = BuiltInRegistries.MOB_EFFECT.getKey(target.value());
            if (targetId == null) {
                continue;
            }

            CauldronCandidate bestCleanPair = null;
            CauldronCandidate bestSoloRare = null;
            CauldronCandidate bestDirtyPair = null;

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

            CauldronCandidate chosen = bestCleanPair != null
                    ? bestCleanPair
                    : (bestSoloRare != null ? bestSoloRare : bestDirtyPair);
            if (chosen == null) {
                continue;
            }

            List<ItemStack> outputs = buildCauldronOutputStacks(target, chosen.brew);
            Identifier recipeId = Identifier.fromNamespaceAndPath(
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
        for (Holder.Reference<Potion> holder : BuiltInRegistries.POTION.listElements().toList()) {
            List<MobEffectInstance> effects = holder.value().getEffects();
            if (effects.size() != 1) {
                continue;
            }
            MobEffectInstance eff = effects.get(0);
            if (!eff.getEffect().equals(target) || eff.getAmplifier() != 0) {
                continue;
            }
            Identifier id = holder.key().identifier();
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
        Identifier id = BuiltInRegistries.ITEM.getKey(item);
        return id != null ? id.toString() : "";
    }

    private static String effectIdString(Holder<MobEffect> effect) {
        Identifier id = BuiltInRegistries.MOB_EFFECT.getKey(effect.value());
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

        // 1. Side-effect cleansing showcase cards (computed via live AlchemyEngine)
        addNeutralizerEntry(
                displays, seenKeys, "showcase_strength_poison",
                List.of(effectSpec(Identifier.withDefaultNamespace("strength"), 0),
                        effectSpec(Identifier.withDefaultNamespace("poison"), 0)),
                List.of(effectSpec(Identifier.withDefaultNamespace("regeneration"), 0)),
                label, false
        );
        addNeutralizerEntry(
                displays, seenKeys, "showcase_blindness_poison",
                List.of(effectSpec(Identifier.withDefaultNamespace("blindness"), 0),
                        effectSpec(Identifier.withDefaultNamespace("poison"), 0)),
                List.of(effectSpec(Identifier.withDefaultNamespace("regeneration"), 0)),
                label, false
        );
        addNeutralizerEntry(
                displays, seenKeys, "showcase_bad_omen_levitation",
                List.of(effectSpec(Identifier.withDefaultNamespace("bad_omen"), 0),
                        effectSpec(Identifier.withDefaultNamespace("levitation"), 0)),
                List.of(effectSpec(Identifier.withDefaultNamespace("slow_falling"), 0)),
                label, false
        );
        addNeutralizerEntry(
                displays, seenKeys, "showcase_insight_poison",
                List.of(effectSpec(ModEffects.INSIGHT_ID, 1),
                        effectSpec(Identifier.withDefaultNamespace("poison"), 0)),
                List.of(effectSpec(Identifier.withDefaultNamespace("regeneration"), 0)),
                label, false
        );

        // 2. 1 level-by-level cancellation demo per active opposing pair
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

        // 3. Per-effect cleansing demo for EVERY active 26.4 effect (incl. insight, freezing, breath_of_the_nautilus)
        Set<Identifier> targetEffectIds = new LinkedHashSet<>();
        for (List<Holder<MobEffect>> effs : AspectAlchemyData.getAspectMap().values()) {
            for (Holder<MobEffect> eff : effs) {
                Identifier id = BuiltInRegistries.MOB_EFFECT.getKey(eff.value());
                if (id != null) {
                    targetEffectIds.add(id);
                }
            }
        }
        if (ModEffects.getInsightHolder().isPresent()) {
            targetEffectIds.add(ModEffects.INSIGHT_ID);
        }
        Identifier freezingId = Identifier.withDefaultNamespace("freezing");
        if (BuiltInRegistries.MOB_EFFECT.containsKey(freezingId)) {
            targetEffectIds.add(freezingId);
        }
        Identifier nautilusId = Identifier.withDefaultNamespace("breath_of_the_nautilus");
        if (BuiltInRegistries.MOB_EFFECT.containsKey(nautilusId)) {
            targetEffectIds.add(nautilusId);
        }

        List<AlchemyEngine.OpposingPair> orientedPairs = buildPreferredCleansingPairs(pairs);
        List<Identifier> sortedEffects = new ArrayList<>(targetEffectIds);
        sortedEffects.sort(Comparator.comparing(Identifier::toString));

        for (Identifier targetId : sortedEffects) {
            Optional<Holder.Reference<MobEffect>> targetOpt = BuiltInRegistries.MOB_EFFECT.get(targetId);
            if (targetOpt.isEmpty()) {
                continue;
            }
            for (AlchemyEngine.OpposingPair sc : orientedPairs) {
                Identifier sideId = sc.first();
                Identifier cleanserId = sc.second();
                if (sideId.equals(targetId) || cleanserId.equals(targetId)) {
                    continue;
                }
                Optional<Holder.Reference<MobEffect>> sideOpt = BuiltInRegistries.MOB_EFFECT.get(sideId);
                Optional<Holder.Reference<MobEffect>> cleanserOpt = BuiltInRegistries.MOB_EFFECT.get(cleanserId);
                if (sideOpt.isEmpty() || cleanserOpt.isEmpty()) {
                    continue;
                }
                if (addNeutralizerEntry(
                        displays, seenKeys,
                        "cleanse_" + targetId.getNamespace() + "_" + targetId.getPath() + "_" + sideId.getPath(),
                        List.of(effectSpec(targetId, 0), effectSpec(sideId, 0)),
                        List.of(effectSpec(cleanserId, 0)),
                        label, false
                )) {
                    break;
                }
            }
        }
        return displays;
    }

    private static List<AlchemyEngine.OpposingPair> buildPreferredCleansingPairs(List<AlchemyEngine.OpposingPair> pairs) {
        Identifier poison = Identifier.withDefaultNamespace("poison");
        Identifier regen = Identifier.withDefaultNamespace("regeneration");
        Identifier slowness = Identifier.withDefaultNamespace("slowness");
        Identifier speed = Identifier.withDefaultNamespace("speed");

        List<AlchemyEngine.OpposingPair> ordered = new ArrayList<>();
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

    private record EffectSpec(Identifier id, int amplifier) {}

    private static EffectSpec effectSpec(Identifier id, int amplifier) {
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

        Identifier id = Identifier.fromNamespaceAndPath(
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
            Identifier id = BuiltInRegistries.MOB_EFFECT.getKey(inst.getEffect().value());
            parts.add((id != null ? id.toString() : "unknown") + "@" + inst.getAmplifier());
        }
        parts.sort(String::compareTo);
        return String.join(",", parts);
    }

    private static @Nullable List<MobEffectInstance> resolveEffectSpecs(List<EffectSpec> specs) {
        List<MobEffectInstance> list = new ArrayList<>(specs.size());
        for (EffectSpec spec : specs) {
            Optional<Holder.Reference<MobEffect>> holder = BuiltInRegistries.MOB_EFFECT.get(spec.id());
            if (holder.isEmpty()) {
                return null;
            }
            list.add(createBrewEffectInstance(holder.get(), spec.amplifier()));
        }
        return list;
    }

    private static MobEffectInstance createBrewEffectInstance(Holder<MobEffect> effect, int amplifier) {
        int duration = effect.value().isInstantaneous() ? 1 : AlchemyConfig.get().baseEffectDuration;
        return new MobEffectInstance(effect, duration, amplifier, false, true, true);
    }

    private static ItemStack createBrewedPotion(List<MobEffectInstance> effects) {
        AlchemyEngine.BrewResult brew = AlchemyEngine.buildBrewResult(effects, null);
        return PotionStackAdapter.createPotionStack(Items.POTION, brew);
    }

    public static void renderNeutralizerBackground(GuiGraphicsExtractor extractor, int x, int y) {
        extractor.blit(
                GuiPipeline.TEXTURED,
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

        int fx = x + NEUTRALIZER_FUEL_BAR_X;
        int fy = y + NEUTRALIZER_FUEL_BAR_Y;
        extractor.fill(fx, fy, fx + NEUTRALIZER_FUEL_BAR_W, fy + 1, 0xFFFFD84A);
        extractor.fill(fx, fy + 1, fx + NEUTRALIZER_FUEL_BAR_W, fy + 3, 0xFFFF981A);
        extractor.fill(fx, fy + 3, fx + NEUTRALIZER_FUEL_BAR_W, fy + NEUTRALIZER_FUEL_BAR_H, 0xFFC25C0C);
    }

    public static void renderNeutralizerProgress(GuiGraphicsExtractor extractor, int x, int y) {
        float progress = (System.currentTimeMillis() % NEUTRALIZER_DURATION_MS) / (float) NEUTRALIZER_DURATION_MS;
        int fillWidth = Math.clamp(Math.round(NEUTRALIZER_PROG_BAR_W * progress), 0, NEUTRALIZER_PROG_BAR_W);
        if (fillWidth <= 0) {
            return;
        }
        int endX = x + NEUTRALIZER_PROG_BAR_X + NEUTRALIZER_PROG_BAR_W;
        int startX = endX - fillWidth;
        int startY = y + NEUTRALIZER_PROG_BAR_Y;
        extractor.fill(startX, startY, endX, startY + 1, 0xFF7CEBE2);
        extractor.fill(startX, startY + 1, endX, startY + 3, 0xFF39B5AE);
        extractor.fill(startX, startY + 3, endX, startY + NEUTRALIZER_PROG_BAR_H, 0xFF237D7A);
    }

    public static List<HoneyCraftDisplay> buildHoneyBlockDisplays() {
        ItemStack honeyBlock = new ItemStack(Items.HONEY_BLOCK);
        List<HoneyCraftDisplay> list = new ArrayList<>(3);

        list.add(new HoneyCraftDisplay(
                Identifier.fromNamespaceAndPath(AspectAlchemyMod.MOD_ID, "honey_craft/vanilla_x4"),
                List.of(
                        new ItemStack(Items.HONEY_BOTTLE),
                        new ItemStack(Items.HONEY_BOTTLE),
                        new ItemStack(Items.HONEY_BOTTLE),
                        new ItemStack(Items.HONEY_BOTTLE)
                ),
                honeyBlock.copy(),
                List.of(new ItemStack(Items.GLASS_BOTTLE, 4))
        ));
        list.add(new HoneyCraftDisplay(
                Identifier.fromNamespaceAndPath(AspectAlchemyMod.MOD_ID, "honey_craft/small_x2"),
                List.of(
                        new ItemStack(ModItems.HONEY_BOTTLE_SMALL.get()),
                        new ItemStack(ModItems.HONEY_BOTTLE_SMALL.get())
                ),
                honeyBlock.copy(),
                List.of(new ItemStack(ModItems.GLASS_BOTTLE_SMALL.get(), 2))
        ));
        list.add(new HoneyCraftDisplay(
                Identifier.fromNamespaceAndPath(AspectAlchemyMod.MOD_ID, "honey_craft/large_x1"),
                List.of(new ItemStack(ModItems.HONEY_BOTTLE_LARGE.get())),
                honeyBlock.copy(),
                List.of(new ItemStack(ModItems.GLASS_BOTTLE_LARGE.get()))
        ));

        return list;
    }

    public static List<WeaponOilDisplay> buildWeaponOilDisplays() {
        List<WeaponOilDisplay> list = new ArrayList<>(2);

        ItemStack sword = new ItemStack(Items.IRON_SWORD);
        ItemStack swiftBottle = createSingleEffectPotion(MobEffects.SPEED, 3600, 0);
        ItemStack coatedSword = sword.copy();
        BattleOilHelper.applyOilSip(
                coatedSword,
                List.of(new MobEffectInstance(MobEffects.SPEED, 3600, 0)),
                swiftBottle.getOrDefault(DataComponents.POTION_CONTENTS, PotionContents.EMPTY).getColor(),
                1.0F
        );
        list.add(new WeaponOilDisplay(
                Identifier.fromNamespaceAndPath(AspectAlchemyMod.MOD_ID, "weapon_oil/sword_swiftness"),
                sword,
                swiftBottle,
                coatedSword
        ));

        ItemStack axe = new ItemStack(Items.DIAMOND_AXE);
        MobEffectInstance strEffect = new MobEffectInstance(MobEffects.STRENGTH, 3600, 0);
        ItemStack strBottle = new ItemStack(ModItems.POTION_SMALL.get());
        int strColor = MobEffects.STRENGTH.value().getColor() & 0x00FFFFFF;
        strBottle.set(DataComponents.POTION_CONTENTS, new PotionContents(Optional.empty(), Optional.of(strColor), List.of(strEffect), Optional.empty()));
        PotionStackAdapter.setSipsLeft(strBottle, 2, 2);
        ItemStack coatedAxe = axe.copy();
        BattleOilHelper.applyOilSip(
                coatedAxe,
                List.of(strEffect),
                strColor,
                1.0F
        );
        list.add(new WeaponOilDisplay(
                Identifier.fromNamespaceAndPath(AspectAlchemyMod.MOD_ID, "weapon_oil/axe_strength"),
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
        PotionContents contents = new PotionContents(Optional.empty(), Optional.of(color), List.of(inst), Optional.empty());
        stack.set(DataComponents.POTION_CONTENTS, contents);
        return stack;
    }

    public static void renderAspectSprite(
            GuiGraphicsExtractor extractor,
            @Nullable Holder<MobEffect> effect,
            boolean masked,
            int x,
            int y,
            int size,
            int power
    ) {
        if (masked || effect == null) {
            extractor.fill(x, y, x + size, y + size, 0xFF282038);
            extractor.fill(x, y, x + size, y + 1, 0xFF6B5A8E);
            extractor.fill(x, y + size - 1, x + size, y + size, 0xFF6B5A8E);
            extractor.fill(x, y, x + 1, y + size, 0xFF6B5A8E);
            extractor.fill(x + size - 1, y, x + size, y + size, 0xFF6B5A8E);
            var font = Minecraft.getInstance().font;
            String q = "?";
            extractor.text(font, q, x + (size - font.width(q)) / 2, y + (size - 8) / 2 + 1, 0xFFD0C4F0, true);
        } else {
            Identifier id = BuiltInRegistries.MOB_EFFECT.getKey(effect.value());
            if (id != null) {
                Identifier tex = Identifier.fromNamespaceAndPath(
                        id.getNamespace(),
                        "textures/mob_effect/" + id.getPath() + ".png"
                );
                extractor.blit(GuiPipeline.TEXTURED, tex, x, y, 0, 0, size, size, size, size);
            }
        }

        if (power >= 2) {
            var font = Minecraft.getInstance().font;
            String badge = "\u00D7" + power;
            var pose = extractor.pose();
            pose.pushMatrix();
            pose.translate(x + size - 1.0F, y + size - 5.0F);
            pose.scale(0.65F, 0.65F);
            extractor.text(font, badge, -font.width(badge), 0, 0xFFFFD54A, true);
            pose.popMatrix();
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
     * Deterministic subtype/comparison key for potion bottles across JEI and REI.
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
            Identifier id = BuiltInRegistries.MOB_EFFECT.getKey(inst.getEffect().value());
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
                .map(k -> k.identifier().toString())
                .orElse("");
    }
}
