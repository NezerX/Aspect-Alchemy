package nezerx.aspectalchemy.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import nezerx.aspectalchemy.alchemy.CauldronBreakContext;
import nezerx.aspectalchemy.alchemy.CauldronManager;
import nezerx.aspectalchemy.alchemy.CauldronState;
import nezerx.aspectalchemy.data.CauldronWorldSavedData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(BlockBehaviour.class)
public abstract class BlockBehaviourMixin {

    @Inject(method = "onRemove", at = @At("HEAD"))
    private void aspectalchemy$onRemove(
            BlockState state,
            Level level,
            BlockPos pos,
            BlockState newState,
            boolean movedByPiston,
            CallbackInfo ci
    ) {
        if (movedByPiston || state.is(newState.getBlock()) || !(level instanceof ServerLevel serverLevel)) {
            return;
        }

        if (state.is(Blocks.WATER_CAULDRON)) {
            boolean creativeBreak = CauldronBreakContext.consumeCreativeBreak(pos);
            CauldronWorldSavedData data = CauldronWorldSavedData.get(serverLevel);
            CauldronState cauldron = data.get(pos);
            if (!newState.is(Blocks.CAULDRON)) {
                if (cauldron != null && (!cauldron.getActiveEffects().isEmpty() || cauldron.hasLoadedDye())) {
                    CauldronManager.spawnSpillEffect(serverLevel, pos, state, newState, cauldron);
                } else if (!creativeBreak && state.getValue(LayeredCauldronBlock.LEVEL) == 3 && aspectalchemy$isCleanCauldron(cauldron)) {
                    CauldronManager.queueSourceDrop(serverLevel, pos, newState, false);
                }
            }
            data.remove(serverLevel, pos);
        } else if (state.is(Blocks.LAVA_CAULDRON)) {
            boolean creativeBreak = CauldronBreakContext.consumeCreativeBreak(pos);
            if (!creativeBreak && !newState.is(Blocks.CAULDRON)) {
                CauldronManager.queueSourceDrop(serverLevel, pos, newState, true);
            }
        }
    }

    private static boolean aspectalchemy$isCleanCauldron(CauldronState cauldron) {
        return cauldron == null || (cauldron.getActiveEffects().isEmpty()
                && !cauldron.isBrewCompleted()
                && !cauldron.hasPumpedPotion()
                && !cauldron.hasLoadedDye()
                && cauldron.getIngredientCount() == 0);
    }
}
