package nezerx.aspectalchemy.neoforge.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;
import nezerx.aspectalchemy.neoforge.compat.CreateNeoForgeCompat;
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
    private boolean aspectalchemy$inInsert = false;

    @Inject(
            method = "insert(ILnet/neoforged/neoforge/transfer/fluid/FluidResource;ILnet/neoforged/neoforge/transfer/transaction/TransactionContext;)I",
            at = @At("HEAD"),
            cancellable = true,
            require = 0
    )
    private void aspectalchemy$fillCauldronDirectly(
            int index,
            FluidResource resource,
            int amount,
            TransactionContext transaction,
            CallbackInfoReturnable<Integer> cir
    ) {
        if (aspectalchemy$inInsert) return;
        aspectalchemy$inInsert = true;
        try {
            aspectalchemy$handleCauldronFill(resource, amount, transaction, cir);
        } finally {
            aspectalchemy$inInsert = false;
        }
    }

    @Unique
    private void aspectalchemy$handleCauldronFill(
            FluidResource resource,
            int amount,
            TransactionContext transaction,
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
                || resource.isEmpty()
                || amount <= 0) {
            return;
        }
        BlockState state = level.getBlockState(outputPos);
        if (!state.is(Blocks.CAULDRON) && !state.is(Blocks.WATER_CAULDRON)) {
            return;
        }

        int accepted = CreateNeoForgeCompat.tryFillCauldronFromPipe(
                serverLevel, outputPos, resource, amount, transaction
        );
        cir.setReturnValue(accepted);
    }
}
