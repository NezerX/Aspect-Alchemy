package nezerx.aspectalchemy.mixin;

import net.minecraft.world.inventory.FurnaceFuelSlot;
import net.minecraft.world.item.ItemStack;
import nezerx.aspectalchemy.init.ModItems;
import nezerx.aspectalchemy.item.MultiUseFluidBottleItem;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(FurnaceFuelSlot.class)
public abstract class FurnaceFuelSlotMixin {

    @Inject(method = "mayPlace", at = @At("HEAD"), cancellable = true)
    private void aspectalchemy$allowLavaBottleInMenuSlot(ItemStack stack, CallbackInfoReturnable<Boolean> cir) {
        if (stack.is(ModItems.LAVA_BOTTLE_LARGE.get())
                && stack.getItem() instanceof MultiUseFluidBottleItem bottle
                && bottle.getSipsLeft(stack) > 0) {
            cir.setReturnValue(true);
        }
    }
}
