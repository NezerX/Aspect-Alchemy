package nezerx.aspectalchemy.forge.mixin;

import net.minecraft.network.chat.Component;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.FluidType;
import nezerx.aspectalchemy.compat.create.CreatePotionHelper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = FluidType.class, remap = false)
public abstract class FluidTypeMixin {
    @Inject(
            method = "getDescription(Lnet/minecraftforge/fluids/FluidStack;)Lnet/minecraft/network/chat/Component;",
            at = @At("HEAD"),
            cancellable = true
    )
    private void aspectalchemy$useCustomPotionFluidName(FluidStack stack, CallbackInfoReturnable<Component> cir) {
        if (stack == null || stack.isEmpty() || !CreatePotionHelper.isCreatePotionFluid(stack.getFluid())) {
            return;
        }
        Component customName = CreatePotionHelper.readCustomDisplayName(stack.getTag());
        if (customName != null) {
            cir.setReturnValue(customName);
            return;
        }
        Component dynamicName = CreatePotionHelper.getPotionDisplayName(null, stack.getTag());
        if (dynamicName != null) {
            cir.setReturnValue(dynamicName);
        }
    }
}
