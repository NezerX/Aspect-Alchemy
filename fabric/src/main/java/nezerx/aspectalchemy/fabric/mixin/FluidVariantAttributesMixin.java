package nezerx.aspectalchemy.fabric.mixin;

import net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariant;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariantAttributes;
import net.minecraft.network.chat.Component;
import nezerx.aspectalchemy.compat.create.CreatePotionHelper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(FluidVariantAttributes.class)
public abstract class FluidVariantAttributesMixin {
    @Inject(method = "getName", at = @At("HEAD"), cancellable = true)
    private static void aspectalchemy$useCustomPotionFluidName(
            FluidVariant variant,
            CallbackInfoReturnable<Component> cir
    ) {
        if (variant == null || variant.isBlank() || !CreatePotionHelper.isCreatePotionFluid(variant.getFluid())) {
            return;
        }
        Component customName = CreatePotionHelper.readCustomDisplayName(variant.getNbt());
        if (customName != null) {
            cir.setReturnValue(customName);
            return;
        }
        Component dynamicName = CreatePotionHelper.getPotionDisplayName(null, variant.getNbt());
        if (dynamicName != null) {
            cir.setReturnValue(dynamicName);
        }
    }
}
