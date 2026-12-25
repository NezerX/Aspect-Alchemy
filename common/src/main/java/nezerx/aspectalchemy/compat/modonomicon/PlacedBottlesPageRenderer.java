package nezerx.aspectalchemy.compat.modonomicon;

import com.klikli_dev.modonomicon.client.gui.book.BookContentScreen;
import com.klikli_dev.modonomicon.client.render.page.BookPageRenderer;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import nezerx.aspectalchemy.client.AspectAlchemyClient;
import nezerx.aspectalchemy.init.ModItems;

public class PlacedBottlesPageRenderer extends BookPageRenderer<SimpleTitledPage> {
    private static final String KEY_PLACE = "book.aspectalchemy.alchemists_guide.guide.flask_craft.placed.place";
    private static final String KEY_PICKUP = "book.aspectalchemy.alchemists_guide.guide.flask_craft.placed.pickup";
    private static final String KEY_ENDURE = "book.aspectalchemy.alchemists_guide.guide.flask_craft.placed.endure";
    private static final String KEY_FOOTER = "book.aspectalchemy.alchemists_guide.guide.flask_craft.placed.footer";

    private static final ItemStack B_SMALL = new ItemStack(ModItems.GLASS_BOTTLE_SMALL.get());
    private static final ItemStack B_MED = new ItemStack(ModItems.POTION_MEDIUM.get());
    private static final ItemStack B_HONEY = new ItemStack(ModItems.HONEY_BOTTLE_LARGE.get());
    private static final ItemStack B_LAVA = new ItemStack(ModItems.LAVA_BOTTLE_LARGE.get());

    public PlacedBottlesPageRenderer(SimpleTitledPage page) {
        super(page);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTicks) {
        if (this.page.hasTitle()) {
            renderTitle(graphics, this.page.getTitle(), true, BookContentScreen.PAGE_WIDTH / 2, 0);
        }
        GuidePageRenderUtils.drawDivider(graphics, 12, 12, BookContentScreen.PAGE_WIDTH - 24);

        int cardX = 3;
        int cardW = BookContentScreen.PAGE_WIDTH - 6;

        int c1Y = 17;
        int c1H = 62;
        GuidePageRenderUtils.drawCard(graphics, cardX, c1Y, cardW, c1H);

        int cx = BookContentScreen.PAGE_WIDTH / 2;
        int cy = c1Y + 26;
        GuidePageRenderUtils.drawCard(graphics, cx - 22, cy - 16, 44, 30);
        GuidePageRenderUtils.drawScaledItem(graphics, B_SMALL, cx - 18, cy - 13, 14, 0.72f);
        GuidePageRenderUtils.drawScaledItem(graphics, B_MED, cx + 2, cy - 12, 14, 0.72f);
        GuidePageRenderUtils.drawScaledItem(graphics, B_HONEY, cx - 14, cy - 2, 14, 0.72f);
        GuidePageRenderUtils.drawScaledItem(graphics, B_LAVA, cx + 5, cy - 1, 14, 0.72f);

        Component keyName = AspectAlchemyClient.PLACE_BOTTLE_KEY.getTranslatedKeyMessage();
        Component placeHint = Component.translatable(KEY_PLACE, keyName);
        GuidePageRenderUtils.drawScaledCenteredText(
                graphics, this.font, placeHint,
                BookContentScreen.PAGE_WIDTH / 2, c1Y + 46, 0.70f, GuidePageRenderUtils.GOLD_LABEL_COLOR
        );

        int c2Y = 85;
        int c2H = 49;
        GuidePageRenderUtils.drawCard(graphics, cardX, c2Y, cardW, c2H);
        drawCenteredWrapped(graphics, Component.translatable(KEY_PICKUP), c2Y + 8, 0.70f, 152, GuidePageRenderUtils.INK_COLOR);
        GuidePageRenderUtils.drawDivider(graphics, cardX + 10, c2Y + 24, cardW - 20);
        drawCenteredWrapped(graphics, Component.translatable(KEY_ENDURE), c2Y + 30, 0.66f, 158, GuidePageRenderUtils.MUTED_INK_COLOR);

        GuidePageRenderUtils.drawScaledCenteredText(
                graphics, this.font, Component.translatable(KEY_FOOTER),
                BookContentScreen.PAGE_WIDTH / 2, 141, 0.72f, GuidePageRenderUtils.MUTED_INK_COLOR
        );
    }

    private void drawCenteredWrapped(GuiGraphics graphics, Component text, int y, float scale, int maxScaledWidth, int color) {
        var lines = this.font.split(text, maxScaledWidth);
        int maxLines = Math.min(lines.size(), 2);
        for (int i = 0; i < maxLines; i++) {
            var line = lines.get(i);
            float lw = this.font.width(line) * scale;
            var pose = graphics.pose();
            pose.pushPose();
            pose.translate(BookContentScreen.PAGE_WIDTH / 2.0f - lw / 2.0f, y + i * 7.5f, 0.0f);
            pose.scale(scale, scale, 1.0f);
            graphics.drawString(this.font, line, 0, 0, color, false);
            pose.popPose();
        }
    }
}
