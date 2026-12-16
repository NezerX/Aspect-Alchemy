package nezerx.aspectalchemy.neoforge.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import nezerx.aspectalchemy.compat.create.CreatePotionHelper;
import nezerx.aspectalchemy.neoforge.compat.CreateNeoForgeCompat;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "com.simibubi.create.content.fluids.pipes.VanillaFluidTargets", remap = false)
public abstract class VanillaFluidTargetsMixin {
    @Inject(method = "drainBlock", at = @At("HEAD"), cancellable = true, require = 0)
    private static void aspectalchemy$drainCauldron(
            Level level,
            BlockPos pos,
            BlockState state,
            boolean simulate,
            CallbackInfoReturnable<FluidStack> cir
    ) {
        if (!state.is(Blocks.WATER_CAULDRON) || !(level instanceof ServerLevel serverLevel)) {
            return;
        }

        CreatePotionHelper.CauldronSnapshot snap = CreatePotionHelper.inspectCauldron(serverLevel, pos);
        if (snap.level() <= 0 || snap.kind() == CreatePotionHelper.CauldronFluidKind.BLOCKED) {
            cir.setReturnValue(FluidStack.EMPTY);
            return;
        }

        if (snap.kind() == CreatePotionHelper.CauldronFluidKind.POTION && snap.potionContents() != null) {
            FluidStack stack = CreateNeoForgeCompat.createPotionFluidStack(
                    CreatePotionHelper.MB_PER_LEVEL,
                    snap.potionContents(),
                    snap.displayName()
            );
            if (!simulate && !stack.isEmpty()) {
                CreatePotionHelper.drainCauldronLevels(serverLevel, pos, 1);
            }
            cir.setReturnValue(stack);
            return;
        }

        if (snap.kind() == CreatePotionHelper.CauldronFluidKind.WATER) {
            if (!simulate) {
                CreatePotionHelper.drainCauldronLevels(serverLevel, pos, 1);
            }
            cir.setReturnValue(new FluidStack(Fluids.WATER, CreatePotionHelper.MB_PER_LEVEL));
            return;
        }

        cir.setReturnValue(FluidStack.EMPTY);
    }
}
