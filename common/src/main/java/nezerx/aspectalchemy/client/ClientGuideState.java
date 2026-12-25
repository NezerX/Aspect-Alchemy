package nezerx.aspectalchemy.client;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import nezerx.aspectalchemy.alchemy.CauldronVisualState;
import nezerx.aspectalchemy.init.ModItems;
import org.jetbrains.annotations.Nullable;

/**
 * Pure-common client state holder for {@code Biblos Alchemeia} (zero Modonomicon imports).
 * Tracks the last opened chapter and drives smooth hand-held book open/flip animations.
 */
public final class ClientGuideState {
    public static final double CAULDRON_LOOK_RANGE = 6.0D;
    private static final int RECENTLY_ACTIVE_TICKS = 40; // ~2 seconds

    private static @Nullable ResourceLocation lastEntryId = null;
    private static @Nullable Component lastEntryTitle = null;
    private static ItemStack lastEntryIcon = ItemStack.EMPTY;

    private static float openProgress = 0.0F;
    private static float prevOpenProgress = 0.0F;
    private static float flipProgress = 0.0F;
    private static float prevFlipProgress = 0.0F;
    private static int recentlyActiveTicks = 0;

    private ClientGuideState() {}

    public static void setLastEntry(ResourceLocation entryId, Component title, ItemStack icon) {
        boolean changed = lastEntryId == null || !lastEntryId.equals(entryId);
        lastEntryId = entryId;
        lastEntryTitle = title;
        lastEntryIcon = icon == null ? ItemStack.EMPTY : icon.copy();
        if (changed) {
            flipProgress = 1.0F;
        }
        recentlyActiveTicks = RECENTLY_ACTIVE_TICKS;
    }

    public static void markGuideActive() {
        recentlyActiveTicks = RECENTLY_ACTIVE_TICKS;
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

        if (recentlyActiveTicks > 0) {
            recentlyActiveTicks--;
        }

        boolean shouldOpen = isHoldingGuide(mc)
                && (recentlyActiveTicks > 0 || getLookedAtActiveCauldron(mc) != null);
        float target = shouldOpen ? 1.0F : 0.0F;
        float speed = shouldOpen ? 0.18F : 0.12F;
        openProgress = Mth.lerp(speed, openProgress, target);
        if (Math.abs(openProgress - target) < 0.005F) {
            openProgress = target;
        }

        if (flipProgress > 0.0F) {
            flipProgress = Math.max(0.0F, flipProgress - 0.08F);
        }
    }

    public static void clear() {
        lastEntryId = null;
        lastEntryTitle = null;
        lastEntryIcon = ItemStack.EMPTY;
        openProgress = 0.0F;
        prevOpenProgress = 0.0F;
        flipProgress = 0.0F;
        prevFlipProgress = 0.0F;
        recentlyActiveTicks = 0;
    }
}
