package nezerx.aspectalchemy.alchemy;

import net.minecraft.core.BlockPos;
import org.jetbrains.annotations.Nullable;

/**
 * Thread-local tracker for creative-mode cauldron breaking so {@code BlockBehaviour#affectNeighborsAfterRemoval}
 * never spawns water/lava source blocks when broken in Creative mode and never leaks across ticks.
 */
public final class CauldronBreakContext {
    private static final ThreadLocal<@Nullable BlockPos> CREATIVE_BREAK_POS = new ThreadLocal<>();

    private CauldronBreakContext() {}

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
