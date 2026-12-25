package nezerx.aspectalchemy.alchemy;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;

import java.util.Map;

/**
 * Snapshot record for a piston push containing tracked Aspect Alchemy cauldrons.
 * Kept top-level outside {@code PistonBaseBlockMixin} to obey the no-inner-classes-in-mixins rule.
 */
public record PistonPendingMove(
        ServerLevel level,
        BlockPos pistonPos,
        Direction moveDir,
        Map<BlockPos, CauldronState> snapshots
) {}
