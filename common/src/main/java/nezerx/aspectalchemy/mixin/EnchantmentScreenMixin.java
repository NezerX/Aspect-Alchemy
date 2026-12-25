package nezerx.aspectalchemy.mixin;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.EnchantmentNames;
import net.minecraft.client.gui.screens.inventory.EnchantmentScreen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.Style;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.EnchantmentMenu;
import net.minecraft.world.item.enchantment.Enchantment;
import nezerx.aspectalchemy.client.ClientEnchantmentPreviewCache;
import nezerx.aspectalchemy.init.ModEffects;
import nezerx.aspectalchemy.network.EnchantmentPreviewPayload.SlotEnchantment;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.ArrayList;
import java.util.List;

@Mixin(EnchantmentScreen.class)
public abstract class EnchantmentScreenMixin extends AbstractContainerScreen<EnchantmentMenu> {

    @Unique
    private static final Style ASPECTALCHEMY$INSIGHT_STYLE = Style.EMPTY.withItalic(true).withColor(0x7AD7F0);
    @Unique
    private static final Style ASPECTALCHEMY$DEFAULT_FONT_STYLE = Style.EMPTY.withFont(Minecraft.DEFAULT_FONT);

    @Unique
    private int aspectalchemy$nextSlot = 0;

    protected EnchantmentScreenMixin(EnchantmentMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
    }

    @Inject(
            method = "renderBg",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/gui/screens/inventory/EnchantmentScreen;renderBook(Lnet/minecraft/client/gui/GuiGraphics;IIF)V"
            )
    )
    private void aspectalchemy$resetSlotCounter(GuiGraphics graphics, float partialTick, int mouseX, int mouseY, CallbackInfo ci) {
        this.aspectalchemy$nextSlot = 0;
    }

    @Redirect(
            method = "renderBg",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/gui/screens/inventory/EnchantmentNames;getRandomName(Lnet/minecraft/client/gui/Font;I)Lnet/minecraft/network/chat/FormattedText;"
            )
    )
    private FormattedText aspectalchemy$replaceWithInsightPreview(EnchantmentNames instance, Font font, int maxWidth) {
        int slot = this.aspectalchemy$nextSlot;
        while (slot < 3 && this.menu.costs[slot] == 0) {
            slot++;
        }
        this.aspectalchemy$nextSlot = slot + 1;

        if (!aspectalchemy$hasInsightPreview() || slot >= 3) {
            return instance.getRandomName(font, maxWidth);
        }

        List<SlotEnchantment> entries = ClientEnchantmentPreviewCache.getSlot(this.menu.containerId, slot);
        if (entries.isEmpty()) {
            return instance.getRandomName(font, maxWidth);
        }

        Component firstName = aspectalchemy$resolveEnchantmentName(entries.get(0));
        if (firstName == null) {
            return instance.getRandomName(font, maxWidth);
        }

        int extraCount = entries.size() - 1;
        String suffix = extraCount > 0 ? " (+" + extraCount + ")" : "";
        String label = firstName.getString();
        String combined = label + suffix;
        if (font.width(combined) > maxWidth) {
            int available = Math.max(0, maxWidth - font.width(suffix) - font.width("…"));
            String trimmed = font.plainSubstrByWidth(label, available);
            combined = trimmed + "…" + suffix;
        }
        return Component.literal(combined).withStyle(ASPECTALCHEMY$DEFAULT_FONT_STYLE);
    }

    @Redirect(
            method = "render",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/gui/GuiGraphics;renderComponentTooltip(Lnet/minecraft/client/gui/Font;Ljava/util/List;II)V"
            )
    )
    private void aspectalchemy$enhanceTooltipWithInsight(GuiGraphics graphics, Font font, List<Component> lines, int mouseX, int mouseY) {
        if (aspectalchemy$hasInsightPreview()) {
            int hoveredSlot = aspectalchemy$findHoveredSlot(mouseX, mouseY);
            if (hoveredSlot >= 0) {
                List<SlotEnchantment> entries = ClientEnchantmentPreviewCache.getSlot(this.menu.containerId, hoveredSlot);
                if (!entries.isEmpty()) {
                    List<Component> updated = new ArrayList<>(entries.size() + lines.size());
                    for (SlotEnchantment entry : entries) {
                        Component name = aspectalchemy$resolveEnchantmentName(entry);
                        if (name != null) {
                            updated.add(Component.literal("• ").withStyle(ChatFormatting.DARK_AQUA)
                                    .append(name.copy().withStyle(ASPECTALCHEMY$INSIGHT_STYLE)));
                        }
                    }

                    int sepIdx = lines.indexOf(CommonComponents.EMPTY);
                    if (sepIdx >= 0) {
                        for (int i = sepIdx; i < lines.size(); i++) {
                            updated.add(lines.get(i));
                        }
                    }
                    graphics.renderComponentTooltip(font, updated, mouseX, mouseY);
                    return;
                }
            }
        }
        graphics.renderComponentTooltip(font, lines, mouseX, mouseY);
    }

    @Unique
    private boolean aspectalchemy$hasInsightPreview() {
        return this.minecraft != null
                && this.minecraft.player != null
                && ModEffects.hasInsight(this.minecraft.player)
                && ClientEnchantmentPreviewCache.matches(this.menu.containerId);
    }

    @Unique
    private int aspectalchemy$findHoveredSlot(int mouseX, int mouseY) {
        for (int i = 0; i < 3; i++) {
            if (this.menu.costs[i] > 0 && this.isHovering(60, 14 + 19 * i, 108, 17, mouseX, mouseY)) {
                return i;
            }
        }
        return -1;
    }

    @Unique
    private static @Nullable Component aspectalchemy$resolveEnchantmentName(SlotEnchantment entry) {
        Enchantment enchantment = BuiltInRegistries.ENCHANTMENT.getOptional(entry.id()).orElse(null);
        if (enchantment == null) {
            return null;
        }
        return enchantment.getFullname(entry.level());
    }
}
