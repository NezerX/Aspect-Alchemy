package nezerx.aspectalchemy.compat.modonomicon;

import com.klikli_dev.modonomicon.client.gui.BookGuiManager;
import com.klikli_dev.modonomicon.client.gui.book.entry.BookEntryScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ItemStack;
import nezerx.aspectalchemy.AspectAlchemyMod;
import nezerx.aspectalchemy.client.ClientGuideState;

/**
 * Compact midnight-navy &amp; antique-gold header button switching directly between
 * {@code aspectalchemy:guide/list} (Ingredients) and {@code aspectalchemy:guide/effects} (Effects)
 * while preserving {@link ClientGuideState}'s active lectern/hand source.
 */
final class GuideCatalogToggleButton extends Button {
    static final ResourceLocation GUIDE_BOOK_ID =
            ResourceLocation.fromNamespaceAndPath(AspectAlchemyMod.MOD_ID, "alchemists_guide");
    static final ResourceLocation LIST_ENTRY_ID =
            ResourceLocation.fromNamespaceAndPath(AspectAlchemyMod.MOD_ID, "guide/list");
    static final ResourceLocation EFFECTS_ENTRY_ID =
            ResourceLocation.fromNamespaceAndPath(AspectAlchemyMod.MOD_ID, "guide/effects");

    static final int WIDTH = 18;
    static final int HEIGHT = 11;
    static final int HEADER_X = BookEntryScreen.PAGE_WIDTH - WIDTH - 2; // 104
    static final int HEADER_Y = -1;

    private static final int BG_IDLE = 0xFF1A2238;
    private static final int BG_HOVER = 0xFF283456;
    private static final int BORDER_IDLE = 0xFFD4A843;
    private static final int BORDER_HOVER = 0xFFFFD54A;
    private static final int ARROW_COLOR = 0xFFEEDBA2;

    private final ItemStack icon;

    GuideCatalogToggleButton(ItemStack icon, Component tooltip, ResourceLocation targetEntryId) {
        super(
                HEADER_X,
                HEADER_Y,
                WIDTH,
                HEIGHT,
                Component.empty(),
                btn -> switchToEntry(targetEntryId),
                DEFAULT_NARRATION
        );
        this.icon = icon.copy();
        this.setTooltip(Tooltip.create(tooltip));
    }

    private static void switchToEntry(ResourceLocation targetEntryId) {
        // Keep ClientGuideState's activeLecternPos / activeHand intact so the lectern bookmark updates cleanly.
        BookGuiManager.get().openEntry(GUIDE_BOOK_ID, targetEntryId, 0);
    }

    @Override
    protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        int x = this.getX();
        int y = this.getY();
        boolean hovered = this.isHoveredOrFocused();

        graphics.fill(x, y, x + this.width, y + this.height, hovered ? BG_HOVER : BG_IDLE);
        GuidePageRenderUtils.drawBorder(graphics, x, y, this.width, this.height, hovered ? BORDER_HOVER : BORDER_IDLE);

        // Tiny right arrow on the left half + scaled target icon on the right half
        GuidePageRenderUtils.drawArrow(graphics, x + 2, y + 3, ARROW_COLOR);
        GuidePageRenderUtils.drawScaledItem(graphics, this.icon, x + 9, y + 1, 9, 0.50f);
    }

    @Override
    public void playDownSound(net.minecraft.client.sounds.SoundManager soundManager) {
        Minecraft.getInstance().getSoundManager().play(
                SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F)
        );
    }
}
