package nezerx.aspectalchemy.compat.modonomicon;

import com.klikli_dev.modonomicon.client.gui.book.entry.BookEntryScreen;
import com.klikli_dev.modonomicon.client.render.page.BookPageRenderer;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

public class BottleEnchantsPageRenderer extends BookPageRenderer<BottleEnchantsPage> {
    private static final String KEY_CAP = "book.aspectalchemy.alchemists_guide.guide.flask_craft.enchants.capacity";
    private static final String KEY_ELONG = "book.aspectalchemy.alchemists_guide.guide.flask_craft.enchants.elongation";
    private static final String KEY_FRUG = "book.aspectalchemy.alchemists_guide.guide.flask_craft.enchants.frugality";
    private static final String KEY_QUICK = "book.aspectalchemy.alchemists_guide.guide.flask_craft.enchants.quick_sip";
    private static final String KEY_FOOTER = "book.aspectalchemy.alchemists_guide.guide.flask_craft.enchants.footer";

    private static final ItemStack BOOK_STACK = new ItemStack(Items.ENCHANTED_BOOK);

    private record EnchantRow(String nameKey, String maxNumeral, String descKey) {}

    private static final EnchantRow[] ROWS = {
            new EnchantRow("enchantment.aspectalchemy.capacity", "I\u2013III", KEY_CAP),
            new EnchantRow("enchantment.aspectalchemy.elongation", "I\u2013III", KEY_ELONG),
            new EnchantRow("enchantment.aspectalchemy.frugality", "I\u2013II", KEY_FRUG),
            new EnchantRow("enchantment.aspectalchemy.quick_sip", "I\u2013II", KEY_QUICK)
    };

    public BottleEnchantsPageRenderer(BottleEnchantsPage page) {
        super(page);
    }

    @Override
    public void render(GuiGraphicsExtractor extractor, int mouseX, int mouseY, float partialTicks) {
        if (this.page.hasTitle()) {
            renderTitle(extractor, this.page.getTitle(), true, BookEntryScreen.PAGE_WIDTH / 2, 0);
        }
        GuidePageRenderUtils.drawDivider(extractor, 12, 12, BookEntryScreen.PAGE_WIDTH - 24);

        int cardX = 3;
        int cardW = BookEntryScreen.PAGE_WIDTH - 6;
        int rowH = 26;
        int gap = 3;
        int y0 = 18;

        for (int i = 0; i < ROWS.length; i++) {
            EnchantRow row = ROWS[i];
            int y = y0 + i * (rowH + gap);
            GuidePageRenderUtils.drawCard(extractor, cardX, y, cardW, rowH);

            int sx = cardX + 4;
            int sy = y + (rowH - 18) / 2;
            boolean hov = GuidePageRenderUtils.isHovered(mouseX, mouseY, sx, sy, 18, 18);
            GuidePageRenderUtils.drawSlot(extractor, sx, sy, 18, hov, i == 2);
            GuidePageRenderUtils.drawScaledItem(extractor, BOOK_STACK, sx, sy, 18, 0.85f);
            if (hov) {
                this.parentScreen.setTooltipStack(BOOK_STACK);
            }

            Component title = Component.translatable(row.nameKey()).append(" " + row.maxNumeral());
            GuidePageRenderUtils.drawScaledText(extractor, this.font, title, cardX + 26, y + 4, 0.72f, GuidePageRenderUtils.GOLD_LABEL_COLOR);
            GuidePageRenderUtils.drawScaledText(extractor, this.font, Component.translatable(row.descKey()), cardX + 26, y + 14, 0.65f, GuidePageRenderUtils.INK_COLOR);
        }

        GuidePageRenderUtils.drawScaledCenteredText(
                extractor, this.font, Component.translatable(KEY_FOOTER),
                BookEntryScreen.PAGE_WIDTH / 2, 141, 0.70f, GuidePageRenderUtils.MUTED_INK_COLOR
        );
    }
}
