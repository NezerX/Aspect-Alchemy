package nezerx.aspectalchemy.neoforge.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import nezerx.aspectalchemy.compat.create.CreatePotionHelper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

@Pseudo
@Mixin(targets = "com.simibubi.create.content.fluids.OpenEndedPipe$OpenEndFluidHandler", remap = false)
public abstract class OpenEndFluidHandlerMixin {
    @Unique
    private static Field aspectalchemy$outerField;
    @Unique
    private static Method aspectalchemy$getWorldMethod;
    @Unique
    private static Method aspectalchemy$getOutputPosMethod;
    @Unique
    private static boolean aspectalchemy$reflectionInitialized;

    @Unique
    private static void aspectalchemy$initReflection(Object handler) {
        if (aspectalchemy$reflectionInitialized) return;
        aspectalchemy$reflectionInitialized = true;
        try {
            aspectalchemy$outerField = handler.getClass().getDeclaredField("this$0");
            aspectalchemy$outerField.setAccessible(true);
            Class<?> pipeClass = aspectalchemy$outerField.getType();
            aspectalchemy$getWorldMethod = pipeClass.getMethod("getWorld");
            aspectalchemy$getOutputPosMethod = pipeClass.getMethod("getOutputPos");
        } catch (Throwable ignored) {
            aspectalchemy$outerField = null;
        }
    }

    @Unique
    private boolean aspectalchemy$inFill = false;

    @Inject(method = "fill", at = @At("HEAD"), cancellable = true, require = 0)
    private void aspectalchemy$fillCauldronDirectly(
            FluidStack resource,
            IFluidHandler.FluidAction action,
            CallbackInfoReturnable<Integer> cir
    ) {
        if (aspectalchemy$inFill) return;
        aspectalchemy$inFill = true;
        try {
            aspectalchemy$handleCauldronFill(resource, action, cir);
        } finally {
            aspectalchemy$inFill = false;
        }
    }

    @Unique
    private void aspectalchemy$handleCauldronFill(
            FluidStack resource,
            IFluidHandler.FluidAction action,
            CallbackInfoReturnable<Integer> cir
    ) {
        aspectalchemy$initReflection(this);
        if (aspectalchemy$outerField == null) return;

        Level level;
        BlockPos outputPos;
        try {
            Object pipe = aspectalchemy$outerField.get(this);
            level = (Level) aspectalchemy$getWorldMethod.invoke(pipe);
            outputPos = (BlockPos) aspectalchemy$getOutputPosMethod.invoke(pipe);
        } catch (Throwable ignored) {
            return;
        }

        if (!(level instanceof ServerLevel serverLevel)
                || !level.isLoaded(outputPos)
                || resource.isEmpty()) {
            return;
        }
        BlockState state = level.getBlockState(outputPos);
        if (!state.is(Blocks.CAULDRON) && !state.is(Blocks.WATER_CAULDRON)) {
            return;
        }

        PotionContents incoming = resource.get(DataComponents.POTION_CONTENTS);
        int maxLevels = CreatePotionHelper.getFillableCauldronLevels(
                serverLevel, outputPos, resource.getFluid(), incoming
        );
        if (maxLevels <= 0) {
            cir.setReturnValue(0);
            return;
        }

        FluidTank tank = (FluidTank) (Object) this;
        FluidStack buffered = tank.getFluid();
        if (!buffered.isEmpty() && !FluidStack.isSameFluidSameComponents(buffered, resource)) {
            cir.setReturnValue(0);
            return;
        }

        int targetBufferMax = Math.min(tank.getCapacity(), maxLevels * CreatePotionHelper.MB_PER_LEVEL);
        int room = Math.max(0, targetBufferMax - buffered.getAmount());
        int toAccept = Math.min(resource.getAmount(), room);
        if (toAccept <= 0) {
            cir.setReturnValue(0);
            return;
        }

        if (action.simulate()) {
            cir.setReturnValue(toAccept);
            return;
        }

        if (buffered.isEmpty()) {
            buffered = resource.copyWithAmount(toAccept);
            tank.setFluid(buffered);
        } else {
            buffered.grow(toAccept);
        }

        if (buffered.getAmount() >= CreatePotionHelper.MB_PER_LEVEL) {
            int currentMaxLevels = CreatePotionHelper.getFillableCauldronLevels(
                    serverLevel, outputPos, resource.getFluid(), incoming
            );
            int levelsToAdd = Math.min(currentMaxLevels, buffered.getAmount() / CreatePotionHelper.MB_PER_LEVEL);
            if (levelsToAdd > 0) {
                buffered.shrink(levelsToAdd * CreatePotionHelper.MB_PER_LEVEL);
                if (buffered.isEmpty()) {
                    tank.setFluid(FluidStack.EMPTY);
                }
                CreatePotionHelper.fillCauldronLevels(
                        serverLevel, outputPos, resource.getFluid(), incoming, levelsToAdd
                );
            }
        }

        cir.setReturnValue(toAccept);
    }
}
