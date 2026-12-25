package nezerx.aspectalchemy.alchemy;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;

import java.util.Map;

/**
 * Snapshot record for piston-moved cauldrons, extracted outside the mixin package
 * to keep SpongePowered Mixin classloading clean.
 */
public record PendingPistonMove(
        ServerLevel level,
        BlockPos pistonPos,
        Direction moveDir,
        Map<BlockPos, CauldronState> snapshots
) {}
