package nezerx.aspectalchemy.alchemy;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;

import java.util.Map;

/**
 * Snapshot record for piston-moved cauldrons (lives outside {@code nezerx.aspectalchemy.mixin}
 * to satisfy SpongePowered Mixin classloading rules).
 */
public record PendingPistonMove(
        ServerLevel level,
        BlockPos pistonPos,
        Direction moveDir,
        Map<BlockPos, CauldronState> snapshots
) {}
