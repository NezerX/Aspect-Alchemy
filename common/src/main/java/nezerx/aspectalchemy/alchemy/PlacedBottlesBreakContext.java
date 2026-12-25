package nezerx.aspectalchemy.alchemy;

import net.minecraft.core.BlockPos;
import org.jetbrains.annotations.Nullable;

/**
 * Thread-local tracker for creative-mode placed-bottles breaking so {@code PlacedBottlesBlock#affectNeighborsAfterRemoval}
 * suppresses item drops only for the active break and never stays stuck if another mod cancels the break.
 */
public final class PlacedBottlesBreakContext {
    private static final ThreadLocal<@Nullable BlockPos> CREATIVE_BREAK_POS = new ThreadLocal<>();

    private PlacedBottlesBreakContext() {}

    public static void markCreativeBreak(BlockPos pos) {
        CREATIVE_BREAK_POS.set(pos.immutable());
    }

    public static boolean consumeCreativeBreak(BlockPos pos) {
        BlockPos marked = CREATIVE_BREAK_POS.get();
        if (marked != null && marked.equals(pos)) {
            CREATIVE_BREAK_POS.remove();
            return true;
        }
        return false;
    }

    public static void clear() {
        CREATIVE_BREAK_POS.remove();
    }
}
