package nezerx.aspectalchemy.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.gui.screens.inventory.EffectRenderingInventoryScreen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import nezerx.aspectalchemy.client.CreativePotionPickerState;
import org.lwjgl.glfw.GLFW;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(CreativeModeInventoryScreen.class)
public abstract class CreativeModeInventoryScreenMixin
        extends EffectRenderingInventoryScreen<CreativeModeInventoryScreen.ItemPickerMenu> {

    @Shadow
    private boolean isCreativeSlot(Slot slot) {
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
    private void aspectalchemy$handleCreativePotionClick(Slot slot, int slotId, int mouseButton, ClickType clickType, CallbackInfo ci) {
        if (this.aspectalchemy$consumedPickerClick) {
            ci.cancel();
            return;
        }
        if (!this.isCreativeSlot(slot) || mouseButton != 0 || clickType != ClickType.PICKUP) {
            return;
        }
        ItemStack stack = slot.getItem();
        if (CreativePotionPickerState.isEligiblePotion(stack)) {
            CreativePotionPickerState.open(stack, this.leftPos + slot.x, this.topPos + slot.y);
        } else {
            CreativePotionPickerState.close();
        }
    }

    @Inject(method = "mouseClicked", at = @At("HEAD"), cancellable = true)
    private void aspectalchemy$handlePickerMouseClick(double mouseX, double mouseY, int button, CallbackInfoReturnable<Boolean> cir) {
        this.aspectalchemy$consumedPickerClick = false;
        if (!CreativePotionPickerState.isOpen()) {
            return;
        }
        if (CreativePotionPickerState.isInsidePopup(mouseX, mouseY, this.width, this.height)) {
            this.aspectalchemy$consumedPickerClick = true;
            if (button == 0) {
                int idx = CreativePotionPickerState.getHoveredCellIndex(mouseX, mouseY, this.width, this.height);
                if (idx >= 0) {
                    ItemStack chosen = CreativePotionPickerState.getVariant(idx);
                    if (!chosen.isEmpty()) {
                        this.menu.setCarried(chosen.copy());
                        if (this.minecraft != null) {
                            this.minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
                        }
                    }
                }
            }
            // Keep popup open and consume full click lifecycle so slots beneath never see it
            cir.setReturnValue(true);
        }
    }

    @Inject(method = "mouseDragged", at = @At("HEAD"), cancellable = true)
    private void aspectalchemy$handlePickerMouseDrag(double mouseX, double mouseY, int button, double dragX, double dragY, CallbackInfoReturnable<Boolean> cir) {
        if (this.aspectalchemy$consumedPickerClick) {
            cir.setReturnValue(true);
        }
    }

    @Inject(method = "mouseReleased", at = @At("HEAD"), cancellable = true)
    private void aspectalchemy$handlePickerMouseRelease(double mouseX, double mouseY, int button, CallbackInfoReturnable<Boolean> cir) {
        if (this.aspectalchemy$consumedPickerClick) {
            this.aspectalchemy$consumedPickerClick = false;
            cir.setReturnValue(true);
            return;
        }
        if (CreativePotionPickerState.isOpen() && CreativePotionPickerState.isInsidePopup(mouseX, mouseY, this.width, this.height)) {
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
    private void aspectalchemy$closePickerOnEscape(int keyCode, int scanCode, int modifiers, CallbackInfoReturnable<Boolean> cir) {
        if (keyCode == GLFW.GLFW_KEY_ESCAPE && CreativePotionPickerState.isOpen()) {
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
    private void aspectalchemy$closePickerOnResize(Minecraft minecraft, int width, int height, CallbackInfo ci) {
        this.aspectalchemy$consumedPickerClick = false;
        CreativePotionPickerState.close();
    }

    @Inject(method = "render", at = @At("RETURN"))
    private void aspectalchemy$renderPotionPicker(GuiGraphics graphics, int mouseX, int mouseY, float partialTick, CallbackInfo ci) {
        if (!CreativePotionPickerState.isOpen()) {
            return;
        }

        int px = CreativePotionPickerState.getPopupX(this.width);
        int py = CreativePotionPickerState.getPopupY(this.height);
        int w = CreativePotionPickerState.POPUP_WIDTH;
        int h = CreativePotionPickerState.POPUP_HEIGHT;
        int hovered = CreativePotionPickerState.getHoveredCellIndex(mouseX, mouseY, this.width, this.height);

        PoseStack pose = graphics.pose();
        pose.pushPose();
        // Draw above Creative slots, tabs, items, and carried cursor stack
        pose.translate(0.0F, 0.0F, 400.0F);

        // Vanilla-style beveled gray popup panel
        graphics.fill(px - 1, py - 1, px + w + 1, py + h + 1, 0xFF000000);
        graphics.fill(px, py, px + w, py + h, 0xFFC6C6C6);
        graphics.fill(px, py, px + w - 1, py + 1, 0xFFFFFFFF);
        graphics.fill(px, py, px + 1, py + h - 1, 0xFFFFFFFF);
        graphics.fill(px + 1, py + h - 1, px + w, py + h, 0xFF555555);
        graphics.fill(px + w - 1, py + 1, px + w, py + h, 0xFF555555);

        int cy = CreativePotionPickerState.getCellY(py);
        for (int i = 0; i < CreativePotionPickerState.VARIANT_COUNT; i++) {
            int cx = CreativePotionPickerState.getCellX(px, i);
            ItemStack variant = CreativePotionPickerState.getVariant(i);

            // Recessed slot frame
            graphics.fill(cx, cy, cx + 18, cy + 18, 0xFF8B8B8B);
            graphics.fill(cx, cy, cx + 17, cy + 1, 0xFF373737);
            graphics.fill(cx, cy, cx + 1, cy + 17, 0xFF373737);
            graphics.fill(cx + 1, cy + 17, cx + 18, cy + 18, 0xFFFFFFFF);
            graphics.fill(cx + 17, cy + 1, cx + 18, cy + 18, 0xFFFFFFFF);

            if (!variant.isEmpty()) {
                graphics.renderItem(variant, cx + 1, cy + 1);
            }

            if (i == hovered) {
                pose.pushPose();
                pose.translate(0.0F, 0.0F, 200.0F);
                graphics.fill(cx + 1, cy + 1, cx + 17, cy + 17, 0x80FFFFFF);
                pose.popPose();
            }

            // Compact corner sip badge ("1", "2", "3", "4")
            String badge = String.valueOf(CreativePotionPickerState.SIP_BADGES[i]);
            pose.pushPose();
            pose.translate(cx + 16.5F, cy + 12.0F, 250.0F);
            pose.scale(0.65F, 0.65F, 1.0F);
            graphics.drawString(this.font, badge, -this.font.width(badge), 0, 0xFFFFFFFF, true);
            pose.popPose();
        }

        pose.popPose();

        if (hovered >= 0) {
            ItemStack hoveredStack = CreativePotionPickerState.getVariant(hovered);
            if (!hoveredStack.isEmpty()) {
                pose.pushPose();
                pose.translate(0.0F, 0.0F, 300.0F);
                graphics.renderTooltip(this.font, hoveredStack, mouseX, mouseY);
                pose.popPose();
            }
        }
    }
}
