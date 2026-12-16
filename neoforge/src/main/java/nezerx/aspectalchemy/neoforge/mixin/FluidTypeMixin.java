package nezerx.aspectalchemy.neoforge.mixin;

import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidType;
import nezerx.aspectalchemy.compat.create.CreatePotionHelper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = FluidType.class, remap = false)
public abstract class FluidTypeMixin {
    @Inject(
            method = "getDescription(Lnet/neoforged/neoforge/fluids/FluidStack;)Lnet/minecraft/network/chat/Component;",
            at = @At("HEAD"),
            cancellable = true
    )
    private void aspectalchemy$useCustomPotionFluidName(FluidStack stack, CallbackInfoReturnable<Component> cir) {
        if (stack == null || stack.isEmpty() || !CreatePotionHelper.isCreatePotionFluid(stack.getFluid())) {
            return;
        }
        Component customName = stack.get(DataComponents.CUSTOM_NAME);
        if (customName != null) {
            cir.setReturnValue(customName);
            return;
        }
        Component itemName = stack.get(DataComponents.ITEM_NAME);
        if (itemName != null) {
            cir.setReturnValue(itemName);
        }
    }
}
