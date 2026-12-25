package nezerx.aspectalchemy.network;

import dev.architectury.networking.NetworkManager;
import dev.architectury.platform.Platform;
import dev.architectury.utils.Env;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import nezerx.aspectalchemy.alchemy.AlchemyEngine;
import nezerx.aspectalchemy.alchemy.CauldronVisualState;
import nezerx.aspectalchemy.data.AspectAlchemyData;
import nezerx.aspectalchemy.data.CauldronWorldSavedData;
import nezerx.aspectalchemy.data.DiscoverySavedData;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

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
            NetworkManager.registerReceiver(
                    NetworkManager.Side.S2C,
                    CauldronSyncPayload.TYPE,
                    CauldronSyncPayload.STREAM_CODEC,
                    CauldronSyncPayload::handleClient
            );
            NetworkManager.registerReceiver(
                    NetworkManager.Side.S2C,
                    EnchantmentPreviewPayload.TYPE,
                    EnchantmentPreviewPayload.STREAM_CODEC,
                    EnchantmentPreviewPayload::handleClient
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
            NetworkManager.registerS2CPayloadType(
                    CauldronSyncPayload.TYPE,
                    CauldronSyncPayload.STREAM_CODEC
            );
            NetworkManager.registerS2CPayloadType(
                    EnchantmentPreviewPayload.TYPE,
                    EnchantmentPreviewPayload.STREAM_CODEC
            );
        }

        // Register C2S receivers on both integrated (client) and dedicated servers
        NetworkManager.registerReceiver(
                NetworkManager.Side.C2S,
                DiscoverGuideExamplePayload.TYPE,
                DiscoverGuideExamplePayload.STREAM_CODEC,
                DiscoverGuideExamplePayload::handleServer
        );
        NetworkManager.registerReceiver(
                NetworkManager.Side.C2S,
                PlaceBottlePayload.TYPE,
                PlaceBottlePayload.STREAM_CODEC,
                PlaceBottlePayload::handleServer
        );
    }

    public static void sendToPlayer(ServerPlayer player) {
        AspectSyncPayload payload = createPayload();
        NetworkManager.sendToPlayer(player, payload);
    }

    public static void broadcastToAll(MinecraftServer server) {
        List<ServerPlayer> players = server.getPlayerList().getPlayers();
        if (!players.isEmpty()) {
            NetworkManager.sendToPlayers(players, createPayload());
        }
        for (ServerLevel level : server.getAllLevels()) {
            CauldronWorldSavedData.get(level).broadcastAll(level);
        }
    }

    public static void sendFullCauldronSync(
            ServerPlayer player,
            ServerLevel level,
            Map<BlockPos, CauldronVisualState> snapshot
    ) {
        NetworkManager.sendToPlayer(
                player,
                new CauldronSyncPayload(level.dimension().location(), true, snapshot, List.of())
        );
    }

    public static void broadcastFullCauldronSync(
            ServerLevel level,
            Map<BlockPos, CauldronVisualState> snapshot
    ) {
        List<ServerPlayer> players = level.players();
        if (players.isEmpty()) return;
        NetworkManager.sendToPlayers(
                players,
                new CauldronSyncPayload(level.dimension().location(), true, snapshot, List.of())
        );
    }

    public static void broadcastCauldronUpdate(ServerLevel level, BlockPos pos, CauldronVisualState state) {
        List<ServerPlayer> players = level.players();
        if (players.isEmpty()) return;
        NetworkManager.sendToPlayers(
                players,
                new CauldronSyncPayload(level.dimension().location(), false, Map.of(pos, state), List.of())
        );
    }

    public static void broadcastCauldronRemoval(ServerLevel level, BlockPos pos) {
        List<ServerPlayer> players = level.players();
        if (players.isEmpty()) return;
        NetworkManager.sendToPlayers(
                players,
                new CauldronSyncPayload(level.dimension().location(), false, Map.of(), List.of(pos))
        );
    }

    public static void broadcastCauldronRemovals(ServerLevel level, List<BlockPos> positions) {
        if (positions.isEmpty()) return;
        List<ServerPlayer> players = level.players();
        if (players.isEmpty()) return;
        NetworkManager.sendToPlayers(
                players,
                new CauldronSyncPayload(level.dimension().location(), false, Map.of(), List.copyOf(positions))
        );
    }

    public static void broadcastCauldronDelta(
            ServerLevel level,
            Map<BlockPos, CauldronVisualState> updates,
            List<BlockPos> removals
    ) {
        if (updates.isEmpty() && removals.isEmpty()) return;
        List<ServerPlayer> players = level.players();
        if (players.isEmpty()) return;
        NetworkManager.sendToPlayers(
                players,
                new CauldronSyncPayload(level.dimension().location(), false, Map.copyOf(updates), List.copyOf(removals))
        );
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

    public static void sendEnchantmentPreview(ServerPlayer player, EnchantmentPreviewPayload payload) {
        NetworkManager.sendToPlayer(player, payload);
    }

    private static AspectSyncPayload createPayload() {
        return new AspectSyncPayload(
                AspectAlchemyData.getAspectMap(),
                AspectAlchemyData.getNamingWeights(),
                AlchemyEngine.getOpposingPairs()
        );
    }
}
