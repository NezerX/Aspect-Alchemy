package nezerx.aspectalchemy.network;

import dev.architectury.networking.NetworkManager;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.item.Item;
import nezerx.aspectalchemy.AspectAlchemyMod;
import nezerx.aspectalchemy.alchemy.GuideExampleRecipes;
import nezerx.aspectalchemy.client.ClientDiscoveryCache;
import nezerx.aspectalchemy.data.AspectAlchemyData;
import nezerx.aspectalchemy.data.DiscoverySavedData;

import java.util.ArrayList;
import java.util.List;

/**
 * Empty C2S payload allowing the server to grant discovery of the strictly allowlisted
 * Tier I guidebook starter example items ({@link GuideExampleRecipes#TIER_1_ITEMS}).
 *
 * <p>No item IDs are accepted from the client. Re-sending the payload after those
 * aspects are already known is a silent no-op. Does NOT grant guide unlock advancements.
 */
public record DiscoverGuideExamplePayload() implements CustomPacketPayload {
    public static final DiscoverGuideExamplePayload INSTANCE = new DiscoverGuideExamplePayload();

    public static final Type<DiscoverGuideExamplePayload> TYPE = new Type<>(
            Identifier.fromNamespaceAndPath(AspectAlchemyMod.MOD_ID, "discover_guide_example")
    );

    public static final StreamCodec<RegistryFriendlyByteBuf, DiscoverGuideExamplePayload> STREAM_CODEC =
            StreamCodec.unit(INSTANCE);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handleServer(DiscoverGuideExamplePayload payload, NetworkManager.PacketContext context) {
        context.queue(() -> {
            if (!(context.getPlayer() instanceof ServerPlayer serverPlayer)) {
                return;
            }
            MinecraftServer server = serverPlayer.level().getServer();
            if (server == null) {
                return;
            }
            DiscoverySavedData data = DiscoverySavedData.get(server);
            List<DiscoverySavedData.DiscoveryKey> newlyUnlocked = new ArrayList<>();
            for (Item item : GuideExampleRecipes.TIER_1_ITEMS) {
                List<Holder<MobEffect>> effects = AspectAlchemyData.getEffects(item);
                if (effects.isEmpty()) {
                    continue;
                }
                newlyUnlocked.addAll(data.unlockAndCollect(serverPlayer, item, effects));
            }
            if (!newlyUnlocked.isEmpty()) {
                AspectAlchemyNetworking.sendIncrementalDiscoverySync(serverPlayer, newlyUnlocked);
            }
        });
    }

    /**
     * Client-side helper: checks {@link ClientDiscoveryCache} and sends this C2S payload
     * only if at least one aspect of {@link GuideExampleRecipes#TIER_1_ITEMS} is still
     * undiscovered. Returns {@code true} if a request was sent.
     */
    public static boolean requestUnlockTier1Examples() {
        if (!hasUndiscoveredTier1Aspects()) {
            return false;
        }
        if (!NetworkManager.canServerReceive(TYPE)) {
            return false;
        }
        NetworkManager.sendToServer(INSTANCE);
        return true;
    }

    private static boolean hasUndiscoveredTier1Aspects() {
        for (Item item : GuideExampleRecipes.TIER_1_ITEMS) {
            List<AspectAlchemyData.AspectEntry> aspects = AspectAlchemyData.getGroupedAspects(item);
            if (aspects.isEmpty()) {
                continue;
            }
            Identifier itemId = BuiltInRegistries.ITEM.getKey(item);
            for (AspectAlchemyData.AspectEntry aspect : aspects) {
                Identifier effectId = BuiltInRegistries.MOB_EFFECT.getKey(aspect.effect().value());
                if (effectId != null && !ClientDiscoveryCache.isDiscovered(itemId, effectId)) {
                    return true;
                }
            }
        }
        return false;
    }
}
