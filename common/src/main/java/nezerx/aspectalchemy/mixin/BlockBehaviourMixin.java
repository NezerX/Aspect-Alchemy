package nezerx.aspectalchemy.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import nezerx.aspectalchemy.alchemy.CauldronManager;
import nezerx.aspectalchemy.alchemy.CauldronState;
import nezerx.aspectalchemy.data.CauldronWorldSavedData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(BlockBehaviour.class)
public abstract class BlockBehaviourMixin {

    @Inject(method = "affectNeighborsAfterRemoval", at = @At("HEAD"))
    private void aspectalchemy$affectNeighborsAfterRemoval(
            BlockState state,
            ServerLevel level,
            BlockPos pos,
            boolean movedByPiston,
            CallbackInfo ci
    ) {
        if (!movedByPiston && state.is(Blocks.WATER_CAULDRON)) {
            BlockState newState = level.getBlockState(pos);
            if (!newState.is(Blocks.WATER_CAULDRON)) {
                CauldronWorldSavedData data = CauldronWorldSavedData.get(level);
                CauldronState cauldron = data.get(pos);
                if (!newState.is(Blocks.CAULDRON)
                        && cauldron != null
                        && (!cauldron.getActiveEffects().isEmpty() || cauldron.hasLoadedDye())) {
                    CauldronManager.spawnSpillEffect(level, pos, state, newState, cauldron);
                }
                data.remove(level, pos);
            }
        }
    }
}
