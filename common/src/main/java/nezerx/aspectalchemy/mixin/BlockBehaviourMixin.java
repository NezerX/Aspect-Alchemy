package nezerx.aspectalchemy.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.level.block.Block;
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

    @Inject(method = "affectNeighborsAfterRemoval", at = @At("HEAD"))
    private void aspectalchemy$affectNeighborsAfterRemoval(
            BlockState state,
            ServerLevel level,
            BlockPos pos,
            boolean movedByPiston,
            CallbackInfo ci
    ) {
        if (movedByPiston) {
            return;
        }
        BlockState newState = level.getBlockState(pos);
        boolean suppressSourceDrop = CauldronBreakContext.consumeCreativeBreak(pos);

        if (state.is(Blocks.WATER_CAULDRON) && !newState.is(Blocks.WATER_CAULDRON)) {
            CauldronWorldSavedData data = CauldronWorldSavedData.get(level);
            CauldronState cauldron = data.get(pos);
            boolean hasBrewOrDye = cauldron != null
                    && (!cauldron.getActiveEffects().isEmpty() || cauldron.hasLoadedDye());

            if (!newState.is(Blocks.CAULDRON) && hasBrewOrDye) {
                CauldronManager.spawnSpillEffect(level, pos, state, newState, cauldron);
            } else if (!suppressSourceDrop
                    && newState.isAir()
                    && state.getValue(LayeredCauldronBlock.LEVEL) == 3
                    && (cauldron == null || (cauldron.getActiveEffects().isEmpty()
                    && !cauldron.hasLoadedDye()
                    && !cauldron.isBrewCompleted()
                    && !cauldron.hasPumpedPotion()
                    && cauldron.getIngredientCount() == 0))) {
                if (Boolean.TRUE.equals(level.environmentAttributes().getValue(EnvironmentAttributes.WATER_EVAPORATES, pos))) {
                    level.playSound(null, pos, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.5F,
                            2.6F + (level.getRandom().nextFloat() - level.getRandom().nextFloat()) * 0.8F);
                    level.sendParticles(ParticleTypes.LARGE_SMOKE,
                            pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
                            8, 0.3, 0.3, 0.3, 0.0);
                } else {
                    level.setBlock(pos, Blocks.WATER.defaultBlockState(), Block.UPDATE_ALL);
                }
            }
            data.remove(level, pos);
            return;
        }

        if (state.is(Blocks.LAVA_CAULDRON) && newState.isAir() && !suppressSourceDrop) {
            level.setBlock(pos, Blocks.LAVA.defaultBlockState(), Block.UPDATE_ALL);
        }
    }
}
