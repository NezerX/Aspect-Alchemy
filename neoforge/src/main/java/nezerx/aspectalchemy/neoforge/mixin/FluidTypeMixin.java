package nezerx.aspectalchemy.neoforge.mixin;

import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.fluids.FluidStack;
import nezerx.aspectalchemy.compat.create.CreatePotionHelper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = FluidStack.class, remap = false)
public abstract class FluidTypeMixin {
    @Inject(method = "getHoverName", at = @At("HEAD"), cancellable = true)
    private void aspectalchemy$useCustomPotionFluidName(CallbackInfoReturnable<Component> cir) {
        FluidStack self = (FluidStack) (Object) this;
        if (self.isEmpty() || !CreatePotionHelper.isCreatePotionFluid(self.getFluid())) {
            return;
        }
        Component customName = self.get(DataComponents.CUSTOM_NAME);
        if (customName != null) {
            cir.setReturnValue(customName);
            return;
        }
        Component itemName = self.get(DataComponents.ITEM_NAME);
        if (itemName != null) {
            cir.setReturnValue(itemName);
        }
    }
}
