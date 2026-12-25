package nezerx.aspectalchemy.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.components.inventory.EnchantmentOptionButton;
import net.minecraft.client.gui.screens.inventory.EnchantmentNames;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.world.inventory.EnchantmentMenu;
import nezerx.aspectalchemy.client.ClientEnchantmentPreviewCache;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(EnchantmentOptionButton.class)
public abstract class EnchantmentOptionButtonMixin {

    @Shadow @Final private EnchantmentMenu menu;
    @Shadow @Final private int index;

    @Redirect(
            method = "extractContents",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/gui/screens/inventory/EnchantmentNames;getRandomName(Lnet/minecraft/client/gui/Font;I)Lnet/minecraft/network/chat/FormattedText;"
            )
    )
    private FormattedText aspectalchemy$replaceWithInsightPreview(EnchantmentNames instance, Font font, int maxWidth) {
        FormattedText preview = ClientEnchantmentPreviewCache.formatButtonLabel(
                Minecraft.getInstance(), this.menu, this.index, font, maxWidth
        );
        return preview != null ? preview : instance.getRandomName(font, maxWidth);
    }
}
