package nezerx.aspectalchemy.compat.modonomicon;

import com.klikli_dev.modonomicon.client.gui.book.entry.BookEntryScreen;
import com.klikli_dev.modonomicon.client.render.page.BookPageRenderer;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

public class BattleOilRulesPageRenderer extends BookPageRenderer<BattleOilRulesPage> {
    private static final String KEY_DURATION = "book.aspectalchemy.alchemists_guide.guide.battle_oil.rules.duration";
    private static final String KEY_WEAR = "book.aspectalchemy.alchemists_guide.guide.battle_oil.rules.wear";
    private static final String KEY_BAR = "book.aspectalchemy.alchemists_guide.guide.battle_oil.rules.bar";
    private static final String KEY_ELONG = "book.aspectalchemy.alchemists_guide.guide.battle_oil.rules.elongation";
    private static final String KEY_FOOTER = "book.aspectalchemy.alchemists_guide.guide.battle_oil.rules.footer";

    private static final ItemStack CLOCK_STACK = new ItemStack(Items.CLOCK);
    private static final ItemStack SWORD_STACK = new ItemStack(Items.IRON_SWORD);
    private static final ItemStack BOOK_STACK = new ItemStack(Items.ENCHANTED_BOOK);
    private static final int OIL_COLOR = 0xFF56C2A8;

    public BattleOilRulesPageRenderer(BattleOilRulesPage page) {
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

        drawItemRow(extractor, mouseX, mouseY, cardX, y0, cardW, rowH, CLOCK_STACK, KEY_DURATION);
        drawItemRow(extractor, mouseX, mouseY, cardX, y0 + (rowH + gap), cardW, rowH, SWORD_STACK, KEY_WEAR);

        // Row 3: mock coating bar above durability
        int y2 = y0 + (rowH + gap) * 2;
        GuidePageRenderUtils.drawCard(extractor, cardX, y2, cardW, rowH);
        int barX = cardX + 6;
        int barY = y2 + 9;
        extractor.fill(barX, barY, barX + 16, barY + 3, 0xFF000000);
        extractor.fill(barX, barY, barX + 12, barY + 2, OIL_COLOR);
        extractor.fill(barX, barY + 5, barX + 16, barY + 7, 0xFF000000);
        extractor.fill(barX, barY + 5, barX + 13, barY + 6, 0xFF42E042);
        drawWrappedText(extractor, Component.translatable(KEY_BAR), cardX + 27, y2 + 6, 0.70f, 122);

        drawItemRow(extractor, mouseX, mouseY, cardX, y0 + (rowH + gap) * 3, cardW, rowH, BOOK_STACK, KEY_ELONG);

        GuidePageRenderUtils.drawScaledCenteredText(
                extractor, this.font, Component.translatable(KEY_FOOTER),
                BookEntryScreen.PAGE_WIDTH / 2, 141, 0.72f, GuidePageRenderUtils.MUTED_INK_COLOR
        );
    }

    private void drawItemRow(GuiGraphicsExtractor extractor, int mouseX, int mouseY, int x, int y, int w, int h, ItemStack icon, String key) {
        GuidePageRenderUtils.drawCard(extractor, x, y, w, h);
        int sx = x + 4;
        int sy = y + (h - 18) / 2;
        boolean hov = GuidePageRenderUtils.isHovered(mouseX, mouseY, sx, sy, 18, 18);
        GuidePageRenderUtils.drawSlot(extractor, sx, sy, 18, hov, false);
        GuidePageRenderUtils.drawScaledItem(extractor, icon, sx, sy, 18, 0.85f);
        if (hov) {
            this.parentScreen.setTooltipStack(icon);
        }
        drawWrappedText(extractor, Component.translatable(key), x + 27, y + 6, 0.70f, 122);
    }

    private void drawWrappedText(GuiGraphicsExtractor extractor, Component text, int x, int y, float scale, int maxScaledWidth) {
        var lines = this.font.split(text, maxScaledWidth);
        int maxLines = Math.min(lines.size(), 2);
        int startY = maxLines == 1 ? y + 4 : y;
        for (int i = 0; i < maxLines; i++) {
            var pose = extractor.pose();
            pose.pushMatrix();
            pose.translate(x, startY + i * 7.5f);
            pose.scale(scale, scale);
            extractor.text(this.font, lines.get(i), 0, 0, GuidePageRenderUtils.INK_COLOR, false);
            pose.popMatrix();
        }
    }
}
