package nezerx.aspectalchemy.network;

import dev.architectury.networking.NetworkManager;
import io.netty.buffer.Unpooled;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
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
 * Empty C2S packet allowing the server to unlock the strictly allowlisted Tier I
 * guidebook starter example items ({@link GuideExampleRecipes#TIER_1_ITEMS}).
 *
 * <p>No item IDs are accepted from the client. Re-sending once already known is a
 * silent no-op. Does NOT grant guide unlock advancements.
 */
public final class DiscoverGuideExamplePayload {
    public static final ResourceLocation ID =
            new ResourceLocation(AspectAlchemyMod.MOD_ID, "discover_guide_example");

    private DiscoverGuideExamplePayload() {}

    public static void handleServer(FriendlyByteBuf buf, NetworkManager.PacketContext context) {
        context.queue(() -> {
            if (!(context.getPlayer() instanceof ServerPlayer serverPlayer) || serverPlayer.server == null) {
                return;
            }
            DiscoverySavedData data = DiscoverySavedData.get(serverPlayer.server);
            List<DiscoverySavedData.DiscoveryKey> newlyUnlocked = new ArrayList<>();
            for (Item item : GuideExampleRecipes.TIER_1_ITEMS) {
                List<MobEffect> effects = AspectAlchemyData.getEffects(item);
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
     * Client-side helper: sends this empty C2S packet only if at least one Tier I
     * example aspect is still undiscovered.
     */
    public static boolean requestUnlockTier1Examples() {
        if (!hasUndiscoveredTier1Aspects()) {
            return false;
        }
        if (!NetworkManager.canServerReceive(ID)) {
            return false;
        }
        NetworkManager.sendToServer(ID, new FriendlyByteBuf(Unpooled.buffer()));
        return true;
    }

    private static boolean hasUndiscoveredTier1Aspects() {
        for (Item item : GuideExampleRecipes.TIER_1_ITEMS) {
            List<AspectAlchemyData.AspectEntry> aspects = AspectAlchemyData.getGroupedAspects(item);
            if (aspects.isEmpty()) {
                continue;
            }
            ResourceLocation itemId = BuiltInRegistries.ITEM.getKey(item);
            for (AspectAlchemyData.AspectEntry aspect : aspects) {
                ResourceLocation effectId = BuiltInRegistries.MOB_EFFECT.getKey(aspect.effect());
                if (effectId != null && !ClientDiscoveryCache.isDiscovered(itemId, effectId)) {
                    return true;
                }
            }
        }
        return false;
    }
}
