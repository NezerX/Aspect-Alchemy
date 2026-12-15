package nezerx.aspectalchemy.network;

import dev.architectury.networking.NetworkManager;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import nezerx.aspectalchemy.AspectAlchemyMod;
import nezerx.aspectalchemy.alchemy.CauldronVisualState;
import nezerx.aspectalchemy.client.ClientCauldronCache;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public record CauldronSyncPayload(
        ResourceLocation dimension,
        boolean fullSync,
        Map<BlockPos, CauldronVisualState> updates,
        List<BlockPos> removals
) implements CustomPacketPayload {

    public static final Type<CauldronSyncPayload> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(AspectAlchemyMod.MOD_ID, "cauldron_sync")
    );

    public static final StreamCodec<RegistryFriendlyByteBuf, CauldronSyncPayload> STREAM_CODEC =
            new StreamCodec<>() {
                @Override
                public CauldronSyncPayload decode(RegistryFriendlyByteBuf buf) {
                    ResourceLocation dimension = buf.readResourceLocation();
                    boolean fullSync = buf.readBoolean();

                    int updateCount = buf.readVarInt();
                    Map<BlockPos, CauldronVisualState> updates = new HashMap<>(updateCount);
                    for (int i = 0; i < updateCount; i++) {
                        BlockPos pos = buf.readBlockPos();
                        CauldronVisualState state = CauldronVisualState.STREAM_CODEC.decode(buf);
                        updates.put(pos, state);
                    }

                    int removalCount = buf.readVarInt();
                    List<BlockPos> removals = new ArrayList<>(removalCount);
                    for (int i = 0; i < removalCount; i++) {
                        removals.add(buf.readBlockPos());
                    }

                    return new CauldronSyncPayload(dimension, fullSync, updates, removals);
                }

                @Override
                public void encode(RegistryFriendlyByteBuf buf, CauldronSyncPayload payload) {
                    buf.writeResourceLocation(payload.dimension());
                    buf.writeBoolean(payload.fullSync());

                    buf.writeVarInt(payload.updates().size());
                    for (Map.Entry<BlockPos, CauldronVisualState> entry : payload.updates().entrySet()) {
                        buf.writeBlockPos(entry.getKey());
                        CauldronVisualState.STREAM_CODEC.encode(buf, entry.getValue());
                    }

                    buf.writeVarInt(payload.removals().size());
                    for (BlockPos pos : payload.removals()) {
                        buf.writeBlockPos(pos);
                    }
                }
            };

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handleClient(CauldronSyncPayload payload, NetworkManager.PacketContext context) {
        context.queue(() -> ClientCauldronCache.applySync(
                payload.dimension(),
                payload.fullSync(),
                payload.updates(),
                payload.removals()
        ));
    }
}
