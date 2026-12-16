package nezerx.aspectalchemy.mixin;

import net.minecraft.world.item.ItemStack;
import nezerx.aspectalchemy.item.MultiUsePotionItem;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "com.simibubi.create.content.fluids.potion.PotionFluidHandler", remap = false)
public abstract class PotionFluidHandlerMixin {
    @Inject(method = "isPotionItem", at = @At("HEAD"), cancellable = true, require = 0)
    private static void aspectalchemy$excludeMultiUsePotion(ItemStack stack, CallbackInfoReturnable<Boolean> cir) {
        if (stack.getItem() instanceof MultiUsePotionItem) {
            cir.setReturnValue(false);
        }
    }
}
