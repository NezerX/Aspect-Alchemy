package nezerx.aspectalchemy.neoforge.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.fluids.FluidStack;
import nezerx.aspectalchemy.compat.create.CreatePotionHelper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "com.simibubi.create.content.fluids.OpenEndedPipe", remap = false)
public abstract class OpenEndedPipeMixin {
    @Shadow
    private Level world;

    @Shadow
    private BlockPos outputPos;

    @Inject(method = "provideFluidToSpace", at = @At("HEAD"), cancellable = true, require = 0)
    private void aspectalchemy$provideFluidToCauldron(
            FluidStack fluid,
            boolean simulate,
            CallbackInfoReturnable<Boolean> cir
    ) {
        if (!(world instanceof ServerLevel serverLevel) || !world.isLoaded(outputPos) || fluid.isEmpty()) {
            return;
        }
        BlockState state = world.getBlockState(outputPos);
        if (!state.is(Blocks.CAULDRON) && !state.is(Blocks.WATER_CAULDRON)) {
            return;
        }
        PotionContents incoming = fluid.get(DataComponents.POTION_CONTENTS);
        int maxLevels = CreatePotionHelper.getFillableCauldronLevels(serverLevel, outputPos, fluid.getFluid(), incoming);
        if (simulate) {
            cir.setReturnValue(maxLevels > 0);
            return;
        }
        if (maxLevels <= 0 || fluid.getAmount() < CreatePotionHelper.MB_PER_LEVEL) {
            cir.setReturnValue(false);
            return;
        }
        CreatePotionHelper.fillCauldronLevels(serverLevel, outputPos, fluid.getFluid(), incoming, 1);
        cir.setReturnValue(true);
    }
}
