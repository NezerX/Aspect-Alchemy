package nezerx.aspectalchemy.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.piston.PistonBaseBlock;
import net.minecraft.world.level.block.piston.PistonStructureResolver;
import nezerx.aspectalchemy.alchemy.CauldronState;
import nezerx.aspectalchemy.alchemy.PendingPistonMove;
import nezerx.aspectalchemy.data.CauldronWorldSavedData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Mixin(PistonBaseBlock.class)
public abstract class PistonBaseBlockMixin {

    @Unique
    private static final ThreadLocal<Deque<PendingPistonMove>> ASPECTALCHEMY$PENDING_MOVES =
            ThreadLocal.withInitial(ArrayDeque::new);

    @WrapMethod(method = "moveBlocks")
    private boolean aspectalchemy$wrapMoveBlocks(
            Level level,
            BlockPos pos,
            Direction direction,
            boolean extending,
            Operation<Boolean> original
    ) {
        if (!(level instanceof ServerLevel serverLevel)) {
            return original.call(level, pos, direction, extending);
        }

        PendingPistonMove pending = null;
        PistonStructureResolver resolver = new PistonStructureResolver(level, pos, direction, extending);
        if (resolver.resolve()) {
            List<BlockPos> toPush = resolver.getToPush();
            if (!toPush.isEmpty()) {
                CauldronWorldSavedData data = CauldronWorldSavedData.get(serverLevel);
                Map<BlockPos, CauldronState> snapshots = null;
                for (BlockPos movedPos : toPush) {
                    if (!serverLevel.getBlockState(movedPos).is(Blocks.WATER_CAULDRON)) {
                        continue;
                    }
                    CauldronState state = data.get(movedPos);
                    if (state != null) {
                        if (snapshots == null) {
                            snapshots = new HashMap<>();
                        }
                        snapshots.put(movedPos.immutable(), state.copy());
                    }
                }
                if (snapshots != null) {
                    Direction moveDir = extending ? direction : direction.getOpposite();
                    pending = new PendingPistonMove(serverLevel, pos.immutable(), moveDir, snapshots);
                }
            }
        }

        if (pending == null) {
            return original.call(level, pos, direction, extending);
        }

        Deque<PendingPistonMove> stack = ASPECTALCHEMY$PENDING_MOVES.get();
        stack.push(pending);
        boolean moved = false;
        try {
            moved = original.call(level, pos, direction, extending);
            return moved;
        } finally {
            if (!stack.isEmpty() && stack.peek() == pending) {
                stack.pop();
            } else {
                stack.remove(pending);
            }
            if (stack.isEmpty()) {
                ASPECTALCHEMY$PENDING_MOVES.remove();
            }
            if (moved) {
                CauldronWorldSavedData.get(serverLevel).moveStates(serverLevel, pending.snapshots(), pending.moveDir());
            }
        }
    }
}
