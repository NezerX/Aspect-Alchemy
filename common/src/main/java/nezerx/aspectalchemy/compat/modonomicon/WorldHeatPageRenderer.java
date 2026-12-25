package nezerx.aspectalchemy.compat.modonomicon;

import com.klikli_dev.modonomicon.client.gui.book.entry.BookEntryScreen;
import com.klikli_dev.modonomicon.client.render.page.BookPageRenderer;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import nezerx.aspectalchemy.alchemy.AlchemyConstants;

public class WorldHeatPageRenderer extends BookPageRenderer<WorldHeatPage> {
    private static final String KEY_REALM = "book.aspectalchemy.alchemists_guide.guide.intro.world_heat.realm";
    private static final String KEY_SOURCE = "book.aspectalchemy.alchemists_guide.guide.intro.world_heat.source";
    private static final String KEY_FOOTER = "book.aspectalchemy.alchemists_guide.guide.intro.world_heat.footer";

    private static final ItemStack NETHERRACK = new ItemStack(Items.NETHERRACK);
    private static final ItemStack WATER_BUCKET = new ItemStack(Items.WATER_BUCKET);
    private static final ItemStack LAVA_BUCKET = new ItemStack(Items.LAVA_BUCKET);
    private static final ItemStack CAULDRON = new ItemStack(Items.CAULDRON);

    public WorldHeatPageRenderer(WorldHeatPage page) {
        super(page);
    }

    @Override
    public void render(GuiGraphicsExtractor extractor, int mouseX, int mouseY, float partialTicks) {
        if (this.page.hasTitle()) {
            renderTitle(extractor, this.page.getTitle(), true, BookEntryScreen.PAGE_WIDTH / 2, 0);
        }
        GuidePageRenderUtils.drawDivider(extractor, 12, 12, BookEntryScreen.PAGE_WIDTH - 24);

        int ticks = this.parentScreen != null ? this.parentScreen.getTicksInBook() : 0;
        float yaw = 38.0f + (float) Math.sin(ticks * 0.05) * 6.0f;
        int cardX = 3;
        int cardW = BookEntryScreen.PAGE_WIDTH - 6;

        // 1. Scorching realm auto-boil card (y = 17..74)
        int c1Y = 17;
        int c1H = 57;
        GuidePageRenderUtils.drawCard(extractor, cardX, c1Y, cardW, c1H);
        GuidePageRenderUtils.drawScaledCenteredText(
                extractor, this.font, Component.translatable(KEY_REALM),
                BookEntryScreen.PAGE_WIDTH / 2, c1Y + 5, 0.72f, GuidePageRenderUtils.GOLD_LABEL_COLOR
        );

        int nX = 18;
        int nY = c1Y + 21;
        boolean hovN = GuidePageRenderUtils.isHovered(mouseX, mouseY, nX, nY, 20, 20);
        GuidePageRenderUtils.drawSlot(extractor, nX, nY, 20, hovN, false);
        GuidePageRenderUtils.drawScaledItem(extractor, NETHERRACK, nX, nY, 20, 0.95f);
        if (hovN) {
            this.parentScreen.setTooltipStack(NETHERRACK);
        }

        GuidePageRenderUtils.drawArrow(extractor, 44, nY + 8, GuidePageRenderUtils.INK_COLOR);

        int caulCX = 72;
        int caulCY = nY + 10;
        boolean hovC = GuidePageRenderUtils.isHovered(mouseX, mouseY, caulCX - 15, caulCY - 15, 30, 30);
        GuidePageRenderUtils.drawTintedCauldron3D(extractor, this.parentScreen, this.left, this.top, caulCX, caulCY, 30, 0xEC000000 | AlchemyConstants.DEFAULT_WATER_COLOR, yaw, -28.0f, false);
        if (hovC) {
            this.parentScreen.setTooltipStack(CAULDRON);
        }

        GuidePageRenderUtils.drawScaledCenteredText(
                extractor, this.font, Component.literal("1\u00D7"),
                99, nY + 6, 0.95f, 0xFFB84C14
        );

        // 2. Full clean cauldron source release card (y = 80..134)
        int c2Y = 80;
        int c2H = 54;
        GuidePageRenderUtils.drawCard(extractor, cardX, c2Y, cardW, c2H);
        GuidePageRenderUtils.drawScaledCenteredText(
                extractor, this.font, Component.translatable(KEY_SOURCE),
                BookEntryScreen.PAGE_WIDTH / 2, c2Y + 5, 0.72f, GuidePageRenderUtils.GOLD_LABEL_COLOR
        );

        int rowY = c2Y + 32;
        GuidePageRenderUtils.drawTintedCauldron3D(extractor, this.parentScreen, this.left, this.top, 22, rowY, 24, 0xEC000000 | AlchemyConstants.DEFAULT_WATER_COLOR, yaw, -28.0f, false);
        GuidePageRenderUtils.drawArrow(extractor, 37, rowY - 2, GuidePageRenderUtils.INK_COLOR);
        boolean hovW = GuidePageRenderUtils.isHovered(mouseX, mouseY, 47, rowY - 9, 18, 18);
        GuidePageRenderUtils.drawSlot(extractor, 47, rowY - 9, 18, hovW, false);
        GuidePageRenderUtils.drawScaledItem(extractor, WATER_BUCKET, 47, rowY - 9, 18, 0.85f);
        if (hovW) {
            this.parentScreen.setTooltipStack(WATER_BUCKET);
        }

        GuidePageRenderUtils.drawLavaCauldron3D(extractor, this.parentScreen, this.left, this.top, 78, rowY, 24);
        GuidePageRenderUtils.drawArrow(extractor, 92, rowY - 2, GuidePageRenderUtils.INK_COLOR);
        boolean hovL = GuidePageRenderUtils.isHovered(mouseX, mouseY, 101, rowY - 9, 18, 18);
        GuidePageRenderUtils.drawSlot(extractor, 101, rowY - 9, 18, hovL, false);
        GuidePageRenderUtils.drawScaledItem(extractor, LAVA_BUCKET, 101, rowY - 9, 18, 0.85f);
        if (hovL) {
            this.parentScreen.setTooltipStack(LAVA_BUCKET);
        }

        GuidePageRenderUtils.drawScaledCenteredText(
                extractor, this.font, Component.translatable(KEY_FOOTER),
                BookEntryScreen.PAGE_WIDTH / 2, 141, 0.72f, GuidePageRenderUtils.MUTED_INK_COLOR
        );
    }
}
