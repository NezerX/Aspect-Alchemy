package nezerx.aspectalchemy.network;

import dev.architectury.networking.NetworkManager;
import dev.architectury.platform.Platform;
import dev.architectury.utils.Env;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import nezerx.aspectalchemy.data.AspectAlchemyData;
import nezerx.aspectalchemy.data.DiscoverySavedData;

import java.util.ArrayList;
import java.util.List;

public final class AspectAlchemyNetworking {
    private AspectAlchemyNetworking() {}

    public static void register() {
        if (Platform.getEnvironment() == Env.CLIENT) {
            NetworkManager.registerReceiver(
                    NetworkManager.Side.S2C,
                    AspectSyncPayload.TYPE,
                    AspectSyncPayload.STREAM_CODEC,
                    AspectSyncPayload::handleClient
            );
            NetworkManager.registerReceiver(
                    NetworkManager.Side.S2C,
                    DiscoverySyncPayload.TYPE,
                    DiscoverySyncPayload.STREAM_CODEC,
                    DiscoverySyncPayload::handleClient
            );
        } else {
            NetworkManager.registerS2CPayloadType(
                    AspectSyncPayload.TYPE,
                    AspectSyncPayload.STREAM_CODEC
            );
            NetworkManager.registerS2CPayloadType(
                    DiscoverySyncPayload.TYPE,
                    DiscoverySyncPayload.STREAM_CODEC
            );
        }
    }

    public static void sendToPlayer(ServerPlayer player) {
        AspectSyncPayload payload = createPayload();
        NetworkManager.sendToPlayer(player, payload);
    }

    public static void broadcastToAll(MinecraftServer server) {
        List<ServerPlayer> players = server.getPlayerList().getPlayers();
        if (players.isEmpty()) return;
        NetworkManager.sendToPlayers(players, createPayload());
    }

    public static void sendFullDiscoverySync(ServerPlayer player) {
        DiscoverySavedData data = DiscoverySavedData.get(player.server);
        List<DiscoverySavedData.DiscoveryKey> entries = new ArrayList<>(data.getDiscoveries(player.getUUID()));
        NetworkManager.sendToPlayer(player, new DiscoverySyncPayload(true, entries));
    }

    public static void sendIncrementalDiscoverySync(ServerPlayer player, List<DiscoverySavedData.DiscoveryKey> newlyUnlocked) {
        if (newlyUnlocked.isEmpty()) return;
        NetworkManager.sendToPlayer(player, new DiscoverySyncPayload(false, List.copyOf(newlyUnlocked)));
    }

    private static AspectSyncPayload createPayload() {
        return new AspectSyncPayload(
                AspectAlchemyData.getAspectMap(),
                AspectAlchemyData.getNamingWeights()
        );
    }
}
