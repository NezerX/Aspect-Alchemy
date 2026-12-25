package nezerx.aspectalchemy.mixin;

import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.EnchantmentScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.EnchantmentMenu;
import nezerx.aspectalchemy.client.ClientEnchantmentPreviewCache;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(EnchantmentScreen.class)
public abstract class EnchantmentScreenMixin extends AbstractContainerScreen<EnchantmentMenu> {

    protected EnchantmentScreenMixin(EnchantmentMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
    }

    @Inject(method = "getTooltip", at = @At("HEAD"), cancellable = true)
    private void aspectalchemy$enhanceTooltipWithInsight(int index, Component clue, CallbackInfoReturnable<Tooltip> cir) {
        if (this.minecraft == null) {
            return;
        }
        Tooltip insightTooltip = ClientEnchantmentPreviewCache.buildInsightTooltip(this.minecraft, this.menu, index);
        if (insightTooltip != null) {
            cir.setReturnValue(insightTooltip);
        }
    }

    @Override
    public void removed() {
        ClientEnchantmentPreviewCache.clear();
        super.removed();
    }
}
