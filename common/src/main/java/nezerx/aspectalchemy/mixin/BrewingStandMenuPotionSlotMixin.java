package nezerx.aspectalchemy.mixin;

import net.minecraft.world.item.ItemStack;
import nezerx.aspectalchemy.item.PotionStackAdapter;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(targets = "net.minecraft.world.inventory.BrewingStandMenu$PotionSlot")
public abstract class BrewingStandMenuPotionSlotMixin {

    // Inject into both mayPlace and static mayPlaceItem to cover both Fabric and Forge (BrewingRecipeRegistry).
    @Inject(method = "mayPlace(Lnet/minecraft/world/item/ItemStack;)Z", at = @At("HEAD"), cancellable = true)
    private void aspectalchemy$allowMultiUseInMayPlace(ItemStack stack, CallbackInfoReturnable<Boolean> cir) {
        if (PotionStackAdapter.isBrewingStandPotionItem(stack)) {
            cir.setReturnValue(true);
        }
    }

    @Inject(method = "mayPlaceItem(Lnet/minecraft/world/item/ItemStack;)Z", at = @At("HEAD"), cancellable = true)
    private static void aspectalchemy$allowMultiUsePotionItem(ItemStack stack, CallbackInfoReturnable<Boolean> cir) {
        if (PotionStackAdapter.isBrewingStandPotionItem(stack)) {
            cir.setReturnValue(true);
        }
    }
}
