package nezerx.aspectalchemy.alchemy;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

public record CauldronVisualState(
        int waterColor,
        boolean hasCustomColor,
        boolean boiling,
        boolean hasBrewedEffects,
        boolean hasLoadedDye,
        int ingredientCount,
        int previousWaterColor,
        int targetWaterColor,
        float brewProgress,
        List<ResourceLocation> ingredientIds,
        List<EffectEntry> brewedEffects,
        String loadedDyeName
) {
    public record EffectEntry(ResourceLocation id, int amplifier) {}

    public CauldronVisualState {
        ingredientIds = ingredientIds == null ? List.of() : List.copyOf(ingredientIds);
        brewedEffects = brewedEffects == null ? List.of() : List.copyOf(brewedEffects);
        loadedDyeName = loadedDyeName == null ? "" : loadedDyeName;
    }

    public static final StreamCodec<RegistryFriendlyByteBuf, CauldronVisualState> STREAM_CODEC =
            new StreamCodec<>() {
                @Override
                public CauldronVisualState decode(RegistryFriendlyByteBuf buf) {
                    int waterColor = buf.readInt();
                    boolean hasCustomColor = buf.readBoolean();
                    boolean boiling = buf.readBoolean();
                    boolean hasBrewedEffects = buf.readBoolean();
                    boolean hasLoadedDye = buf.readBoolean();
                    int ingredientCount = buf.readVarInt();
                    int previousWaterColor = buf.readInt();
                    int targetWaterColor = buf.readInt();
                    float brewProgress = buf.readFloat();

                    int ingSize = buf.readVarInt();
                    List<ResourceLocation> ingredientIds = new ArrayList<>(ingSize);
                    for (int i = 0; i < ingSize; i++) {
                        ingredientIds.add(buf.readResourceLocation());
                    }

                    int effSize = buf.readVarInt();
                    List<EffectEntry> brewedEffects = new ArrayList<>(effSize);
                    for (int i = 0; i < effSize; i++) {
                        brewedEffects.add(new EffectEntry(buf.readResourceLocation(), buf.readVarInt()));
                    }

                    String loadedDyeName = buf.readUtf();

                    return new CauldronVisualState(
                            waterColor,
                            hasCustomColor,
                            boiling,
                            hasBrewedEffects,
                            hasLoadedDye,
                            ingredientCount,
                            previousWaterColor,
                            targetWaterColor,
                            brewProgress,
                            ingredientIds,
                            brewedEffects,
                            loadedDyeName
                    );
                }

                @Override
                public void encode(RegistryFriendlyByteBuf buf, CauldronVisualState state) {
                    buf.writeInt(state.waterColor());
                    buf.writeBoolean(state.hasCustomColor());
                    buf.writeBoolean(state.boiling());
                    buf.writeBoolean(state.hasBrewedEffects());
                    buf.writeBoolean(state.hasLoadedDye());
                    buf.writeVarInt(state.ingredientCount());
                    buf.writeInt(state.previousWaterColor());
                    buf.writeInt(state.targetWaterColor());
                    buf.writeFloat(state.brewProgress());

                    buf.writeVarInt(state.ingredientIds().size());
                    for (ResourceLocation id : state.ingredientIds()) {
                        buf.writeResourceLocation(id);
                    }

                    buf.writeVarInt(state.brewedEffects().size());
                    for (EffectEntry eff : state.brewedEffects()) {
                        buf.writeResourceLocation(eff.id());
                        buf.writeVarInt(eff.amplifier());
                    }

                    buf.writeUtf(state.loadedDyeName());
                }
            };

    public int getRemainingBoilSeconds() {
        if (hasLoadedDye || hasBrewedEffects || ingredientCount <= 0 || brewProgress >= 1.0f) {
            return 0;
        }
        int boilTicks = Math.max(1, AlchemyConstants.boilTicks());
        int remainingTicks = Math.round(boilTicks * (1.0f - Math.clamp(brewProgress, 0.0f, 1.0f)));
        return Math.max(1, (int) Math.ceil(remainingTicks / 20.0));
    }

    public int resolveWaterColor(int fallbackWaterColor) {
        if (hasLoadedDye || hasBrewedEffects || (previousWaterColor < 0 && targetWaterColor < 0)) {
            return waterColor;
        }
        int start = previousWaterColor >= 0 ? previousWaterColor : fallbackWaterColor;
        int end = targetWaterColor >= 0 ? targetWaterColor : fallbackWaterColor;
        return CauldronState.lerpColor(start, end, brewProgress);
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

        List<ResourceLocation> ingredientIds = new ArrayList<>();
        for (ItemStack stack : state.getInventory()) {
            if (!stack.isEmpty()) {
                ResourceLocation id = BuiltInRegistries.ITEM.getKey(stack.getItem());
                if (id != null) {
                    ingredientIds.add(id);
                }
            }
        }

        List<EffectEntry> effectEntries = new ArrayList<>(activeEffects.size());
        for (MobEffectInstance eff : activeEffects) {
            ResourceLocation id = BuiltInRegistries.MOB_EFFECT.getKey(eff.getEffect().value());
            if (id != null) {
                effectEntries.add(new EffectEntry(id, eff.getAmplifier()));
            }
        }

        DyeColor dyeColor = state.getLoadedDyeColor();
        String dyeName = dyeColor != null ? dyeColor.getName() : "";

        return new CauldronVisualState(
                state.getWaterColor(),
                hasCustomColor,
                state.isBoiling(),
                hasBrewedEffects,
                hasLoadedDye,
                state.getIngredientCount(),
                previousWaterColor,
                targetWaterColor,
                brewProgress,
                ingredientIds,
                effectEntries,
                dyeName
        );
    }
}
