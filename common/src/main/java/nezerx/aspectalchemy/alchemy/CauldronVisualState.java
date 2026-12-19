package nezerx.aspectalchemy.alchemy;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;

public record CauldronVisualState(
        int waterColor,
        boolean hasCustomColor,
        boolean boiling,
        boolean hasBrewedEffects,
        boolean hasLoadedDye,
        int ingredientCount,
        int previousWaterColor,
        int targetWaterColor,
        float brewProgress
) {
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
                    return new CauldronVisualState(
                            waterColor,
                            hasCustomColor,
                            boiling,
                            hasBrewedEffects,
                            hasLoadedDye,
                            ingredientCount,
                            previousWaterColor,
                            targetWaterColor,
                            brewProgress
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
                }
            };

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
        boolean hasBrewedEffects = !state.getActiveEffects().isEmpty();
        boolean hasCustomColor = state.hasCustomWaterColor();
        int previousWaterColor = -1;
        int targetWaterColor = -1;
        float brewProgress = 0.0f;
        if (state.hasTransitionColor()) {
            Integer prev = state.getPreviousWaterColor();
            previousWaterColor = prev != null ? prev : -1;
            targetWaterColor = state.getTargetWaterColor();
            brewProgress = state.getBrewProgress();
        }
        return new CauldronVisualState(
                state.getWaterColor(),
                hasCustomColor,
                state.isBoiling(),
                hasBrewedEffects,
                hasLoadedDye,
                state.getIngredientCount(),
                previousWaterColor,
                targetWaterColor,
                brewProgress
        );
    }
}
