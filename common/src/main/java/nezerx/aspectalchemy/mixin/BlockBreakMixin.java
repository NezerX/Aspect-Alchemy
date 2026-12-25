package nezerx.aspectalchemy.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import nezerx.aspectalchemy.alchemy.CauldronBreakContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Block.class)
public abstract class BlockBreakMixin {

    @Inject(method = "playerWillDestroy", at = @At("HEAD"))
    private void aspectalchemy$trackCreativeCauldronBreak(
            Level level,
            BlockPos pos,
            BlockState state,
            Player player,
            CallbackInfoReturnable<BlockState> cir
    ) {
        if (!level.isClientSide
                && player != null
                && player.isCreative()
                && (state.is(Blocks.WATER_CAULDRON) || state.is(Blocks.LAVA_CAULDRON))) {
            CauldronBreakContext.markCreativeBreak(pos);
        }
    }
}
