package nezerx.aspectalchemy.alchemy;

import net.minecraft.ChatFormatting;
import net.minecraft.locale.Language;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.alchemy.PotionUtils;
import nezerx.aspectalchemy.config.AlchemyConfig;
import nezerx.aspectalchemy.data.AspectAlchemyData;
import nezerx.aspectalchemy.util.RomanNumerals;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class AlchemyEngine {
    private AlchemyEngine() {}

    public static BrewResult brew(List<ItemStack> ingredients) {
        AlchemyConfig config = AlchemyConfig.get();
        Map<MobEffect, Integer> powerSums = new LinkedHashMap<>();
        Map<MobEffect, Boolean> hasRareContributor = new HashMap<>();

        for (ItemStack stack : ingredients) {
            if (stack.isEmpty()) continue;
            List<MobEffect> entries = AspectAlchemyData.getEffects(stack.getItem());
            if (entries.isEmpty()) continue;

            Map<MobEffect, Integer> perItemSums = new HashMap<>();
            for (MobEffect effect : entries) {
                powerSums.merge(effect, 1, Integer::sum);
                perItemSums.merge(effect, 1, Integer::sum);
            }
            for (Map.Entry<MobEffect, Integer> itemEntry : perItemSums.entrySet()) {
                if (itemEntry.getValue() >= 2) {
                    hasRareContributor.put(itemEntry.getKey(), true);
                }
            }
        }

        List<MobEffectInstance> active = new ArrayList<>();
        for (Map.Entry<MobEffect, Integer> entry : powerSums.entrySet()) {
            int totalPower = entry.getValue();
            if (totalPower >= AlchemyConstants.MIN_EFFECT_POWER) {
                int rawAmplifier = totalPower - AlchemyConstants.MIN_EFFECT_POWER;
                int maxCap = hasRareContributor.getOrDefault(entry.getKey(), false)
                        ? config.maxRareAmplifier
                        : config.maxRegularAmplifier;
                int amplifier = Math.min(rawAmplifier, maxCap);
                int duration = entry.getKey().isInstantenous() ? 1 : config.baseEffectDuration;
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

    public static BrewResult fromPotionTag(@Nullable CompoundTag tag) {
        if (tag == null) {
            return BrewResult.EMPTY;
        }
        List<MobEffectInstance> active = new ArrayList<>();
        for (MobEffectInstance effect : PotionUtils.getAllEffects(tag)) {
            active.add(new MobEffectInstance(effect));
        }
        if (active.isEmpty()) {
            return BrewResult.EMPTY;
        }
        Integer customColor = tag.contains(PotionUtils.TAG_CUSTOM_POTION_COLOR, Tag.TAG_ANY_NUMERIC)
                ? tag.getInt(PotionUtils.TAG_CUSTOM_POTION_COLOR)
                : null;
        return buildBrewResult(active, customColor);
    }

    private static BrewResult buildBrewResult(List<MobEffectInstance> active, Integer customColor) {
        active.sort(
                Comparator.comparingInt(MobEffectInstance::getAmplifier).reversed()
                        .thenComparingInt(e -> -AspectAlchemyData.getNamingWeight(e.getEffect()))
        );

        int maxAmplifier = active.get(0).getAmplifier();
        List<MobEffectInstance> primary = new ArrayList<>();
        for (MobEffectInstance eff : active) {
            if (eff.getAmplifier() == maxAmplifier) {
                primary.add(eff);
            } else {
                break;
            }
        }

        boolean healingDominant = primary.stream().anyMatch(e ->
                e.getEffect() == MobEffects.HEAL ||
                        e.getEffect() == MobEffects.REGENERATION
        );

        int waterColor = customColor != null ? customColor : blendEffectColors(active);

        return new BrewResult(
                List.copyOf(active),
                List.copyOf(primary),
                waterColor,
                healingDominant
        );
    }

    public static List<MobEffectInstance> computeArmorInfusionEffects(List<MobEffectInstance> activeEffects) {
        List<MobEffectInstance> infused = new ArrayList<>();
        for (MobEffectInstance eff : activeEffects) {
            if (eff.getEffect().isInstantenous()) continue;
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
            int color = instance.getEffect().getColor();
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
                MobEffect type = eff.getEffect();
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
                    .anyMatch(e -> e.getEffect().isBeneficial());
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
                String originalKey = eff.getEffect().getDescriptionId();
                String declinedKey = originalKey.startsWith("effect.minecraft.")
                        ? originalKey.replace("effect.minecraft.", "effect.aspectalchemy.declined.")
                        : "effect.aspectalchemy.declined." + originalKey.substring(originalKey.lastIndexOf('.') + 1);

                Component effectComponent = Language.getInstance().has(declinedKey)
                        ? Component.translatable(declinedKey)
                        : eff.getEffect().getDisplayName();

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
