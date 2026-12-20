package nezerx.aspectalchemy.fabric.mixin;

import net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariant;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariantAttributes;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.alchemy.PotionContents;
import nezerx.aspectalchemy.compat.create.CreatePotionHelper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Optional;

@Mixin(value = FluidVariantAttributes.class, remap = false)
public abstract class FluidVariantAttributesMixin {
    @Inject(method = "getName", at = @At("HEAD"), cancellable = true)
    private static void aspectalchemy$useCustomPotionFluidName(
            FluidVariant variant,
            CallbackInfoReturnable<Component> cir
    ) {
        if (variant == null || variant.isBlank() || !CreatePotionHelper.isCreatePotionFluid(variant.getFluid())) {
            return;
        }
        Optional<? extends Component> customName = variant.getComponents().get(DataComponents.CUSTOM_NAME);
        if (customName != null && customName.isPresent()) {
            cir.setReturnValue(customName.get().copy());
            return;
        }
        Optional<? extends Component> itemName = variant.getComponents().get(DataComponents.ITEM_NAME);
        if (itemName != null && itemName.isPresent()) {
            cir.setReturnValue(itemName.get().copy());
            return;
        }
        Optional<? extends PotionContents> contents = variant.getComponents().get(DataComponents.POTION_CONTENTS);
        if (contents != null && contents.isPresent()) {
            Component dynamicName = CreatePotionHelper.getPotionDisplayName(null, contents.get());
            if (dynamicName != null) {
                cir.setReturnValue(dynamicName);
            }
        }
    }
}
