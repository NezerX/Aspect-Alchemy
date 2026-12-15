package nezerx.aspectalchemy.network;

import dev.architectury.networking.NetworkManager;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import nezerx.aspectalchemy.AspectAlchemyMod;
import nezerx.aspectalchemy.client.ClientDiscoveryCache;
import nezerx.aspectalchemy.data.DiscoverySavedData.DiscoveryKey;

import java.util.ArrayList;
import java.util.List;

public record DiscoverySyncPayload(
        boolean fullSync,
        List<DiscoveryKey> entries
) implements CustomPacketPayload {

    public static final Type<DiscoverySyncPayload> TYPE = new Type<>(
            Identifier.fromNamespaceAndPath(AspectAlchemyMod.MOD_ID, "discovery_sync")
    );

    public static final StreamCodec<RegistryFriendlyByteBuf, DiscoverySyncPayload> STREAM_CODEC =
            new StreamCodec<>() {
                @Override
                public DiscoverySyncPayload decode(RegistryFriendlyByteBuf buf) {
                    boolean fullSync = buf.readBoolean();
                    int size = buf.readVarInt();
                    List<DiscoveryKey> entries = new ArrayList<>(size);
                    for (int i = 0; i < size; i++) {
                        Identifier itemId = buf.readIdentifier();
                        Identifier effectId = buf.readIdentifier();
                        entries.add(new DiscoveryKey(itemId, effectId));
                    }
                    return new DiscoverySyncPayload(fullSync, entries);
                }

                @Override
                public void encode(RegistryFriendlyByteBuf buf, DiscoverySyncPayload payload) {
                    buf.writeBoolean(payload.fullSync());
                    buf.writeVarInt(payload.entries().size());
                    for (DiscoveryKey entry : payload.entries()) {
                        buf.writeIdentifier(entry.itemId());
                        buf.writeIdentifier(entry.effectId());
                    }
                }
            };

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handleClient(DiscoverySyncPayload payload, NetworkManager.PacketContext context) {
        context.queue(() -> {
            if (payload.fullSync()) {
                ClientDiscoveryCache.replaceAll(payload.entries());
            } else {
                ClientDiscoveryCache.addAll(payload.entries());
            }
        });
    }
}
