package nezerx.aspectalchemy.compat.modonomicon;

import com.klikli_dev.modonomicon.client.gui.book.entry.BookEntryScreen;
import com.klikli_dev.modonomicon.client.render.page.BookPageRenderer;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;

public class HoppersPistonsPageRenderer extends BookPageRenderer<HoppersPistonsPage> {
    private static final String KEY_TOP = "book.aspectalchemy.alchemists_guide.guide.automation.hp.top";
    private static final String KEY_SIDE = "book.aspectalchemy.alchemists_guide.guide.automation.hp.side";
    private static final String KEY_BOTTOM = "book.aspectalchemy.alchemists_guide.guide.automation.hp.bottom";
    private static final String KEY_NOTE = "book.aspectalchemy.alchemists_guide.guide.automation.hp.note";

    private static final ItemStack HOPPER = new ItemStack(Items.HOPPER);
    private static final ItemStack BLAZE_POWDER = new ItemStack(Items.BLAZE_POWDER);
    private static final ItemStack POTION_BREW = PotionContents.createItemStack(Items.POTION, Potions.STRENGTH);
    private static final ItemStack POTION_CLEANSER = PotionContents.createItemStack(Items.POTION, Potions.WEAKNESS);
    private static final ItemStack POTION_DONE = PotionContents.createItemStack(Items.POTION, Potions.WATER);

    private static final int CARD_X = 4, CARD_W = BookEntryScreen.PAGE_WIDTH - 8, SLOT = 16;

    public HoppersPistonsPageRenderer(HoppersPistonsPage page) { super(page); }

    @Override
    public void render(GuiGraphicsExtractor extractor, int mouseX, int mouseY, float partialTicks) {
        if (this.page.hasTitle()) renderTitle(extractor, this.page.getTitle(), true, BookEntryScreen.PAGE_WIDTH / 2, 0);
        GuidePageRenderUtils.drawDivider(extractor, 12, 12, BookEntryScreen.PAGE_WIDTH - 24);

        GuidePageRenderUtils.drawCard(extractor, CARD_X, 19, CARD_W, 74);
        renderHopperRow(extractor, 25, HOPPER, POTION_BREW, KEY_TOP, mouseX, mouseY);
        renderHopperRow(extractor, 48, POTION_CLEANSER, BLAZE_POWDER, KEY_SIDE, mouseX, mouseY);
        renderHopperRow(extractor, 71, HOPPER, POTION_DONE, KEY_BOTTOM, mouseX, mouseY);

        GuidePageRenderUtils.drawCard(extractor, CARD_X, 100, CARD_W, 42);
        GuidePageRenderUtils.drawWrappedText(extractor, this.font, Component.translatable(KEY_NOTE),
                CARD_X + 6, 104, CARD_W - 12, 34, 0.70f, 8, 4, GuidePageRenderUtils.MUTED_INK_COLOR);
    }

    private void renderHopperRow(GuiGraphicsExtractor extractor, int y, ItemStack icon1, ItemStack icon2, String labelKey, int mouseX, int mouseY) {
        int x = CARD_X + 5;
        boolean h1 = GuidePageRenderUtils.isHovered(mouseX, mouseY, x, y, SLOT, SLOT);
        GuidePageRenderUtils.drawSlot(extractor, x, y, SLOT, h1, false);
        GuidePageRenderUtils.drawScaledItem(extractor, icon1, x, y, SLOT, 0.82f);
        if (h1) this.parentScreen.setTooltipStack(icon1);
        x += SLOT + 2;
        boolean h2 = GuidePageRenderUtils.isHovered(mouseX, mouseY, x, y, SLOT, SLOT);
        GuidePageRenderUtils.drawSlot(extractor, x, y, SLOT, h2, false);
        GuidePageRenderUtils.drawScaledItem(extractor, icon2, x, y, SLOT, 0.82f);
        if (h2) this.parentScreen.setTooltipStack(icon2);
        x += SLOT + 3;
        GuidePageRenderUtils.drawArrow(extractor, x, y + 6, GuidePageRenderUtils.INK_COLOR);
        x += 9;
        GuidePageRenderUtils.drawScaledText(extractor, this.font, Component.translatable(labelKey), x, y + 5, 0.62f, GuidePageRenderUtils.INK_COLOR);
    }
}
