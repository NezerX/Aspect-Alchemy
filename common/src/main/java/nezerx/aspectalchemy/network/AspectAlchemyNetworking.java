package nezerx.aspectalchemy.network;

import dev.architectury.networking.NetworkManager;
import dev.architectury.utils.Env;
import dev.architectury.utils.EnvExecutor;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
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
import java.util.function.Consumer;

public final class AspectAlchemyNetworking {
    private AspectAlchemyNetworking() {}

    public static void register() {
        EnvExecutor.runInEnv(Env.CLIENT, () -> () -> {
            NetworkManager.registerReceiver(
                    NetworkManager.Side.S2C,
                    AspectSyncPayload.ID,
                    AspectSyncPayload::handleClient
            );
            NetworkManager.registerReceiver(
                    NetworkManager.Side.S2C,
                    DiscoverySyncPayload.ID,
                    DiscoverySyncPayload::handleClient
            );
            NetworkManager.registerReceiver(
                    NetworkManager.Side.S2C,
                    CauldronSyncPayload.ID,
                    CauldronSyncPayload::handleClient
            );
            NetworkManager.registerReceiver(
                    NetworkManager.Side.S2C,
                    EnchantmentPreviewPayload.ID,
                    EnchantmentPreviewPayload::handleClient
            );
            NetworkManager.registerReceiver(
                    NetworkManager.Side.S2C,
                    OpenLecternGuidePayload.ID,
                    OpenLecternGuidePayload::handleClient
            );
        });
        NetworkManager.registerReceiver(
                NetworkManager.Side.C2S,
                DiscoverGuideExamplePayload.ID,
                DiscoverGuideExamplePayload::handleServer
        );
        NetworkManager.registerReceiver(
                NetworkManager.Side.C2S,
                PlaceBottlePayload.ID,
                PlaceBottlePayload::handleServer
        );
        NetworkManager.registerReceiver(
                NetworkManager.Side.C2S,
                UpdateGuideBookmarkPayload.ID,
                UpdateGuideBookmarkPayload::handleServer
        );
    }

    public static void sendToPlayer(ServerPlayer player) {
        AspectSyncPayload payload = createPayload();
        sendToPlayer(player, AspectSyncPayload.ID, payload::encode);
    }

    public static void broadcastToAll(MinecraftServer server) {
        List<ServerPlayer> players = server.getPlayerList().getPlayers();
        if (!players.isEmpty()) {
            AspectSyncPayload payload = createPayload();
            sendToPlayers(players, AspectSyncPayload.ID, payload::encode);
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
        CauldronSyncPayload payload = new CauldronSyncPayload(
                level.dimension().location(), true, snapshot, List.of()
        );
        sendToPlayer(player, CauldronSyncPayload.ID, payload::encode);
    }

    public static void broadcastFullCauldronSync(
            ServerLevel level,
            Map<BlockPos, CauldronVisualState> snapshot
    ) {
        List<ServerPlayer> players = level.players();
        if (players.isEmpty()) return;
        CauldronSyncPayload payload = new CauldronSyncPayload(
                level.dimension().location(), true, snapshot, List.of()
        );
        sendToPlayers(players, CauldronSyncPayload.ID, payload::encode);
    }

    public static void broadcastCauldronUpdate(ServerLevel level, BlockPos pos, CauldronVisualState state) {
        List<ServerPlayer> players = level.players();
        if (players.isEmpty()) return;
        CauldronSyncPayload payload = new CauldronSyncPayload(
                level.dimension().location(), false, Map.of(pos, state), List.of()
        );
        sendToPlayers(players, CauldronSyncPayload.ID, payload::encode);
    }

    public static void broadcastCauldronRemoval(ServerLevel level, BlockPos pos) {
        List<ServerPlayer> players = level.players();
        if (players.isEmpty()) return;
        CauldronSyncPayload payload = new CauldronSyncPayload(
                level.dimension().location(), false, Map.of(), List.of(pos)
        );
        sendToPlayers(players, CauldronSyncPayload.ID, payload::encode);
    }

    public static void broadcastCauldronRemovals(ServerLevel level, List<BlockPos> positions) {
        if (positions.isEmpty()) return;
        List<ServerPlayer> players = level.players();
        if (players.isEmpty()) return;
        CauldronSyncPayload payload = new CauldronSyncPayload(
                level.dimension().location(), false, Map.of(), List.copyOf(positions)
        );
        sendToPlayers(players, CauldronSyncPayload.ID, payload::encode);
    }

    public static void broadcastCauldronDelta(
            ServerLevel level,
            Map<BlockPos, CauldronVisualState> updates,
            List<BlockPos> removals
    ) {
        if (updates.isEmpty() && removals.isEmpty()) return;
        List<ServerPlayer> players = level.players();
        if (players.isEmpty()) return;
        CauldronSyncPayload payload = new CauldronSyncPayload(
                level.dimension().location(), false, Map.copyOf(updates), List.copyOf(removals)
        );
        sendToPlayers(players, CauldronSyncPayload.ID, payload::encode);
    }

    public static void sendFullDiscoverySync(ServerPlayer player) {
        DiscoverySavedData data = DiscoverySavedData.get(player.server);
        List<DiscoverySavedData.DiscoveryKey> entries = new ArrayList<>(data.getDiscoveries(player.getUUID()));
        DiscoverySyncPayload payload = new DiscoverySyncPayload(true, entries);
        sendToPlayer(player, DiscoverySyncPayload.ID, payload::encode);
    }

    public static void sendIncrementalDiscoverySync(ServerPlayer player, List<DiscoverySavedData.DiscoveryKey> newlyUnlocked) {
        if (newlyUnlocked.isEmpty()) return;
        DiscoverySyncPayload payload = new DiscoverySyncPayload(false, List.copyOf(newlyUnlocked));
        sendToPlayer(player, DiscoverySyncPayload.ID, payload::encode);
    }

    public static void sendEnchantmentPreview(ServerPlayer player, EnchantmentPreviewPayload payload) {
        sendToPlayer(player, EnchantmentPreviewPayload.ID, payload::encode);
    }

    public static void sendOpenLecternGuide(ServerPlayer player, OpenLecternGuidePayload payload) {
        sendToPlayer(player, OpenLecternGuidePayload.ID, payload::encode);
    }

    public static void sendPlaceBottle(PlaceBottlePayload payload) {
        FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
        payload.encode(buf);
        NetworkManager.sendToServer(PlaceBottlePayload.ID, buf);
    }

    private static void sendToPlayer(ServerPlayer player, ResourceLocation id, Consumer<FriendlyByteBuf> encoder) {
        FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
        encoder.accept(buf);
        NetworkManager.sendToPlayer(player, id, buf);
    }

    private static void sendToPlayers(Iterable<ServerPlayer> players, ResourceLocation id, Consumer<FriendlyByteBuf> encoder) {
        FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
        encoder.accept(buf);
        NetworkManager.sendToPlayers(players, id, buf);
    }

    private static AspectSyncPayload createPayload() {
        return new AspectSyncPayload(
                AspectAlchemyData.getAspectMap(),
                AspectAlchemyData.getNamingWeights(),
                AlchemyEngine.getOpposingPairs()
        );
    }
}
