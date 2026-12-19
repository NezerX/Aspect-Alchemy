package nezerx.aspectalchemy.mixin;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.BrewingStandScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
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
    private static Identifier FUEL_LENGTH_SPRITE;

    @Unique
    private static final Identifier ASPECTALCHEMY$NEUTRALIZER_TEXTURE =
            Identifier.fromNamespaceAndPath(AspectAlchemyMod.MOD_ID, "textures/gui/container/neutralizer_stand.png");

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
    protected void extractLabels(GuiGraphicsExtractor graphics) {
        graphics.text(this.font, ASPECTALCHEMY$TITLE, this.titleLabelX, this.titleLabelY, 0xFF404040, false);
        graphics.text(this.font, this.playerInventoryTitle, this.inventoryLabelX, this.inventoryLabelY, 0xFF404040, false);
    }

    @Inject(method = "extractBackground", at = @At("HEAD"), cancellable = true)
    private void aspectalchemy$extractNeutralizerBackground(GuiGraphicsExtractor graphics, CallbackInfo ci) {
        ci.cancel();
        super.extractBackground(graphics);

        int leftPos = (this.width - this.imageWidth) / 2;
        int topPos = (this.height - this.imageHeight) / 2;
        graphics.blit(
                GuiPipeline.TEXTURED,
                ASPECTALCHEMY$NEUTRALIZER_TEXTURE,
                leftPos, topPos,
                0.0F, 0.0F,
                this.imageWidth, this.imageHeight,
                256, 256
        );

        int fuel = this.menu.getFuel();
        int totalFuel = this.menu.getTotalFuel();
        int fuelWidth = totalFuel > 0 ? Math.clamp(Mth.positiveCeilDiv(18 * fuel, totalFuel), 0, 18) : 0;
        if (fuelWidth > 0) {
            graphics.blitSprite(
                    GuiPipeline.TEXTURED,
                    FUEL_LENGTH_SPRITE,
                    18, 4,
                    0, 0,
                    leftPos + 60, topPos + 44,
                    fuelWidth, 4
            );
        }

        int brewTicks = this.menu.getBrewingTicks();
        int totalBrewTicks = this.menu.getTotalBrewingTicks();
        if (brewTicks > 0) {
            float denominator = totalBrewTicks > 0 ? (float) totalBrewTicks : 400.0F;
            float progress = Math.clamp(1.0F - (float) brewTicks / denominator, 0.0F, 1.0F);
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
