package nezerx.aspectalchemy.client;

import io.netty.buffer.Unpooled;
import dev.architectury.networking.NetworkManager;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import nezerx.aspectalchemy.AspectAlchemyMod;
import nezerx.aspectalchemy.alchemy.CauldronVisualState;
import nezerx.aspectalchemy.init.ModItems;
import nezerx.aspectalchemy.item.GuideBookmark;
import nezerx.aspectalchemy.network.UpdateGuideBookmarkPayload;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;

/**
 * Pure-common client state holder for {@code Biblos Alchemeia} (zero Modonomicon imports).
 * Tracks the last opened chapter and drives smooth hand-held book open/flip animations.
 */
public final class ClientGuideState {
    public static final double CAULDRON_LOOK_RANGE = 6.0D;
    /** Purely visual fallback spread (never persisted to items or lecterns) when no bookmark exists yet. */
    public static final GuideBookmark DEFAULT_VISUAL_BOOKMARK = new GuideBookmark(
            new ResourceLocation(AspectAlchemyMod.MOD_ID, "guide/intro"), 0
    );

    public record BakedSpread(ResourceLocation textureId, int width, int height) {}

    public interface SpreadBakeryBridge {
        @Nullable BakedSpread requestOrGet(GuideBookmark bookmark);
        void processPendingBake();
        void clear();
    }

    private static @Nullable SpreadBakeryBridge spreadBakeryBridge = null;

    private static @Nullable ResourceLocation lastEntryId = null;
    private static @Nullable Component lastEntryTitle = null;
    private static ItemStack lastEntryIcon = ItemStack.EMPTY;
    private static int lastPageIndex = 0;

    private static @Nullable BlockPos activeLecternPos = null;
    private static @Nullable InteractionHand activeHand = null;
    private static @Nullable ResourceLocation lastSentEntryId = null;
    private static int lastSentPageIndex = -1;
    private static @Nullable BlockPos lastSentLecternPos = null;

    private static float openProgress = 0.0F;
    private static float prevOpenProgress = 0.0F;
    private static float flipProgress = 0.0F;
    private static float prevFlipProgress = 0.0F;
    private static boolean bakingSpread = false;

    private ClientGuideState() {}

    public static boolean isBakingSpread() {
        return bakingSpread;
    }

    public static void setBakingSpread(boolean baking) {
        bakingSpread = baking;
    }

    public static void registerSpreadBakery(@Nullable SpreadBakeryBridge bridge) {
        spreadBakeryBridge = bridge;
    }

    public static @Nullable BakedSpread requestOrGetBakedSpread(@Nullable GuideBookmark bookmark) {
        if (spreadBakeryBridge == null || bookmark == null || bookmark.entryId() == null) {
            return null;
        }
        return spreadBakeryBridge.requestOrGet(bookmark);
    }

    public static void processPendingSpreadBake() {
        if (spreadBakeryBridge != null) {
            spreadBakeryBridge.processPendingBake();
        }
    }

    public static void clearBakedSpreads() {
        if (spreadBakeryBridge != null) {
            spreadBakeryBridge.clear();
        }
    }

    public static @Nullable GuideBookmark getLastBookmark() {
        return lastEntryId != null ? new GuideBookmark(lastEntryId, Math.max(0, lastPageIndex)) : null;
    }

    public static void setActiveSource(@Nullable BlockPos lecternPos, @Nullable InteractionHand hand) {
        activeLecternPos = lecternPos != null ? lecternPos.immutable() : null;
        activeHand = hand;
        lastSentEntryId = null;
        lastSentPageIndex = -1;
        lastSentLecternPos = null;
    }

    public static @Nullable BlockPos getActiveLecternPos() {
        return activeLecternPos;
    }

    public static void setLastEntry(ResourceLocation entryId, Component title, ItemStack icon, int pageIndex) {
        int clampedPage = Math.max(0, pageIndex);
        boolean changed = lastEntryId == null || !lastEntryId.equals(entryId);
        lastEntryId = entryId;
        lastEntryTitle = title;
        lastEntryIcon = icon == null ? ItemStack.EMPTY : icon.copy();
        lastPageIndex = clampedPage;
        if (changed) {
            flipProgress = 1.0F;
        }
        sendBookmarkUpdateIfChanged(entryId, clampedPage);
    }

    public static void recordPageChanged(ResourceLocation entryId, int pageIndex) {
        int clampedPage = Math.max(0, pageIndex);
        lastEntryId = entryId;
        lastPageIndex = clampedPage;
        flipProgress = 1.0F;
        sendBookmarkUpdateIfChanged(entryId, clampedPage);
    }

    private static void sendBookmarkUpdateIfChanged(ResourceLocation entryId, int pageIndex) {
        if (activeLecternPos == null && activeHand == null) {
            return;
        }
        if (entryId.equals(lastSentEntryId)
                && pageIndex == lastSentPageIndex
                && ((activeLecternPos == null && lastSentLecternPos == null)
                || (activeLecternPos != null && activeLecternPos.equals(lastSentLecternPos)))) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.getConnection() == null) {
            return;
        }
        lastSentEntryId = entryId;
        lastSentPageIndex = pageIndex;
        lastSentLecternPos = activeLecternPos;
        boolean offHand = activeHand == InteractionHand.OFF_HAND;
        UpdateGuideBookmarkPayload payload = new UpdateGuideBookmarkPayload(
                Optional.ofNullable(activeLecternPos),
                offHand,
                new GuideBookmark(entryId, pageIndex)
        );
        FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
        payload.encode(buf);
        NetworkManager.sendToServer(UpdateGuideBookmarkPayload.ID, buf);
    }

    public static @Nullable ResourceLocation getLastEntryId() {
        return lastEntryId;
    }

    public static @Nullable Component getLastEntryTitle() {
        return lastEntryTitle;
    }

    public static ItemStack getLastEntryIcon() {
        return lastEntryIcon;
    }

    public static float getOpenProgress(float partialTick) {
        return Mth.lerp(partialTick, prevOpenProgress, openProgress);
    }

    public static float getFlipProgress(float partialTick) {
        return Mth.lerp(partialTick, prevFlipProgress, flipProgress);
    }

    public static boolean isHoldingGuide(Minecraft mc) {
        if (mc.player == null) {
            return false;
        }
        var guide = ModItems.ALCHEMISTS_GUIDE.get();
        return mc.player.getMainHandItem().is(guide) || mc.player.getOffhandItem().is(guide);
    }

    public static @Nullable BlockPos getLookedAtActiveCauldron(Minecraft mc) {
        if (mc.level == null || mc.player == null) {
            return null;
        }
        if (!(mc.hitResult instanceof BlockHitResult bhr)) {
            return null;
        }
        BlockPos pos = bhr.getBlockPos();
        if (mc.player.getEyePosition().distanceToSqr(
                pos.getX() + 0.5D,
                pos.getY() + 0.5D,
                pos.getZ() + 0.5D
        ) > CAULDRON_LOOK_RANGE * CAULDRON_LOOK_RANGE) {
            return null;
        }
        if (!mc.level.getBlockState(pos).is(Blocks.WATER_CAULDRON)) {
            return null;
        }
        CauldronVisualState visual = ClientCauldronCache.get(mc.level.dimension().location(), pos);
        if (visual == null) {
            return null;
        }
        boolean active = visual.boiling()
                || visual.ingredientCount() > 0
                || visual.hasBrewedEffects()
                || visual.hasLoadedDye();
        return active ? pos : null;
    }

    public static void tick(Minecraft mc) {
        prevOpenProgress = openProgress;
        prevFlipProgress = flipProgress;

        if (!isHoldingGuide(mc)) {
            openProgress = 0.0F;
            prevOpenProgress = 0.0F;
        } else {
            openProgress = Mth.lerp(0.18F, openProgress, 1.0F);
            if (openProgress > 0.995F) {
                openProgress = 1.0F;
            }
        }

        if (flipProgress > 0.0F) {
            flipProgress = Math.max(0.0F, flipProgress - 0.08F);
        }
    }

    public static void clear() {
        lastEntryId = null;
        lastEntryTitle = null;
        lastEntryIcon = ItemStack.EMPTY;
        lastPageIndex = 0;
        activeLecternPos = null;
        activeHand = null;
        lastSentEntryId = null;
        lastSentPageIndex = -1;
        lastSentLecternPos = null;
        openProgress = 0.0F;
        prevOpenProgress = 0.0F;
        flipProgress = 0.0F;
        prevFlipProgress = 0.0F;
        clearBakedSpreads();
    }
}
