package nezerx.aspectalchemy.mixin;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.item.ItemStack;
import nezerx.aspectalchemy.alchemy.BattleOilHelper;
import nezerx.aspectalchemy.alchemy.BattleOilHelper.CoatedOilData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Draws a crisp thin colored bar representing remaining battle oil charges right above
 * the vanilla durability bar (or near the bottom if undamaged), with no vanilla glint.
 */
@Mixin(GuiGraphics.class)
public abstract class GuiGraphicsMixin {

    @Inject(
            method = "renderItemDecorations(Lnet/minecraft/client/gui/Font;Lnet/minecraft/world/item/ItemStack;IILjava/lang/String;)V",
            at = @At(
                    value = "INVOKE",
                    target = "Lcom/mojang/blaze3d/vertex/PoseStack;popPose()V"
            )
    )
    private void aspectalchemy$renderBattleOilBar(
            Font font,
            ItemStack stack,
            int x,
            int y,
            String text,
            CallbackInfo ci
    ) {
        CoatedOilData oil = BattleOilHelper.getOil(stack);
        if (oil == null) {
            return;
        }
        int barWidth = Math.max(1, Math.min(13, Math.round(13.0F * oil.charges() / Math.max(1, oil.maxCharges()))));
        int barX = x + 2;
        int barY = stack.isBarVisible() ? y + 11 : y + 13;

        GuiGraphics self = (GuiGraphics) (Object) this;
        self.fill(RenderType.guiOverlay(), barX, barY, barX + 13, barY + 2, 0xFF000000);
        self.fill(RenderType.guiOverlay(), barX, barY, barX + barWidth, barY + 1, 0xFF000000 | oil.color());
    }
}
