package nezerx.aspectalchemy.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.InsideBlockEffectApplier;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.block.state.BlockState;
import nezerx.aspectalchemy.alchemy.CauldronManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LayeredCauldronBlock.class)
public abstract class LayeredCauldronBlockMixin {

    @Inject(method = "entityInside", at = @At("HEAD"), cancellable = true)
    private void aspectalchemy$entityInsideHead(
            BlockState state,
            Level level,
            BlockPos pos,
            Entity entity,
            InsideBlockEffectApplier effectApplier,
            boolean isPrecise,
            CallbackInfo ci
    ) {
        if (CauldronManager.shouldCancelVanillaEntityInside(state, level, pos, entity)) {
            if (entity.isOnFire() && CauldronManager.isEntityInsideContent(state, pos, entity)) {
                entity.clearFire();
            }
            CauldronManager.onEntityInside(state, level, pos, entity);
            ci.cancel();
        }
    }

    @Inject(method = "entityInside", at = @At("TAIL"))
    private void aspectalchemy$entityInside(
            BlockState state,
            Level level,
            BlockPos pos,
            Entity entity,
            InsideBlockEffectApplier effectApplier,
            boolean isPrecise,
            CallbackInfo ci
    ) {
        CauldronManager.onEntityInside(state, level, pos, entity);
    }
}
