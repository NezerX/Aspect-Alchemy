package nezerx.aspectalchemy.compat.modonomicon;

import com.klikli_dev.modonomicon.client.gui.book.entry.BookEntryScreen;
import com.klikli_dev.modonomicon.client.render.page.BookPageRenderer;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import nezerx.aspectalchemy.client.AspectAlchemyClient;
import nezerx.aspectalchemy.init.ModItems;

public class PlacedBottlesPageRenderer extends BookPageRenderer<PlacedBottlesPage> {
    private static final String KEY_PLACE = "book.aspectalchemy.alchemists_guide.guide.flask_craft.placed.place";
    private static final String KEY_PICKUP = "book.aspectalchemy.alchemists_guide.guide.flask_craft.placed.pickup";
    private static final String KEY_ENDURE = "book.aspectalchemy.alchemists_guide.guide.flask_craft.placed.endure";
    private static final String KEY_FOOTER = "book.aspectalchemy.alchemists_guide.guide.flask_craft.placed.footer";

    private static final ItemStack B_SMALL = new ItemStack(ModItems.GLASS_BOTTLE_SMALL.get());
    private static final ItemStack B_MED = new ItemStack(ModItems.POTION_MEDIUM.get());
    private static final ItemStack B_HONEY = new ItemStack(ModItems.HONEY_BOTTLE_LARGE.get());
    private static final ItemStack B_LAVA = new ItemStack(ModItems.LAVA_BOTTLE_LARGE.get());

    public PlacedBottlesPageRenderer(PlacedBottlesPage page) {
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

        // 1. 4-vessel cluster preview (y = 17..62)
        int c1Y = 17;
        int c1H = 45;
        GuidePageRenderUtils.drawCard(extractor, cardX, c1Y, cardW, c1H);

        ItemStack[] bottles = {B_SMALL, B_MED, B_HONEY, B_LAVA};
        int slot = 18;
        int step = 23;
        int startX = (BookEntryScreen.PAGE_WIDTH - ((bottles.length - 1) * step + slot)) / 2;
        for (int i = 0; i < bottles.length; i++) {
            int sx = startX + i * step;
            int sy = c1Y + (i % 2 == 0 ? 11 : 17);
            boolean hov = GuidePageRenderUtils.isHovered(mouseX, mouseY, sx, sy, slot, slot);
            GuidePageRenderUtils.drawSlot(extractor, sx, sy, slot, hov, i == 3);
            GuidePageRenderUtils.drawScaledItem(extractor, bottles[i], sx, sy, slot, 0.85f);
            if (hov) {
                this.parentScreen.setTooltipStack(bottles[i]);
            }
        }

        // 2. Concise keybind + rules card (y = 68..134)
        int c2Y = 68;
        int c2H = 66;
        GuidePageRenderUtils.drawCard(extractor, cardX, c2Y, cardW, c2H);

        Component keyName = AspectAlchemyClient.PLACE_BOTTLE_KEY.getTranslatedKeyMessage();
        Component placeLine = Component.translatable(KEY_PLACE, keyName);
        GuidePageRenderUtils.drawScaledCenteredText(
                extractor, this.font, placeLine,
                BookEntryScreen.PAGE_WIDTH / 2, c2Y + 8, 0.72f, GuidePageRenderUtils.GOLD_LABEL_COLOR
        );

        drawWrappedCentered(extractor, Component.translatable(KEY_PICKUP), c2Y + 25, 144, 0.70f);
        drawWrappedCentered(extractor, Component.translatable(KEY_ENDURE), c2Y + 46, 144, 0.70f);

        GuidePageRenderUtils.drawScaledCenteredText(
                extractor, this.font, Component.translatable(KEY_FOOTER),
                BookEntryScreen.PAGE_WIDTH / 2, 141, 0.72f, GuidePageRenderUtils.MUTED_INK_COLOR
        );
    }

    private void drawWrappedCentered(GuiGraphicsExtractor extractor, Component text, int y, int maxScaledWidth, float scale) {
        var lines = this.font.split(text, maxScaledWidth);
        int maxLines = Math.min(lines.size(), 2);
        for (int i = 0; i < maxLines; i++) {
            var line = lines.get(i);
            float lw = this.font.width(line) * scale;
            var pose = extractor.pose();
            pose.pushMatrix();
            pose.translate(BookEntryScreen.PAGE_WIDTH / 2.0f - lw / 2.0f, y + i * 8.0f);
            pose.scale(scale, scale);
            extractor.text(this.font, line, 0, 0, GuidePageRenderUtils.INK_COLOR, false);
            pose.popMatrix();
        }
    }
}
