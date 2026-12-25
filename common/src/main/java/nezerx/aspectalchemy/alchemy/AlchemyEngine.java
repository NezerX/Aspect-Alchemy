package nezerx.aspectalchemy.alchemy;

import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.alchemy.PotionContents;
import nezerx.aspectalchemy.config.AlchemyConfig;
import nezerx.aspectalchemy.data.AspectAlchemyData;
import nezerx.aspectalchemy.util.RomanNumerals;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class AlchemyEngine {
    public record NeutralizeResult(
            List<MobEffectInstance> remainingEffects,
            List<ResourceLocation> removedEffectIds,
            List<ResourceLocation> downgradedEffectIds,
            int instability,
            boolean unstable,
            boolean changed
    ) {}

    public record OpposingPair(ResourceLocation first, ResourceLocation second) {}

    private static final int MAX_INSTABILITY_ROLLS = 3;
    public static final List<OpposingPair> DEFAULT_OPPOSING_PAIRS = List.of(
            new OpposingPair(ResourceLocation.withDefaultNamespace("speed"), ResourceLocation.withDefaultNamespace("slowness")),
            new OpposingPair(ResourceLocation.withDefaultNamespace("strength"), ResourceLocation.withDefaultNamespace("weakness")),
            new OpposingPair(ResourceLocation.withDefaultNamespace("instant_health"), ResourceLocation.withDefaultNamespace("instant_damage")),
            new OpposingPair(ResourceLocation.withDefaultNamespace("night_vision"), ResourceLocation.withDefaultNamespace("blindness")),
            new OpposingPair(ResourceLocation.withDefaultNamespace("haste"), ResourceLocation.withDefaultNamespace("mining_fatigue")),
            new OpposingPair(ResourceLocation.withDefaultNamespace("luck"), ResourceLocation.withDefaultNamespace("unluck")),
            new OpposingPair(ResourceLocation.withDefaultNamespace("levitation"), ResourceLocation.withDefaultNamespace("slow_falling")),
            new OpposingPair(ResourceLocation.withDefaultNamespace("wither"), ResourceLocation.withDefaultNamespace("regeneration")),
            new OpposingPair(ResourceLocation.withDefaultNamespace("poison"), ResourceLocation.withDefaultNamespace("regeneration"))
    );
    private static volatile List<OpposingPair> opposingPairs = DEFAULT_OPPOSING_PAIRS;
    private static volatile Map<ResourceLocation, Set<ResourceLocation>> opposingEffects = buildOpposingEffects(DEFAULT_OPPOSING_PAIRS);

    private AlchemyEngine() {}

    public static List<OpposingPair> getOpposingPairs() {
        return opposingPairs;
    }

    public static synchronized void replaceOpposingPairs(List<OpposingPair> pairs) {
        List<OpposingPair> immutablePairs = pairs == null ? List.of() : List.copyOf(pairs);
        opposingPairs = immutablePairs;
        opposingEffects = buildOpposingEffects(immutablePairs);
    }

    public static void resetOpposingPairsToDefault() {
        replaceOpposingPairs(DEFAULT_OPPOSING_PAIRS);
    }

    private static Map<ResourceLocation, Set<ResourceLocation>> buildOpposingEffects(List<OpposingPair> pairs) {
        Map<ResourceLocation, Set<ResourceLocation>> map = new HashMap<>();
        for (OpposingPair pair : pairs) {
            if (pair == null || pair.first() == null || pair.second() == null) {
                continue;
            }
            map.computeIfAbsent(pair.first(), k -> new HashSet<>()).add(pair.second());
            map.computeIfAbsent(pair.second(), k -> new HashSet<>()).add(pair.first());
        }

        Map<ResourceLocation, Set<ResourceLocation>> immutable = new HashMap<>(map.size());
        for (Map.Entry<ResourceLocation, Set<ResourceLocation>> entry : map.entrySet()) {
            immutable.put(entry.getKey(), Set.copyOf(entry.getValue()));
        }
        return Map.copyOf(immutable);
    }

    public static NeutralizeResult neutralizeEffects(
            List<MobEffectInstance> recipientEffects,
            List<MobEffectInstance> neutralizerEffects
    ) {
        return neutralizeEffects(recipientEffects, neutralizerEffects, null);
    }

    public static NeutralizeResult neutralizeEffects(
            List<MobEffectInstance> recipientEffects,
            List<MobEffectInstance> neutralizerEffects,
            @Nullable RandomSource random
    ) {
        if (recipientEffects.isEmpty() || neutralizerEffects.isEmpty()) {
            return new NeutralizeResult(List.copyOf(recipientEffects), List.of(), List.of(), 0, false, false);
        }

        Set<ResourceLocation> recipientIds = new HashSet<>(recipientEffects.size());
        for (MobEffectInstance recipientEffect : recipientEffects) {
            ResourceLocation id = BuiltInRegistries.MOB_EFFECT.getKey(recipientEffect.getEffect().value());
            if (id != null) {
                recipientIds.add(id);
            }
        }

        Map<ResourceLocation, Integer> neutralizeLevels = new HashMap<>();
        int impurityCount = 0;
        for (MobEffectInstance neutralizerEffect : neutralizerEffects) {
            ResourceLocation neutralizerId = BuiltInRegistries.MOB_EFFECT.getKey(neutralizerEffect.getEffect().value());
            if (neutralizerId == null) continue;
            Set<ResourceLocation> opposing = opposingEffects.get(neutralizerId);
            boolean matchedAny = false;
            if (opposing != null) {
                int level = neutralizerEffect.getAmplifier() + 1;
                for (ResourceLocation targetId : opposing) {
                    if (recipientIds.contains(targetId)) {
                        neutralizeLevels.merge(targetId, level, Integer::sum);
                        matchedAny = true;
                    }
                }
            }
            if (!matchedAny) {
                impurityCount++;
            }
        }

        if (neutralizeLevels.isEmpty()) {
            return new NeutralizeResult(List.copyOf(recipientEffects), List.of(), List.of(), 0, false, false);
        }

        List<MobEffectInstance> remaining = new ArrayList<>(recipientEffects.size());
        List<ResourceLocation> removed = new ArrayList<>();
        List<ResourceLocation> downgraded = new ArrayList<>();
        int excessLevels = 0;

        for (MobEffectInstance recipientEffect : recipientEffects) {
            ResourceLocation recipientId = BuiltInRegistries.MOB_EFFECT.getKey(recipientEffect.getEffect().value());
            Integer subtract = recipientId != null ? neutralizeLevels.get(recipientId) : null;
            if (subtract == null || subtract <= 0) {
                remaining.add(recipientEffect);
                continue;
            }
            int currentLevel = recipientEffect.getAmplifier() + 1;
            int newLevel = currentLevel - subtract;
            if (newLevel > 0) {
                remaining.add(new MobEffectInstance(
                        recipientEffect.getEffect(),
                        recipientEffect.getDuration(),
                        newLevel - 1,
                        recipientEffect.isAmbient(),
                        recipientEffect.isVisible(),
                        recipientEffect.showIcon()
                ));
                downgraded.add(recipientId);
            } else {
                removed.add(recipientId);
                if (subtract > currentLevel) {
                    excessLevels += (subtract - currentLevel);
                }
            }
        }

        boolean changed = !removed.isEmpty() || !downgraded.isEmpty();
        int instability = changed ? (excessLevels + impurityCount) : 0;
        boolean unstable = false;

        if (instability > 0 && random != null && !remaining.isEmpty()) {
            int maxUpgradeLevel = AlchemyConfig.get().maxRareAmplifier + 1;
            int rolls = Math.min(instability, MAX_INSTABILITY_ROLLS);
            for (int i = 0; i < rolls && !remaining.isEmpty(); i++) {
                int idx = random.nextInt(remaining.size());
                MobEffectInstance chosen = remaining.get(idx);
                ResourceLocation chosenId = BuiltInRegistries.MOB_EFFECT.getKey(chosen.getEffect().value());
                int currentLevel = chosen.getAmplifier() + 1;
                int cap = Math.max(currentLevel, maxUpgradeLevel);
                boolean upgrade = random.nextBoolean() && currentLevel < cap;

                if (upgrade) {
                    remaining.set(idx, new MobEffectInstance(
                            chosen.getEffect(),
                            chosen.getDuration(),
                            currentLevel,
                            chosen.isAmbient(),
                            chosen.isVisible(),
                            chosen.showIcon()
                    ));
                } else {
                    int nextLevel = currentLevel - 1;
                    if (nextLevel > 0) {
                        remaining.set(idx, new MobEffectInstance(
                                chosen.getEffect(),
                                chosen.getDuration(),
                                nextLevel - 1,
                                chosen.isAmbient(),
                                chosen.isVisible(),
                                chosen.showIcon()
                        ));
                        if (chosenId != null) {
                            downgraded.add(chosenId);
                        }
                    } else {
                        remaining.remove(idx);
                        if (chosenId != null) {
                            removed.add(chosenId);
                        }
                    }
                }
                unstable = true;
            }
        }

        return new NeutralizeResult(
                List.copyOf(remaining),
                List.copyOf(removed),
                List.copyOf(downgraded),
                instability,
                unstable,
                changed
        );
    }

    public static BrewResult brew(List<ItemStack> ingredients) {
        AlchemyConfig config = AlchemyConfig.get();
        Map<Holder<MobEffect>, Integer> powerSums = new LinkedHashMap<>();
        Map<Holder<MobEffect>, Boolean> hasRareContributor = new HashMap<>();

        for (ItemStack stack : ingredients) {
            if (stack.isEmpty()) continue;
            List<Holder<MobEffect>> entries = AspectAlchemyData.getEffects(stack.getItem());
            if (entries.isEmpty()) continue;

            Map<Holder<MobEffect>, Integer> perItemSums = new HashMap<>();
            for (Holder<MobEffect> effect : entries) {
                powerSums.merge(effect, 1, Integer::sum);
                perItemSums.merge(effect, 1, Integer::sum);
            }
            for (Map.Entry<Holder<MobEffect>, Integer> itemEntry : perItemSums.entrySet()) {
                if (itemEntry.getValue() >= 2) {
                    hasRareContributor.put(itemEntry.getKey(), true);
                }
            }
        }

        List<MobEffectInstance> active = new ArrayList<>();
        for (Map.Entry<Holder<MobEffect>, Integer> entry : powerSums.entrySet()) {
            int totalPower = entry.getValue();
            if (totalPower >= AlchemyConstants.MIN_EFFECT_POWER) {
                int rawAmplifier = totalPower - AlchemyConstants.MIN_EFFECT_POWER;
                int maxCap = hasRareContributor.getOrDefault(entry.getKey(), false)
                        ? config.maxRareAmplifier
                        : config.maxRegularAmplifier;
                int amplifier = Math.min(rawAmplifier, maxCap);
                int duration = entry.getKey().value().isInstantenous() ? 1 : config.baseEffectDuration;
                active.add(new MobEffectInstance(
                        entry.getKey(),
                        duration, amplifier, false, true, true
                ));
            }
        }

        if (active.isEmpty()) {
            return BrewResult.EMPTY;
        }

        return buildBrewResult(active, null);
    }

    public static BrewResult fromPotionContents(PotionContents contents) {
        if (contents == null) {
            return BrewResult.EMPTY;
        }
        List<MobEffectInstance> active = new ArrayList<>();
        for (MobEffectInstance effect : contents.getAllEffects()) {
            active.add(new MobEffectInstance(effect));
        }
        if (active.isEmpty()) {
            return BrewResult.EMPTY;
        }
        Integer customColor = contents.customColor().orElse(null);
        return buildBrewResult(active, customColor);
    }

    public static BrewResult buildBrewResult(List<MobEffectInstance> active, Integer customColor) {
        if (active.isEmpty()) {
            return BrewResult.EMPTY;
        }
        List<MobEffectInstance> sorted = new ArrayList<>(active);
        sorted.sort(
                Comparator.comparingInt(MobEffectInstance::getAmplifier).reversed()
                        .thenComparingInt(e -> -AspectAlchemyData.getNamingWeight(e.getEffect()))
        );

        int maxAmplifier = sorted.get(0).getAmplifier();
        List<MobEffectInstance> primary = new ArrayList<>();
        for (MobEffectInstance eff : sorted) {
            if (eff.getAmplifier() == maxAmplifier) {
                primary.add(eff);
            } else {
                break;
            }
        }

        boolean healingDominant = primary.stream().anyMatch(e ->
                e.getEffect().value() == MobEffects.HEAL ||
                        e.getEffect().value() == MobEffects.REGENERATION
        );

        int waterColor = customColor != null ? customColor : blendEffectColors(sorted);

        return new BrewResult(
                List.copyOf(sorted),
                List.copyOf(primary),
                waterColor,
                healingDominant
        );
    }

    public static List<MobEffectInstance> computeArmorInfusionEffects(List<MobEffectInstance> activeEffects) {
        List<MobEffectInstance> infused = new ArrayList<>();
        for (MobEffectInstance eff : activeEffects) {
            if (eff.getEffect().value().isInstantenous()) continue;
            if (eff.getAmplifier() <= 0) continue;
            infused.add(new MobEffectInstance(
                    eff.getEffect(),
                    100,
                    eff.getAmplifier() - 1,
                    true,
                    false,
                    true
            ));
        }
        return List.copyOf(infused);
    }

    private static int blendEffectColors(List<MobEffectInstance> effects) {
        if (effects.isEmpty()) {
            return AlchemyConstants.DEFAULT_WATER_COLOR;
        }
        long totalR = 0;
        long totalG = 0;
        long totalB = 0;
        int count = effects.size();
        for (MobEffectInstance instance : effects) {
            int color = instance.getEffect().value().getColor();
            totalR += (color >> 16) & 0xFF;
            totalG += (color >> 8) & 0xFF;
            totalB += color & 0xFF;
        }
        return (int) ((totalR / count) << 16 | (totalG / count) << 8 | (totalB / count));
    }

    public static final class BrewResult {
        public static final BrewResult EMPTY = new BrewResult(
                List.of(), List.of(), AlchemyConstants.DEFAULT_WATER_COLOR, false
        );

        private final List<MobEffectInstance> activeEffects;
        private final List<MobEffectInstance> primaryEffects;
        private final int waterColor;
        private final boolean healingDominant;

        private BrewResult(
                List<MobEffectInstance> activeEffects,
                List<MobEffectInstance> primaryEffects,
                int waterColor,
                boolean healingDominant
        ) {
            this.activeEffects = activeEffects;
            this.primaryEffects = primaryEffects;
            this.waterColor = waterColor;
            this.healingDominant = healingDominant;
        }

        public List<MobEffectInstance> activeEffects() {
            return activeEffects;
        }

        public int waterColor() {
            return waterColor;
        }

        public boolean healingDominant() {
            return healingDominant;
        }

        public boolean isEmpty() {
            return activeEffects.isEmpty();
        }

        public List<MobEffectInstance> getBottleEffects() {
            if (!healingDominant) {
                return List.copyOf(activeEffects);
            }
            int sideDuration = AlchemyConfig.get().shortenedSideEffectDuration;
            List<MobEffectInstance> adjusted = new ArrayList<>(activeEffects.size());
            for (MobEffectInstance eff : activeEffects) {
                MobEffect type = eff.getEffect().value();
                boolean isSideEffect = type == MobEffects.MOVEMENT_SLOWDOWN || type == MobEffects.WEAKNESS;
                if (isSideEffect) {
                    adjusted.add(new MobEffectInstance(
                            eff.getEffect(),
                            sideDuration,
                            eff.getAmplifier(),
                            false, false, true
                    ));
                } else {
                    adjusted.add(eff);
                }
            }
            return List.copyOf(adjusted);
        }

        public Component buildBrewName(boolean isArrow) {
            if (primaryEffects.isEmpty()) {
                return Component.empty();
            }
            boolean hasBeneficial = primaryEffects.stream()
                    .anyMatch(e -> e.getEffect().value().isBeneficial());
            String prefixKey;
            if (isArrow) {
                prefixKey = hasBeneficial
                        ? "item.aspectalchemy.arrow.prefix.beneficial"
                        : "item.aspectalchemy.arrow.prefix.harmful";
            } else {
                prefixKey = hasBeneficial
                        ? "item.aspectalchemy.potion.prefix.beneficial"
                        : "item.aspectalchemy.potion.prefix.harmful";
            }
            ChatFormatting color = isArrow ? ChatFormatting.RED : ChatFormatting.BLUE;

            MutableComponent name = Component.translatable(prefixKey)
                    .append(Component.literal(" "))
                    .withStyle(color);

            for (int i = 0; i < primaryEffects.size(); i++) {
                MobEffectInstance eff = primaryEffects.get(i);
                String originalKey = eff.getEffect().value().getDescriptionId();
                String declinedKey = originalKey.startsWith("effect.minecraft.")
                        ? originalKey.replace("effect.minecraft.", "effect.aspectalchemy.declined.")
                        : "effect.aspectalchemy.declined." + originalKey.substring(originalKey.lastIndexOf('.') + 1);

                Component effectComponent = Language.getInstance().has(declinedKey)
                        ? Component.translatable(declinedKey)
                        : eff.getEffect().value().getDisplayName();

                name.append(effectComponent);
                if (eff.getAmplifier() > 0) {
                    name.append(Component.literal(" " + RomanNumerals.format(eff.getAmplifier() + 1)));
                }
                if (i < primaryEffects.size() - 1) {
                    name.append(Component.literal(" "))
                            .append(Component.translatable("item.aspectalchemy.potion.conjunction"))
                            .append(Component.literal(" "));
                }
            }
            return name.withStyle(style -> style.withItalic(false).withColor(color));
        }
    }
}
