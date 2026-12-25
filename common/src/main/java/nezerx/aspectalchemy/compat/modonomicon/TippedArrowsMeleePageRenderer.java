package nezerx.aspectalchemy.compat.modonomicon;

import com.klikli_dev.modonomicon.client.gui.book.entry.BookEntryScreen;
import com.klikli_dev.modonomicon.client.render.page.BookPageRenderer;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

public class TippedArrowsMeleePageRenderer extends BookPageRenderer<TippedArrowsMeleePage> {
    private static final String KEY_RULE = "book.aspectalchemy.alchemists_guide.guide.tipped_arrows.melee.rule";
    private static final String KEY_LOST = "book.aspectalchemy.alchemists_guide.guide.tipped_arrows.melee.lost";
    private static final String KEY_FOOTER = "book.aspectalchemy.alchemists_guide.guide.tipped_arrows.melee.footer";

    private static final ItemStack TIPPED_ARROW = new ItemStack(Items.TIPPED_ARROW);
    private static final ItemStack SWORD = new ItemStack(Items.IRON_SWORD);
    private static final ItemStack PLAIN_ARROW = new ItemStack(Items.ARROW);

    public TippedArrowsMeleePageRenderer(TippedArrowsMeleePage page) {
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

        // 1. Flow card (y = 18..82)
        int c1Y = 18;
        int c1H = 64;
        GuidePageRenderUtils.drawCard(extractor, cardX, c1Y, cardW, c1H);

        int aX = 12;
        int aY = c1Y + 22;
        boolean hovA = GuidePageRenderUtils.isHovered(mouseX, mouseY, aX, aY, 20, 20);
        GuidePageRenderUtils.drawSlot(extractor, aX, aY, 20, hovA, false);
        GuidePageRenderUtils.drawScaledItem(extractor, TIPPED_ARROW, aX, aY, 20, 0.95f);
        if (hovA) {
            this.parentScreen.setTooltipStack(TIPPED_ARROW);
        }

        GuidePageRenderUtils.drawArrow(extractor, 36, aY + 8, GuidePageRenderUtils.INK_COLOR);

        int sX = 46;
        int sY = aY;
        boolean hovS = GuidePageRenderUtils.isHovered(mouseX, mouseY, sX, sY, 20, 20);
        GuidePageRenderUtils.drawSlot(extractor, sX, sY, 20, hovS, false);
        GuidePageRenderUtils.drawScaledItem(extractor, SWORD, sX, sY, 20, 0.95f);
        if (hovS) {
            this.parentScreen.setTooltipStack(SWORD);
        }

        GuidePageRenderUtils.drawArrow(extractor, 70, aY + 8, GuidePageRenderUtils.INK_COLOR);

        // Split outcomes: 50% plain arrow / 50% consumed
        int outX = 81;
        int outTopY = c1Y + 10;
        boolean hovP = GuidePageRenderUtils.isHovered(mouseX, mouseY, outX, outTopY, 18, 18);
        GuidePageRenderUtils.drawSlot(extractor, outX, outTopY, 18, hovP, true);
        GuidePageRenderUtils.drawScaledItem(extractor, PLAIN_ARROW, outX, outTopY, 18, 0.85f);
        if (hovP) {
            this.parentScreen.setTooltipStack(PLAIN_ARROW);
        }
        GuidePageRenderUtils.drawScaledText(extractor, this.font, Component.literal("50%"), outX + 20, outTopY + 6, 0.68f, GuidePageRenderUtils.CHECK_COLOR);

        int outBotY = c1Y + 35;
        GuidePageRenderUtils.drawSlot(extractor, outX, outBotY, 18, false, false);
        GuidePageRenderUtils.drawCross(extractor, outX + 6, outBotY + 6, GuidePageRenderUtils.CROSS_COLOR);
        GuidePageRenderUtils.drawScaledText(extractor, this.font, Component.translatable(KEY_LOST), outX + 20, outBotY + 6, 0.64f, GuidePageRenderUtils.CROSS_COLOR);

        // 2. Concise rule card (y = 89..132)
        int c2Y = 89;
        int c2H = 43;
        GuidePageRenderUtils.drawCard(extractor, cardX, c2Y, cardW, c2H);
        var lines = this.font.split(Component.translatable(KEY_RULE), 146);
        int maxLines = Math.min(lines.size(), 4);
        int startY = c2Y + (c2H - maxLines * 8) / 2;
        for (int i = 0; i < maxLines; i++) {
            var line = lines.get(i);
            float lw = this.font.width(line) * 0.72f;
            var pose = extractor.pose();
            pose.pushMatrix();
            pose.translate(BookEntryScreen.PAGE_WIDTH / 2.0f - lw / 2.0f, startY + i * 8.0f);
            pose.scale(0.72f, 0.72f);
            extractor.text(this.font, line, 0, 0, GuidePageRenderUtils.INK_COLOR, false);
            pose.popMatrix();
        }

        GuidePageRenderUtils.drawScaledCenteredText(
                extractor, this.font, Component.translatable(KEY_FOOTER),
                BookEntryScreen.PAGE_WIDTH / 2, 141, 0.72f, GuidePageRenderUtils.MUTED_INK_COLOR
        );
    }
}
