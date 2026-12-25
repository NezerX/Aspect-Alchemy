package nezerx.aspectalchemy.network;

import dev.architectury.networking.NetworkManager;
import dev.architectury.platform.Platform;
import dev.architectury.utils.Env;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import nezerx.aspectalchemy.alchemy.AlchemyEngine;
import nezerx.aspectalchemy.alchemy.CauldronVisualState;
import nezerx.aspectalchemy.data.AspectAlchemyData;
import nezerx.aspectalchemy.data.CauldronWorldSavedData;
import nezerx.aspectalchemy.data.DiscoverySavedData;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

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
            NetworkManager.registerReceiver(
                    NetworkManager.Side.S2C,
                    OpenLecternGuidePayload.TYPE,
                    OpenLecternGuidePayload.STREAM_CODEC,
                    OpenLecternGuidePayload::handleClient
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
            NetworkManager.registerS2CPayloadType(
                    OpenLecternGuidePayload.TYPE,
                    OpenLecternGuidePayload.STREAM_CODEC
            );
        }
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
        NetworkManager.registerReceiver(
                NetworkManager.Side.C2S,
                UpdateGuideBookmarkPayload.TYPE,
                UpdateGuideBookmarkPayload.STREAM_CODEC,
                UpdateGuideBookmarkPayload::handleServer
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
                new CauldronSyncPayload(level.dimension().identifier(), true, snapshot, List.of())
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
                new CauldronSyncPayload(level.dimension().identifier(), true, snapshot, List.of())
        );
    }

    public static void broadcastCauldronUpdate(ServerLevel level, BlockPos pos, CauldronVisualState state) {
        List<ServerPlayer> players = getTrackingPlayers(level, pos);
        if (players.isEmpty()) return;
        NetworkManager.sendToPlayers(
                players,
                new CauldronSyncPayload(level.dimension().identifier(), false, Map.of(pos, state), List.of())
        );
    }

    public static void broadcastCauldronRemoval(ServerLevel level, BlockPos pos) {
        List<ServerPlayer> players = getTrackingPlayers(level, pos);
        if (players.isEmpty()) return;
        NetworkManager.sendToPlayers(
                players,
                new CauldronSyncPayload(level.dimension().identifier(), false, Map.of(), List.of(pos))
        );
    }

    public static void broadcastCauldronRemovals(ServerLevel level, List<BlockPos> positions) {
        if (positions.isEmpty()) return;
        Set<ChunkPos> seenChunks = new HashSet<>();
        Set<ServerPlayer> players = new HashSet<>();
        for (BlockPos pos : positions) {
            ChunkPos chunkPos = ChunkPos.containing(pos);
            if (seenChunks.add(chunkPos)) {
                players.addAll(level.getChunkSource().chunkMap.getPlayers(chunkPos, false));
            }
        }
        if (players.isEmpty()) return;
        NetworkManager.sendToPlayers(
                players,
                new CauldronSyncPayload(level.dimension().identifier(), false, Map.of(), List.copyOf(positions))
        );
    }

    public static void broadcastCauldronDelta(
            ServerLevel level,
            Map<BlockPos, CauldronVisualState> updates,
            List<BlockPos> removals
    ) {
        if (updates.isEmpty() && removals.isEmpty()) return;
        Set<ChunkPos> seenChunks = new HashSet<>();
        Set<ServerPlayer> players = new HashSet<>();
        for (BlockPos pos : updates.keySet()) {
            ChunkPos chunkPos = ChunkPos.containing(pos);
            if (seenChunks.add(chunkPos)) {
                players.addAll(level.getChunkSource().chunkMap.getPlayers(chunkPos, false));
            }
        }
        for (BlockPos pos : removals) {
            ChunkPos chunkPos = ChunkPos.containing(pos);
            if (seenChunks.add(chunkPos)) {
                players.addAll(level.getChunkSource().chunkMap.getPlayers(chunkPos, false));
            }
        }
        if (players.isEmpty()) return;
        NetworkManager.sendToPlayers(
                players,
                new CauldronSyncPayload(level.dimension().identifier(), false, Map.copyOf(updates), List.copyOf(removals))
        );
    }

    private static List<ServerPlayer> getTrackingPlayers(ServerLevel level, BlockPos pos) {
        return level.getChunkSource().chunkMap.getPlayers(ChunkPos.containing(pos), false);
    }

    public static void sendFullDiscoverySync(ServerPlayer player) {
        DiscoverySavedData data = DiscoverySavedData.get(player.level().getServer());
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

    public static void sendOpenLecternGuide(ServerPlayer player, OpenLecternGuidePayload payload) {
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
