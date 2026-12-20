package nezerx.aspectalchemy.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.AbstractCauldronBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import nezerx.aspectalchemy.alchemy.CauldronManager;
import nezerx.aspectalchemy.item.MultiUseFluidBottleItem;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(AbstractCauldronBlock.class)
public abstract class AbstractCauldronBlockMixin {

    @Inject(method = "use", at = @At("HEAD"), cancellable = true)
    private void aspectalchemy$use(
            BlockState state,
            Level level,
            BlockPos pos,
            Player player,
            InteractionHand hand,
            BlockHitResult hit,
            CallbackInfoReturnable<InteractionResult> cir
    ) {
        InteractionResult result = MultiUseFluidBottleItem.tryEarlyCauldronInteraction(
                level, pos, state, player, hand, player.getItemInHand(hand)
        );
        if (result == null) {
            result = CauldronManager.onUse(state, level, pos, player, hand);
        }
        if (result != null) {
            cir.setReturnValue(result);
        }
    }
}
