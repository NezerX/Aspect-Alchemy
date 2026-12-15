package nezerx.aspectalchemy.alchemy;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;

public record CauldronVisualState(
        int waterColor,
        boolean hasCustomColor,
        boolean boiling,
        boolean hasBrewedEffects,
        boolean hasLoadedDye,
        int ingredientCount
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
                    return new CauldronVisualState(
                            waterColor, hasCustomColor, boiling, hasBrewedEffects, hasLoadedDye, ingredientCount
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
                }
            };

    public static CauldronVisualState from(CauldronState state) {
        boolean hasLoadedDye = state.hasLoadedDye();
        boolean hasBrewedEffects = !state.getActiveEffects().isEmpty();
        boolean hasCustomColor = hasLoadedDye || hasBrewedEffects;
        return new CauldronVisualState(
                state.getWaterColor(),
                hasCustomColor,
                state.isBoiling(),
                hasBrewedEffects,
                hasLoadedDye,
                state.getIngredientCount()
        );
    }
}
