package nezerx.aspectalchemy.mixin;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.BrewingStandScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.BrewingStandMenu;
import nezerx.aspectalchemy.AspectAlchemyMod;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(BrewingStandScreen.class)
public abstract class BrewingStandScreenMixin extends AbstractContainerScreen<BrewingStandMenu> {

    @Shadow
    @Final
    private static ResourceLocation FUEL_LENGTH_SPRITE;

    @Unique
    private static final ResourceLocation ASPECTALCHEMY$NEUTRALIZER_TEXTURE =
            ResourceLocation.fromNamespaceAndPath(AspectAlchemyMod.MOD_ID, "textures/gui/container/neutralizer_stand.png");

    @Unique
    private static final Component ASPECTALCHEMY$TITLE =
            Component.translatable("container.aspectalchemy.neutralizer");

    @Unique
    private static final int ASPECTALCHEMY$BAR_X = 77;
    @Unique
    private static final int ASPECTALCHEMY$BAR_Y = 57;
    @Unique
    private static final int ASPECTALCHEMY$BAR_WIDTH = 20;

    protected BrewingStandScreenMixin(BrewingStandMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
    }

    @Inject(method = "init", at = @At("TAIL"))
    private void aspectalchemy$centerNeutralizerTitle(CallbackInfo ci) {
        this.titleLabelX = (this.imageWidth - this.font.width(ASPECTALCHEMY$TITLE)) / 2;
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        graphics.drawString(this.font, ASPECTALCHEMY$TITLE, this.titleLabelX, this.titleLabelY, 0x404040, false);
        graphics.drawString(this.font, this.playerInventoryTitle, this.inventoryLabelX, this.inventoryLabelY, 0x404040, false);
    }

    @Inject(method = "renderBg", at = @At("HEAD"), cancellable = true)
    private void aspectalchemy$renderNeutralizerBg(
            GuiGraphics graphics,
            float partialTick,
            int mouseX,
            int mouseY,
            CallbackInfo ci
    ) {
        ci.cancel();

        int leftPos = (this.width - this.imageWidth) / 2;
        int topPos = (this.height - this.imageHeight) / 2;
        graphics.blit(ASPECTALCHEMY$NEUTRALIZER_TEXTURE, leftPos, topPos, 0, 0, this.imageWidth, this.imageHeight);

        int fuel = this.menu.getFuel();
        int fuelWidth = Mth.clamp((18 * fuel + 20 - 1) / 20, 0, 18);
        if (fuelWidth > 0) {
            graphics.blitSprite(FUEL_LENGTH_SPRITE, 18, 4, 0, 0, leftPos + 60, topPos + 44, fuelWidth, 4);
        }

        int brewTicks = this.menu.getBrewingTicks();
        if (brewTicks > 0) {
            float progress = Mth.clamp(1.0F - (float) brewTicks / 400.0F, 0.0F, 1.0F);
            int fillWidth = Math.round(ASPECTALCHEMY$BAR_WIDTH * progress);
            if (fillWidth > 0) {
                // Fill right-to-left (neutralizer slot 2 flowing into recipient slot 0).
                int endX = leftPos + ASPECTALCHEMY$BAR_X + ASPECTALCHEMY$BAR_WIDTH;
                int startX = endX - fillWidth;
                int startY = topPos + ASPECTALCHEMY$BAR_Y;
                graphics.fill(startX, startY, endX, startY + 1, 0xFF7CEBE2);
                graphics.fill(startX, startY + 1, endX, startY + 3, 0xFF39B5AE);
                graphics.fill(startX, startY + 3, endX, startY + 4, 0xFF237D7A);
            }
        }
    }
}
