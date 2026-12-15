package nezerx.aspectalchemy.network;

import dev.architectury.networking.NetworkManager;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import nezerx.aspectalchemy.AspectAlchemyMod;
import nezerx.aspectalchemy.client.ClientDiscoveryCache;
import nezerx.aspectalchemy.data.DiscoverySavedData.DiscoveryKey;

import java.util.ArrayList;
import java.util.List;

public record DiscoverySyncPayload(
        boolean fullSync,
        List<DiscoveryKey> entries
) {
    public static final ResourceLocation ID =
            new ResourceLocation(AspectAlchemyMod.MOD_ID, "discovery_sync");

    public void encode(FriendlyByteBuf buf) {
        buf.writeBoolean(fullSync);
        buf.writeVarInt(entries.size());
        for (DiscoveryKey entry : entries) {
            buf.writeResourceLocation(entry.itemId());
            buf.writeResourceLocation(entry.effectId());
        }
    }

    public static DiscoverySyncPayload decode(FriendlyByteBuf buf) {
        boolean fullSync = buf.readBoolean();
        int size = buf.readVarInt();
        List<DiscoveryKey> entries = new ArrayList<>(size);
        for (int i = 0; i < size; i++) {
            ResourceLocation itemId = buf.readResourceLocation();
            ResourceLocation effectId = buf.readResourceLocation();
            entries.add(new DiscoveryKey(itemId, effectId));
        }
        return new DiscoverySyncPayload(fullSync, entries);
    }

    public static void handleClient(FriendlyByteBuf buf, NetworkManager.PacketContext context) {
        DiscoverySyncPayload payload = decode(buf);
        context.queue(() -> {
            if (payload.fullSync()) {
                ClientDiscoveryCache.replaceAll(payload.entries());
            } else {
                ClientDiscoveryCache.addAll(payload.entries());
            }
        });
    }
}
