package nezerx.aspectalchemy.mixin;

import net.minecraft.world.inventory.AbstractContainerMenu;
import nezerx.aspectalchemy.alchemy.EnchantmentPreviewMenuAccess;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(AbstractContainerMenu.class)
public abstract class AbstractContainerMenuMixin {
    @Inject(method = "broadcastChanges", at = @At("HEAD"))
    private void aspectalchemy$syncEnchantmentPreview(CallbackInfo ci) {
        if (this instanceof EnchantmentPreviewMenuAccess access) {
            access.aspectalchemy$syncEnchantmentPreviewIfChanged();
        }
    }
}
