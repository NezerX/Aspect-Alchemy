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
        List<EffectSummary> effects
) {
    public record EffectSummary(ResourceLocation effectId, int amplifier) {}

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

        return new CauldronVisualState(
                waterColor,
                hasCustomColor,
                boiling,
                hasBrewedEffects,
                hasLoadedDye,
                ingredientCount,
                List.copyOf(ingredients),
                loadedDyeId,
                List.copyOf(effects)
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
    }

    public static CauldronVisualState from(CauldronState state) {
        boolean hasLoadedDye = state.hasLoadedDye();
        List<MobEffectInstance> activeEffects = state.getActiveEffects();
        boolean hasBrewedEffects = !activeEffects.isEmpty();
        boolean hasCustomColor = hasLoadedDye || hasBrewedEffects;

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
                List.copyOf(effects)
        );
    }
}
