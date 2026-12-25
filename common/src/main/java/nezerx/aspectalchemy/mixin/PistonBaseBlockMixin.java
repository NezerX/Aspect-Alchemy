package nezerx.aspectalchemy.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.piston.PistonBaseBlock;
import net.minecraft.world.level.block.piston.PistonStructureResolver;
import nezerx.aspectalchemy.alchemy.CauldronState;
import nezerx.aspectalchemy.alchemy.PistonPendingMove;
import nezerx.aspectalchemy.data.CauldronWorldSavedData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Mixin(PistonBaseBlock.class)
public abstract class PistonBaseBlockMixin {

    @Unique
    private static final ThreadLocal<Deque<PistonPendingMove>> ASPECTALCHEMY$PENDING_MOVES =
            ThreadLocal.withInitial(ArrayDeque::new);

    @Inject(
            method = "moveBlocks",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/level/block/piston/PistonStructureResolver;getToDestroy()Ljava/util/List;"
            )
    )
    private void aspectalchemy$snapshotCauldronsBeforeMove(
            Level level,
            BlockPos pos,
            Direction direction,
            boolean extending,
            CallbackInfoReturnable<Boolean> cir
    ) {
        if (!(level instanceof ServerLevel serverLevel)) {
            return;
        }

        PistonStructureResolver resolver = new PistonStructureResolver(level, pos, direction, extending);
        if (!resolver.resolve()) {
            return;
        }
        List<BlockPos> toPush = resolver.getToPush();
        if (toPush.isEmpty()) {
            return;
        }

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
            ASPECTALCHEMY$PENDING_MOVES.get().push(new PistonPendingMove(serverLevel, pos.immutable(), moveDir, snapshots));
        }
    }

    @Inject(method = "moveBlocks", at = @At("RETURN"))
    private void aspectalchemy$commitCauldronsAfterMove(
            Level level,
            BlockPos pos,
            Direction direction,
            boolean extending,
            CallbackInfoReturnable<Boolean> cir
    ) {
        if (!(level instanceof ServerLevel serverLevel)) {
            return;
        }

        Deque<PistonPendingMove> stack = ASPECTALCHEMY$PENDING_MOVES.get();
        if (stack.isEmpty()) {
            ASPECTALCHEMY$PENDING_MOVES.remove();
            return;
        }

        PistonPendingMove top = stack.peek();
        if (top.level() != serverLevel || !top.pistonPos().equals(pos)) {
            return;
        }

        stack.pop();
        if (stack.isEmpty()) {
            ASPECTALCHEMY$PENDING_MOVES.remove();
        }
        if (cir.getReturnValueZ()) {
            CauldronWorldSavedData.get(serverLevel).moveStates(serverLevel, top.snapshots(), top.moveDir());
        }
    }
}
