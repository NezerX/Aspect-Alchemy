package nezerx.aspectalchemy.alchemy;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

public record CauldronVisualState(
        int waterColor,
        boolean hasCustomColor,
        boolean boiling,
        boolean hasBrewedEffects,
        boolean hasLoadedDye,
        int ingredientCount,
        List<ResourceLocation> ingredients,
        @Nullable ResourceLocation loadedDyeId,
        List<EffectSummary> effects,
        int previousWaterColor,
        int targetWaterColor,
        float brewProgress
) {
    public record EffectSummary(ResourceLocation effectId, int amplifier) {}

    public int getRemainingBoilSeconds() {
        return getRemainingBoilSeconds(1);
    }

    public int getRemainingBoilSeconds(int heatMultiplier) {
        if (hasLoadedDye || hasBrewedEffects || ingredientCount <= 0 || brewProgress >= 1.0f) {
            return 0;
        }
        int speed = Math.max(1, heatMultiplier);
        int boilTicks = Math.max(1, AlchemyConstants.boilTicks());
        int remainingTicks = Math.round(boilTicks * (1.0f - Math.max(0.0f, Math.min(1.0f, brewProgress))));
        return Math.max(1, (int) Math.ceil(remainingTicks / (20.0 * speed)));
    }

    public int resolveWaterColor(int fallbackWaterColor) {
        if (hasLoadedDye || hasBrewedEffects || (previousWaterColor < 0 && targetWaterColor < 0)) {
            return waterColor;
        }
        int start = previousWaterColor >= 0 ? previousWaterColor : fallbackWaterColor;
        int end = targetWaterColor >= 0 ? targetWaterColor : fallbackWaterColor;
        return CauldronState.lerpColor(start, end, brewProgress);
    }

    public static CauldronVisualState decode(FriendlyByteBuf buf) {
        int waterColor = buf.readInt();
        boolean hasCustomColor = buf.readBoolean();
        boolean boiling = buf.readBoolean();
        boolean hasBrewedEffects = buf.readBoolean();
        boolean hasLoadedDye = buf.readBoolean();
        int ingredientCount = buf.readVarInt();

        int ingSize = buf.readVarInt();
        List<ResourceLocation> ingredients = new ArrayList<>(ingSize);
        for (int i = 0; i < ingSize; i++) {
            ingredients.add(buf.readResourceLocation());
        }

        ResourceLocation loadedDyeId = buf.readBoolean() ? buf.readResourceLocation() : null;

        int effSize = buf.readVarInt();
        List<EffectSummary> effects = new ArrayList<>(effSize);
        for (int i = 0; i < effSize; i++) {
            ResourceLocation effectId = buf.readResourceLocation();
            int amplifier = buf.readVarInt();
            effects.add(new EffectSummary(effectId, amplifier));
        }

        int previousWaterColor = buf.readInt();
        int targetWaterColor = buf.readInt();
        float brewProgress = buf.readFloat();

        return new CauldronVisualState(
                waterColor,
                hasCustomColor,
                boiling,
                hasBrewedEffects,
                hasLoadedDye,
                ingredientCount,
                List.copyOf(ingredients),
                loadedDyeId,
                List.copyOf(effects),
                previousWaterColor,
                targetWaterColor,
                brewProgress
        );
    }

    public void encode(FriendlyByteBuf buf) {
        buf.writeInt(waterColor);
        buf.writeBoolean(hasCustomColor);
        buf.writeBoolean(boiling);
        buf.writeBoolean(hasBrewedEffects);
        buf.writeBoolean(hasLoadedDye);
        buf.writeVarInt(ingredientCount);

        buf.writeVarInt(ingredients.size());
        for (ResourceLocation id : ingredients) {
            buf.writeResourceLocation(id);
        }

        buf.writeBoolean(loadedDyeId != null);
        if (loadedDyeId != null) {
            buf.writeResourceLocation(loadedDyeId);
        }

        buf.writeVarInt(effects.size());
        for (EffectSummary eff : effects) {
            buf.writeResourceLocation(eff.effectId());
            buf.writeVarInt(eff.amplifier());
        }

        buf.writeInt(previousWaterColor);
        buf.writeInt(targetWaterColor);
        buf.writeFloat(brewProgress);
    }

    public static CauldronVisualState from(CauldronState state) {
        boolean hasLoadedDye = state.hasLoadedDye();
        List<MobEffectInstance> activeEffects = state.getActiveEffects();
        boolean hasBrewedEffects = !activeEffects.isEmpty();
        boolean hasCustomColor = state.hasCustomWaterColor();
        int previousWaterColor = -1;
        int targetWaterColor = -1;
        float brewProgress = 0.0f;
        if (state.hasTransitionColor()) {
            Integer prev = state.getPreviousWaterColor();
            previousWaterColor = prev != null ? prev : -1;
            targetWaterColor = state.getTargetWaterColor();
            brewProgress = state.getBrewProgress();
        } else if (!hasLoadedDye && !state.hasPumpedPotion() && state.getIngredientCount() > 0 && !state.isBrewCompleted()) {
            brewProgress = state.getBrewProgress();
        }

        List<ResourceLocation> ingredients = new ArrayList<>();
        for (ItemStack stack : state.getInventory()) {
            if (!stack.isEmpty()) {
                ingredients.add(BuiltInRegistries.ITEM.getKey(stack.getItem()));
            }
        }

        ResourceLocation loadedDyeId = null;
        if (hasLoadedDye) {
            ItemStack dye = state.getLoadedDyeStack();
            if (!dye.isEmpty()) {
                loadedDyeId = BuiltInRegistries.ITEM.getKey(dye.getItem());
            }
        }

        List<EffectSummary> effects = new ArrayList<>(activeEffects.size());
        for (MobEffectInstance eff : activeEffects) {
            ResourceLocation effectId = BuiltInRegistries.MOB_EFFECT.getKey(eff.getEffect());
            if (effectId != null) {
                effects.add(new EffectSummary(effectId, eff.getAmplifier()));
            }
        }

        return new CauldronVisualState(
                state.getWaterColor(),
                hasCustomColor,
                state.isBoiling(),
                hasBrewedEffects,
                hasLoadedDye,
                state.getIngredientCount(),
                List.copyOf(ingredients),
                loadedDyeId,
                List.copyOf(effects),
                previousWaterColor,
                targetWaterColor,
                brewProgress
        );
    }
}
