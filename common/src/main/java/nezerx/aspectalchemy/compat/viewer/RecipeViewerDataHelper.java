package nezerx.aspectalchemy.compat.viewer;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.Potion;
import net.minecraft.world.item.alchemy.PotionUtils;
import nezerx.aspectalchemy.AspectAlchemyMod;
import nezerx.aspectalchemy.alchemy.AlchemyEngine;
import nezerx.aspectalchemy.alchemy.BattleOilHelper;
import nezerx.aspectalchemy.client.ClientDiscoveryCache;
import nezerx.aspectalchemy.config.AlchemyConfig;
import nezerx.aspectalchemy.data.AspectAlchemyData;
import nezerx.aspectalchemy.init.ModEffects;
import nezerx.aspectalchemy.init.ModItems;
import nezerx.aspectalchemy.item.MultiUseFluidBottleItem;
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
 * {@code REI} integrations on Minecraft 1.20.1. Contains zero viewer or Modonomicon imports.
 */
public final class RecipeViewerDataHelper {
    public static final ResourceLocation UNKNOWN_ASPECT_ID =
            new ResourceLocation(AspectAlchemyMod.MOD_ID, "unknown_aspect");

    public static final ResourceLocation CATEGORY_CAULDRON_BREWING =
            new ResourceLocation(AspectAlchemyMod.MOD_ID, "cauldron_brewing");
    public static final ResourceLocation CATEGORY_ASPECTS =
            new ResourceLocation(AspectAlchemyMod.MOD_ID, "aspects");
    public static final ResourceLocation CATEGORY_NEUTRALIZER =
            new ResourceLocation(AspectAlchemyMod.MOD_ID, "neutralizer");
    public static final ResourceLocation CATEGORY_HONEY_BLOCK =
            new ResourceLocation(AspectAlchemyMod.MOD_ID, "honey_block_craft");
    public static final ResourceLocation CATEGORY_WEAPON_OIL =
            new ResourceLocation(AspectAlchemyMod.MOD_ID, "weapon_oil");

    public record AspectDisplay(
            ResourceLocation id,
            @Nullable MobEffect effect,
            int power,
            boolean masked
    ) {
        public static AspectDisplay masked(int power) {
            return new AspectDisplay(UNKNOWN_ASPECT_ID, null, power, true);
        }
    }

    public record ItemAspectDisplay(
            ResourceLocation recipeId,
            ItemStack item,
            List<AspectDisplay> aspects
    ) {}

    public record CauldronBrewDisplay(
            ResourceLocation recipeId,
            MobEffect targetEffect,
            List<ItemStack> inputs,
            boolean soloRare,
            List<ItemStack> outputs,
            boolean clean
    ) {}

    public record NeutralizerDisplay(
            ResourceLocation recipeId,
            ItemStack recipient,
            ItemStack cleanser,
            ItemStack output,
            Component durationLabel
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
        if (!AlchemyConfig.get().hideUndiscoveredInRecipeViewers) {
            return true;
        }
        if (ClientDiscoveryCache.isDiscovered(itemId, effectId)) {
            return true;
        }
        var player = Minecraft.getInstance().player;
        return player != null && ModEffects.hasInsight(player);
    }

    public static List<ItemAspectDisplay> buildItemAspectDisplays() {
        List<ItemAspectDisplay> result = new ArrayList<>();
        List<Item> items = new ArrayList<>(AspectAlchemyData.getAspectMap().keySet());
        items.sort(Comparator.comparing(RecipeViewerDataHelper::itemIdString));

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
                ResourceLocation effId = BuiltInRegistries.MOB_EFFECT.getKey(entry.effect());
                if (effId != null && shouldShowAspect(itemId, effId)) {
                    displays.add(new AspectDisplay(effId, entry.effect(), entry.power(), false));
                } else {
                    displays.add(AspectDisplay.masked(entry.power()));
                }
            }
            ResourceLocation recipeId = new ResourceLocation(
                    AspectAlchemyMod.MOD_ID,
                    "aspect/" + itemId.getNamespace() + "_" + itemId.getPath()
            );
            result.add(new ItemAspectDisplay(recipeId, new ItemStack(item), List.copyOf(displays)));
        }
        return result;
    }

    public static List<MobEffect> buildVisibleEffects() {
        Set<MobEffect> visible = new LinkedHashSet<>();
        for (Map.Entry<Item, List<MobEffect>> mapEntry : AspectAlchemyData.getAspectMap().entrySet()) {
            ResourceLocation itemId = BuiltInRegistries.ITEM.getKey(mapEntry.getKey());
            if (itemId == null) {
                continue;
            }
            for (MobEffect eff : mapEntry.getValue()) {
                ResourceLocation effId = BuiltInRegistries.MOB_EFFECT.getKey(eff);
                if (effId != null && shouldShowAspect(itemId, effId)) {
                    visible.add(eff);
                }
            }
        }
        List<MobEffect> sorted = new ArrayList<>(visible);
        sorted.sort(Comparator.comparing(RecipeViewerDataHelper::effectIdString));
        return sorted;
    }

    public static List<CauldronBrewDisplay> buildCauldronBrewDisplays() {
        Map<Item, List<MobEffect>> aspectMap = AspectAlchemyData.getAspectMap();
        if (aspectMap.isEmpty()) {
            return List.of();
        }

        List<Item> sortedItems = new ArrayList<>(aspectMap.keySet());
        sortedItems.sort(Comparator.comparing(RecipeViewerDataHelper::itemIdString));

        Map<Item, Map<MobEffect, Integer>> itemEffectCounts = new HashMap<>(sortedItems.size());
        Set<MobEffect> targetEffects = new LinkedHashSet<>();
        for (Item item : sortedItems) {
            List<MobEffect> effs = aspectMap.getOrDefault(item, List.of());
            Map<MobEffect, Integer> counts = new HashMap<>();
            for (MobEffect eff : effs) {
                counts.merge(eff, 1, Integer::sum);
                targetEffects.add(eff);
            }
            itemEffectCounts.put(item, counts);
        }

        List<MobEffect> sortedEffects = new ArrayList<>(targetEffects);
        sortedEffects.sort(Comparator.comparing(RecipeViewerDataHelper::effectIdString));

        List<CauldronBrewDisplay> displays = new ArrayList<>(sortedEffects.size());
        for (MobEffect target : sortedEffects) {
            ResourceLocation targetId = BuiltInRegistries.MOB_EFFECT.getKey(target);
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
            ResourceLocation recipeId = new ResourceLocation(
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

    private static List<ItemStack> buildCauldronOutputStacks(MobEffect target, AlchemyEngine.BrewResult brew) {
        List<ItemStack> outputs = new ArrayList<>(5);
        boolean cleanSingleLevel1 = brew.activeEffects().size() == 1
                && brew.activeEffects().get(0).getAmplifier() == 0;
        if (cleanSingleLevel1) {
            findStandardVanillaPotion(target).ifPresent(p -> {
                ItemStack st = new ItemStack(Items.POTION);
                PotionUtils.setPotion(st, p);
                outputs.add(st);
            });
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

    private static Optional<Potion> findStandardVanillaPotion(MobEffect target) {
        Potion best = null;
        int bestScore = Integer.MAX_VALUE;
        String bestId = "";
        for (Potion potion : BuiltInRegistries.POTION) {
            List<MobEffectInstance> effects = potion.getEffects();
            if (effects.size() != 1) {
                continue;
            }
            MobEffectInstance eff = effects.get(0);
            if (eff.getEffect() != target || eff.getAmplifier() != 0) {
                continue;
            }
            ResourceLocation id = BuiltInRegistries.POTION.getKey(potion);
            if (id == null) continue;
            String path = id.getPath();
            int score = (!path.startsWith("long_") && !path.startsWith("strong_"))
                    ? 0
                    : (path.startsWith("long_") ? 1 : 2);
            String idStr = id.toString();
            if (best == null || score < bestScore || (score == bestScore && idStr.compareTo(bestId) < 0)) {
                best = potion;
                bestScore = score;
                bestId = idStr;
            }
        }
        return Optional.ofNullable(best);
    }

    public static List<NeutralizerDisplay> buildNeutralizerDisplays() {
        List<NeutralizerDisplay> displays = new ArrayList<>();
        Set<String> seenKeys = new LinkedHashSet<>();
        Component label = Component.literal("10s");

        addNeutralizerEntry(
                displays, seenKeys, "showcase_strength_poison",
                List.of(effectSpec(new ResourceLocation("minecraft", "strength"), 0),
                        effectSpec(new ResourceLocation("minecraft", "poison"), 0)),
                List.of(effectSpec(new ResourceLocation("minecraft", "regeneration"), 0)),
                label
        );
        addNeutralizerEntry(
                displays, seenKeys, "showcase_blindness_poison",
                List.of(effectSpec(new ResourceLocation("minecraft", "blindness"), 0),
                        effectSpec(new ResourceLocation("minecraft", "poison"), 0)),
                List.of(effectSpec(new ResourceLocation("minecraft", "regeneration"), 0)),
                label
        );
        addNeutralizerEntry(
                displays, seenKeys, "showcase_bad_omen_levitation",
                List.of(effectSpec(new ResourceLocation("minecraft", "bad_omen"), 0),
                        effectSpec(new ResourceLocation("minecraft", "levitation"), 0)),
                List.of(effectSpec(new ResourceLocation("minecraft", "slow_falling"), 0)),
                label
        );
        addNeutralizerEntry(
                displays, seenKeys, "showcase_insight_poison",
                List.of(effectSpec(ModEffects.INSIGHT_ID, 1),
                        effectSpec(new ResourceLocation("minecraft", "poison"), 0)),
                List.of(effectSpec(new ResourceLocation("minecraft", "regeneration"), 0)),
                label
        );

        List<AlchemyEngine.OpposingPair> pairs = AlchemyEngine.getOpposingPairs();
        int idx = 0;
        for (AlchemyEngine.OpposingPair pair : pairs) {
            if (addNeutralizerEntry(
                    displays, seenKeys,
                    idx + "_" + pair.first().getPath() + "_" + pair.second().getPath(),
                    List.of(effectSpec(pair.first(), 0)),
                    List.of(effectSpec(pair.second(), 0)),
                    label
            )) {
                idx++;
            }
        }

        // Per-effect cleansing demo for EVERY active 1.20.1 effect present in AspectAlchemyData (plus Insight)
        Set<ResourceLocation> targetEffectIds = new LinkedHashSet<>();
        for (List<MobEffect> effs : AspectAlchemyData.getAspectMap().values()) {
            for (MobEffect eff : effs) {
                ResourceLocation id = BuiltInRegistries.MOB_EFFECT.getKey(eff);
                if (id != null) {
                    targetEffectIds.add(id);
                }
            }
        }
        targetEffectIds.add(ModEffects.INSIGHT_ID);

        List<AlchemyEngine.OpposingPair> orientedPairs = buildPreferredCleansingPairs(pairs);
        List<ResourceLocation> sortedEffects = new ArrayList<>(targetEffectIds);
        sortedEffects.sort(Comparator.comparing(ResourceLocation::toString));

        for (ResourceLocation targetId : sortedEffects) {
            MobEffect targetEff = BuiltInRegistries.MOB_EFFECT.get(targetId);
            if (targetEff == null) {
                continue;
            }
            for (AlchemyEngine.OpposingPair sc : orientedPairs) {
                ResourceLocation sideId = sc.first();
                ResourceLocation cleanserId = sc.second();
                if (sideId.equals(targetId) || cleanserId.equals(targetId)) {
                    continue;
                }
                MobEffect sideEff = BuiltInRegistries.MOB_EFFECT.get(sideId);
                MobEffect cleanserEff = BuiltInRegistries.MOB_EFFECT.get(cleanserId);
                if (sideEff == null || cleanserEff == null) {
                    continue;
                }
                MobEffectInstance targetInst = new MobEffectInstance(targetEff, targetEff.isInstantenous() ? 1 : 3600, 0);
                MobEffectInstance sideInst = new MobEffectInstance(sideEff, sideEff.isInstantenous() ? 1 : 3600, 0);
                MobEffectInstance cleanserInst = new MobEffectInstance(cleanserEff, cleanserEff.isInstantenous() ? 1 : 3600, 0);
                AlchemyEngine.NeutralizeResult test = AlchemyEngine.neutralizeEffects(
                        List.of(targetInst, sideInst),
                        List.of(cleanserInst)
                );
                if (!test.changed()
                        || test.remainingEffects().size() != 1
                        || test.remainingEffects().get(0).getEffect() != targetEff
                        || test.remainingEffects().get(0).getAmplifier() != 0) {
                    continue;
                }
                addNeutralizerEntry(
                        displays, seenKeys,
                        "cleanse_" + targetId.getNamespace() + "_" + targetId.getPath(),
                        List.of(effectSpec(targetId, 0), effectSpec(sideId, 0)),
                        List.of(effectSpec(cleanserId, 0)),
                        label
                );
                break;
            }
        }
        return displays;
    }

    private static List<AlchemyEngine.OpposingPair> buildPreferredCleansingPairs(List<AlchemyEngine.OpposingPair> pairs) {
        ResourceLocation poison = new ResourceLocation("minecraft", "poison");
        ResourceLocation regen = new ResourceLocation("minecraft", "regeneration");
        ResourceLocation slowness = new ResourceLocation("minecraft", "slowness");
        ResourceLocation speed = new ResourceLocation("minecraft", "speed");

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

    private record EffectSpec(ResourceLocation id, int amplifier) {}

    private static EffectSpec effectSpec(ResourceLocation id, int amplifier) {
        return new EffectSpec(id, amplifier);
    }

    private static boolean addNeutralizerEntry(
            List<NeutralizerDisplay> out,
            Set<String> seenKeys,
            String suffix,
            List<EffectSpec> recipientSpecs,
            List<EffectSpec> cleanserSpecs,
            Component durationLabel
    ) {
        List<MobEffectInstance> recEffs = resolveEffects(recipientSpecs);
        List<MobEffectInstance> cleanEffs = resolveEffects(cleanserSpecs);
        if (recEffs.isEmpty() || cleanEffs.isEmpty()) {
            return false;
        }
        AlchemyEngine.NeutralizeResult res = AlchemyEngine.neutralizeEffects(recEffs, cleanEffs);
        if (!res.changed()) {
            return false;
        }
        String dedup = suffix;
        if (!seenKeys.add(dedup)) {
            return false;
        }
        ItemStack recStack = createPotionStack(ModItems.POTION_MEDIUM.get(), recEffs);
        ItemStack cleanStack = createPotionStack(ModItems.POTION_SMALL.get(), cleanEffs);
        ItemStack outStack = res.remainingEffects().isEmpty()
                ? new ItemStack(ModItems.GLASS_BOTTLE_MEDIUM.get())
                : createPotionStack(ModItems.POTION_MEDIUM.get(), res.remainingEffects());
        out.add(new NeutralizerDisplay(
                new ResourceLocation(AspectAlchemyMod.MOD_ID, "neutralizer/" + suffix),
                recStack,
                cleanStack,
                outStack,
                durationLabel
        ));
        return true;
    }

    private static List<MobEffectInstance> resolveEffects(List<EffectSpec> specs) {
        List<MobEffectInstance> list = new ArrayList<>(specs.size());
        for (EffectSpec spec : specs) {
            MobEffect effect = BuiltInRegistries.MOB_EFFECT.get(spec.id());
            if (effect == null) {
                return List.of();
            }
            int duration = effect.isInstantenous() ? 1 : 3600;
            list.add(new MobEffectInstance(effect, duration, spec.amplifier()));
        }
        return list;
    }

    private static ItemStack createPotionStack(Item item, List<MobEffectInstance> effects) {
        ItemStack stack = new ItemStack(item);
        if (item instanceof MultiUsePotionItem multi) {
            int max = multi.getMaxSips(stack);
            PotionStackAdapter.setSipsLeft(stack, max, max);
        }
        PotionUtils.setCustomEffects(stack, effects);
        CompoundTag tag = stack.getOrCreateTag();
        tag.putInt(PotionStackAdapter.TAG_CUSTOM_POTION_COLOR, PotionUtils.getColor(effects));
        AlchemyEngine.BrewResult brew = AlchemyEngine.buildBrewResult(effects, null);
        if (!brew.isEmpty()) {
            stack.setHoverName(brew.buildBrewName(false));
        }
        return stack;
    }

    public static List<HoneyCraftDisplay> buildHoneyCraftDisplays() {
        List<HoneyCraftDisplay> list = new ArrayList<>();
        ItemStack honeyBlock = new ItemStack(Items.HONEY_BLOCK);

        if (ModItems.HONEY_BOTTLE_LARGE.get() instanceof MultiUseFluidBottleItem large) {
            ItemStack h4 = MultiUseFluidBottleItem.createFilledStack(large, 4);
            list.add(new HoneyCraftDisplay(
                    new ResourceLocation(AspectAlchemyMod.MOD_ID, "honey_craft/large"),
                    List.of(h4),
                    honeyBlock.copy(),
                    List.of(new ItemStack(ModItems.GLASS_BOTTLE_LARGE.get()))
            ));
        }
        if (ModItems.HONEY_BOTTLE_SMALL.get() instanceof MultiUseFluidBottleItem small) {
            ItemStack h2a = MultiUseFluidBottleItem.createFilledStack(small, 2);
            ItemStack h2b = MultiUseFluidBottleItem.createFilledStack(small, 2);
            list.add(new HoneyCraftDisplay(
                    new ResourceLocation(AspectAlchemyMod.MOD_ID, "honey_craft/small_pair"),
                    List.of(h2a, h2b),
                    honeyBlock.copy(),
                    List.of(new ItemStack(ModItems.GLASS_BOTTLE_SMALL.get()), new ItemStack(ModItems.GLASS_BOTTLE_SMALL.get()))
            ));
        }
        if (ModItems.HONEY_BOTTLE_MEDIUM.get() instanceof MultiUseFluidBottleItem med) {
            ItemStack h3 = MultiUseFluidBottleItem.createFilledStack(med, 3);
            ItemStack vanilla = new ItemStack(Items.HONEY_BOTTLE);
            list.add(new HoneyCraftDisplay(
                    new ResourceLocation(AspectAlchemyMod.MOD_ID, "honey_craft/medium_vanilla"),
                    List.of(h3, vanilla),
                    honeyBlock.copy(),
                    List.of(new ItemStack(ModItems.GLASS_BOTTLE_MEDIUM.get()), new ItemStack(Items.GLASS_BOTTLE))
            ));
        }
        return list;
    }

    public static List<WeaponOilDisplay> buildWeaponOilDisplays() {
        List<WeaponOilDisplay> list = new ArrayList<>();

        ItemStack sword = new ItemStack(Items.IRON_SWORD);
        List<MobEffectInstance> poisonEff = List.of(new MobEffectInstance(MobEffects.POISON, 900, 0));
        ItemStack poisonBottle = createPotionStack(Items.POTION, poisonEff);
        ItemStack coatedSword = sword.copy();
        BattleOilHelper.applyOilSip(coatedSword, poisonEff, MobEffects.POISON.getColor() & 0x00FFFFFF, 1.0F);
        list.add(new WeaponOilDisplay(
                new ResourceLocation(AspectAlchemyMod.MOD_ID, "weapon_oil/sword_poison"),
                sword, poisonBottle, coatedSword
        ));

        ItemStack axe = new ItemStack(Items.DIAMOND_AXE);
        List<MobEffectInstance> strEff = List.of(new MobEffectInstance(MobEffects.DAMAGE_BOOST, 3600, 0));
        ItemStack strBottle = createPotionStack(ModItems.POTION_SMALL.get(), strEff);
        ItemStack coatedAxe = axe.copy();
        BattleOilHelper.applyOilSip(coatedAxe, strEff, MobEffects.DAMAGE_BOOST.getColor() & 0x00FFFFFF, 1.0F);
        list.add(new WeaponOilDisplay(
                new ResourceLocation(AspectAlchemyMod.MOD_ID, "weapon_oil/axe_strength"),
                axe, strBottle, coatedAxe
        ));
        return list;
    }

    public static void renderAspectSprite(
            GuiGraphics graphics,
            @Nullable MobEffect effect,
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
            ResourceLocation id = BuiltInRegistries.MOB_EFFECT.getKey(effect);
            if (id != null) {
                ResourceLocation tex = new ResourceLocation(id.getNamespace(), "textures/mob_effect/" + id.getPath() + ".png");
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

    public static List<Component> buildAspectTooltip(@Nullable MobEffect effect, boolean masked, int power) {
        if (masked || effect == null) {
            return List.of(Component.literal("???").withStyle(s -> s.withColor(0x9A8CB8)));
        }
        Component name = effect.getDisplayName();
        return power >= 2 ? List.of(name.copy().append(" (\u00D7" + power + ")")) : List.of(name);
    }

    public static String getPotionSubtypeKey(ItemStack stack) {
        if (stack.isEmpty()) {
            return "";
        }
        List<MobEffectInstance> mobEffects = PotionUtils.getMobEffects(stack);
        if (!mobEffects.isEmpty()) {
            List<String> keys = new ArrayList<>(mobEffects.size());
            for (MobEffectInstance inst : mobEffects) {
                ResourceLocation id = BuiltInRegistries.MOB_EFFECT.getKey(inst.getEffect());
                if (id != null) {
                    keys.add(id + ":" + inst.getAmplifier());
                }
            }
            keys.sort(String::compareTo);
            return String.join(",", keys);
        }
        Potion p = PotionUtils.getPotion(stack);
        ResourceLocation pid = BuiltInRegistries.POTION.getKey(p);
        return pid != null ? pid.toString() : "";
    }

    private static @Nullable Integer findEffectAmplifier(List<MobEffectInstance> effects, MobEffect target) {
        for (MobEffectInstance inst : effects) {
            if (inst.getEffect() == target) {
                return inst.getAmplifier();
            }
        }
        return null;
    }

    private static String itemIdString(Item item) {
        ResourceLocation id = BuiltInRegistries.ITEM.getKey(item);
        return id != null ? id.toString() : "";
    }

    private static String effectIdString(MobEffect effect) {
        ResourceLocation id = BuiltInRegistries.MOB_EFFECT.getKey(effect);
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
}
