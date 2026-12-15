package nezerx.aspectalchemy.network;

import dev.architectury.networking.NetworkManager;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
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
) {
    public static final ResourceLocation ID =
            new ResourceLocation(AspectAlchemyMod.MOD_ID, "cauldron_sync");

    public void encode(FriendlyByteBuf buf) {
        buf.writeResourceLocation(dimension);
        buf.writeBoolean(fullSync);

        buf.writeVarInt(updates.size());
        for (Map.Entry<BlockPos, CauldronVisualState> entry : updates.entrySet()) {
            buf.writeBlockPos(entry.getKey());
            entry.getValue().encode(buf);
        }

        buf.writeVarInt(removals.size());
        for (BlockPos pos : removals) {
            buf.writeBlockPos(pos);
        }
    }

    public static CauldronSyncPayload decode(FriendlyByteBuf buf) {
        ResourceLocation dimension = buf.readResourceLocation();
        boolean fullSync = buf.readBoolean();

        int updateCount = buf.readVarInt();
        Map<BlockPos, CauldronVisualState> updates = new HashMap<>(updateCount);
        for (int i = 0; i < updateCount; i++) {
            BlockPos pos = buf.readBlockPos();
            CauldronVisualState state = CauldronVisualState.decode(buf);
            updates.put(pos, state);
        }

        int removalCount = buf.readVarInt();
        List<BlockPos> removals = new ArrayList<>(removalCount);
        for (int i = 0; i < removalCount; i++) {
            removals.add(buf.readBlockPos());
        }

        return new CauldronSyncPayload(dimension, fullSync, updates, removals);
    }

    public static void handleClient(FriendlyByteBuf buf, NetworkManager.PacketContext context) {
        CauldronSyncPayload payload = decode(buf);
        context.queue(() -> ClientCauldronCache.applySync(
                payload.dimension(),
                payload.fullSync(),
                payload.updates(),
                payload.removals()
        ));
    }
}
