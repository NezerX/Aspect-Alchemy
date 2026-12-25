package nezerx.aspectalchemy.mixin;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.world.item.ItemStack;
import nezerx.aspectalchemy.alchemy.BattleOilHelper;
import nezerx.aspectalchemy.alchemy.CoatedOilData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Draws a crisp thin colored bar representing remaining battle oil charges right above
 * the vanilla durability bar (or near the bottom if undamaged), with no vanilla glint.
 */
@Mixin(GuiGraphicsExtractor.class)
public abstract class GuiGraphicsMixin {

    @Inject(
            method = "itemDecorations(Lnet/minecraft/client/gui/Font;Lnet/minecraft/world/item/ItemStack;IILjava/lang/String;)V",
            at = @At(
                    value = "INVOKE",
                    target = "Lorg/joml/Matrix3x2fStack;popMatrix()Lorg/joml/Matrix3x2fStack;"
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
        int barWidth = Math.clamp(Math.round(13.0F * oil.charges() / Math.max(1, oil.maxCharges())), 1, 13);
        int barX = x + 2;
        int barY = stack.isBarVisible() ? y + 11 : y + 13;

        GuiGraphicsExtractor self = (GuiGraphicsExtractor) (Object) this;
        self.fill(GuiPipeline.DEFAULT, barX, barY, barX + 13, barY + 2, 0xFF000000);
        self.fill(GuiPipeline.DEFAULT, barX, barY, barX + barWidth, barY + 1, 0xFF000000 | oil.color());
    }
}
