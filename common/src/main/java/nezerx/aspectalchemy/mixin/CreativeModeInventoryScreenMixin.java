package nezerx.aspectalchemy.mixin;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.components.inventory.SlotWidget;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import nezerx.aspectalchemy.client.CreativePotionPickerState;
import org.joml.Matrix3x2fStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(CreativeModeInventoryScreen.class)
public abstract class CreativeModeInventoryScreenMixin
        extends AbstractContainerScreen<CreativeModeInventoryScreen.ItemPickerMenu> {

    @Shadow
    private boolean isCreativeSlot(SlotWidget slot) {
        throw new AssertionError();
    }

    @Unique
    private boolean aspectalchemy$consumedPickerClick = false;

    protected CreativeModeInventoryScreenMixin(
            CreativeModeInventoryScreen.ItemPickerMenu menu,
            Inventory playerInventory,
            Component title
    ) {
        super(menu, playerInventory, title);
    }

    @Inject(method = "slotClicked", at = @At("HEAD"), cancellable = true)
    private void aspectalchemy$handleCreativePotionClick(
            SlotWidget slotWidget,
            int slotId,
            int mouseButton,
            ContainerInput containerInput,
            CallbackInfo ci
    ) {
        if (this.aspectalchemy$consumedPickerClick) {
            ci.cancel();
            return;
        }
        if (slotWidget == null || !this.isCreativeSlot(slotWidget) || mouseButton != 0 || containerInput != ContainerInput.PICKUP) {
            CreativePotionPickerState.close();
            return;
        }
        Slot slot = slotWidget.slot();
        ItemStack stack = slot.getItem();
        if (CreativePotionPickerState.isEligiblePotion(stack)) {
            CreativePotionPickerState.open(stack, slotWidget.getX(), slotWidget.getY());
        } else {
            CreativePotionPickerState.close();
        }
    }

    @Inject(method = "mouseClicked", at = @At("HEAD"), cancellable = true)
    private void aspectalchemy$handlePickerMouseClick(
            MouseButtonEvent event,
            boolean isDoubleClick,
            CallbackInfoReturnable<Boolean> cir
    ) {
        this.aspectalchemy$consumedPickerClick = false;
        if (!CreativePotionPickerState.isOpen()) {
            return;
        }
        if (CreativePotionPickerState.isInsidePopup(event.x(), event.y(), this.width, this.height)) {
            this.aspectalchemy$consumedPickerClick = true;
            if (event.button() == 0) {
                int idx = CreativePotionPickerState.getHoveredCellIndex(event.x(), event.y(), this.width, this.height);
                if (idx >= 0) {
                    ItemStack chosen = CreativePotionPickerState.getVariant(idx);
                    if (!chosen.isEmpty()) {
                        this.menu.setCarried(chosen.copy());
                        if (this.minecraft != null) {
                            this.minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK));
                        }
                    }
                }
            }
            cir.setReturnValue(true);
            return;
        }
        CreativePotionPickerState.close();
    }

    @Inject(method = "mouseDragged", at = @At("HEAD"), cancellable = true)
    private void aspectalchemy$handlePickerMouseDrag(
            MouseButtonEvent event,
            double dragX,
            double dragY,
            CallbackInfoReturnable<Boolean> cir
    ) {
        if (this.aspectalchemy$consumedPickerClick) {
            cir.setReturnValue(true);
        }
    }

    @Inject(method = "mouseReleased", at = @At("HEAD"), cancellable = true)
    private void aspectalchemy$handlePickerMouseRelease(
            MouseButtonEvent event,
            CallbackInfoReturnable<Boolean> cir
    ) {
        if (this.aspectalchemy$consumedPickerClick) {
            this.aspectalchemy$consumedPickerClick = false;
            cir.setReturnValue(true);
            return;
        }
        if (CreativePotionPickerState.isOpen() && CreativePotionPickerState.isInsidePopup(event.x(), event.y(), this.width, this.height)) {
            cir.setReturnValue(true);
        }
    }

    @Inject(method = "mouseScrolled", at = @At("HEAD"))
    private void aspectalchemy$closePickerOnScroll(double mouseX, double mouseY, double scrollX, double scrollY, CallbackInfoReturnable<Boolean> cir) {
        this.aspectalchemy$consumedPickerClick = false;
        CreativePotionPickerState.close();
    }

    @Inject(method = "selectTab", at = @At("HEAD"))
    private void aspectalchemy$closePickerOnTabSwitch(CreativeModeTab tab, CallbackInfo ci) {
        this.aspectalchemy$consumedPickerClick = false;
        CreativePotionPickerState.close();
    }

    @Inject(method = "keyPressed", at = @At("HEAD"), cancellable = true)
    private void aspectalchemy$closePickerOnEscape(KeyEvent event, CallbackInfoReturnable<Boolean> cir) {
        if (event.key() == InputConstants.KEY_ESCAPE && CreativePotionPickerState.isOpen()) {
            this.aspectalchemy$consumedPickerClick = false;
            CreativePotionPickerState.close();
            cir.setReturnValue(true);
        }
    }

    @Inject(method = "removed", at = @At("HEAD"))
    private void aspectalchemy$closePickerOnRemoved(CallbackInfo ci) {
        this.aspectalchemy$consumedPickerClick = false;
        CreativePotionPickerState.close();
    }

    @Inject(method = "resize", at = @At("HEAD"))
    private void aspectalchemy$closePickerOnResize(int width, int height, CallbackInfo ci) {
        this.aspectalchemy$consumedPickerClick = false;
        CreativePotionPickerState.close();
    }

    @Inject(method = "extractRenderState", at = @At("RETURN"))
    private void aspectalchemy$renderPotionPicker(GuiGraphicsExtractor extractor, CallbackInfo ci) {
        if (!CreativePotionPickerState.isOpen()) {
            return;
        }

        int mouseX = extractor.mouseX();
        int mouseY = extractor.mouseY();
        int px = CreativePotionPickerState.getPopupX(this.width);
        int py = CreativePotionPickerState.getPopupY(this.height);
        int w = CreativePotionPickerState.POPUP_WIDTH;
        int h = CreativePotionPickerState.POPUP_HEIGHT;
        int hovered = CreativePotionPickerState.getHoveredCellIndex(mouseX, mouseY, this.width, this.height);

        extractor.nextStratum();

        // Vanilla-style beveled gray popup panel
        extractor.fill(GuiPipeline.DEFAULT, px - 1, py - 1, px + w + 1, py + h + 1, 0xFF000000);
        extractor.fill(GuiPipeline.DEFAULT, px, py, px + w, py + h, 0xFFC6C6C6);
        extractor.fill(GuiPipeline.DEFAULT, px, py, px + w - 1, py + 1, 0xFFFFFFFF);
        extractor.fill(GuiPipeline.DEFAULT, px, py, px + 1, py + h - 1, 0xFFFFFFFF);
        extractor.fill(GuiPipeline.DEFAULT, px + 1, py + h - 1, px + w, py + h, 0xFF555555);
        extractor.fill(GuiPipeline.DEFAULT, px + w - 1, py + 1, px + w, py + h, 0xFF555555);

        int cy = CreativePotionPickerState.getCellY(py);
        Matrix3x2fStack pose = extractor.pose();
        for (int i = 0; i < CreativePotionPickerState.VARIANT_COUNT; i++) {
            int cx = CreativePotionPickerState.getCellX(px, i);
            ItemStack variant = CreativePotionPickerState.getVariant(i);

            extractor.fill(GuiPipeline.DEFAULT, cx, cy, cx + 18, cy + 18, 0xFF8B8B8B);
            extractor.fill(GuiPipeline.DEFAULT, cx, cy, cx + 17, cy + 1, 0xFF373737);
            extractor.fill(GuiPipeline.DEFAULT, cx, cy, cx + 1, cy + 17, 0xFF373737);
            extractor.fill(GuiPipeline.DEFAULT, cx + 1, cy + 17, cx + 18, cy + 18, 0xFFFFFFFF);
            extractor.fill(GuiPipeline.DEFAULT, cx + 17, cy + 1, cx + 18, cy + 18, 0xFFFFFFFF);

            if (!variant.isEmpty()) {
                extractor.item(variant, cx + 1, cy + 1);
            }

            if (i == hovered) {
                extractor.fill(GuiPipeline.DEFAULT, cx + 1, cy + 1, cx + 17, cy + 17, 0x80FFFFFF);
            }

            String badge = String.valueOf(CreativePotionPickerState.SIP_BADGES[i]);
            pose.pushMatrix();
            pose.translate(cx + 16.5F, cy + 12.0F);
            pose.scale(0.65F, 0.65F);
            extractor.text(this.font, badge, -this.font.width(badge), 0, 0xFFFFFFFF, true);
            pose.popMatrix();
        }

        if (hovered >= 0) {
            ItemStack hoveredStack = CreativePotionPickerState.getVariant(hovered);
            if (!hoveredStack.isEmpty()) {
                extractor.setTooltipForNextFrame(this.font, hoveredStack, mouseX, mouseY);
            }
        }
    }
}
