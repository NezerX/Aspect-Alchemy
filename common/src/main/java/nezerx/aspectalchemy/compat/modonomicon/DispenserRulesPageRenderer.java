package nezerx.aspectalchemy.compat.modonomicon;

import com.klikli_dev.modonomicon.client.gui.book.entry.BookEntryScreen;
import com.klikli_dev.modonomicon.client.render.page.BookPageRenderer;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;

public class DispenserRulesPageRenderer extends BookPageRenderer<DispenserRulesPage> {
    private static final String KEY_REAGENTS = "book.aspectalchemy.alchemists_guide.guide.automation.dispensers.reagents";
    private static final String KEY_BUCKETS = "book.aspectalchemy.alchemists_guide.guide.automation.dispensers.buckets";
    private static final String KEY_DYE = "book.aspectalchemy.alchemists_guide.guide.automation.dispensers.dye";
    private static final String KEY_BOTTLE = "book.aspectalchemy.alchemists_guide.guide.automation.dispensers.bottle";
    private static final String KEY_FOOTER = "book.aspectalchemy.alchemists_guide.guide.automation.dispensers.footer";

    private static final ItemStack SUGAR = new ItemStack(Items.SUGAR);
    private static final ItemStack WATER_BUCKET = new ItemStack(Items.WATER_BUCKET);
    private static final ItemStack EMPTY_BUCKET = new ItemStack(Items.BUCKET);
    private static final ItemStack CYAN_DYE = new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.withDefaultNamespace("cyan_dye")));
    private static final ItemStack GLASS_BOTTLE = new ItemStack(Items.GLASS_BOTTLE);
    private static final ItemStack POTION = PotionContents.createItemStack(Items.POTION, Potions.SWIFTNESS);
    private static final ItemStack COMPARATOR = new ItemStack(Items.COMPARATOR);
    private static final ItemStack CAULDRON = new ItemStack(Items.CAULDRON);

    private static final int CARD_X = 5, CARD_W = BookEntryScreen.PAGE_WIDTH - 10, CARD_H = 29, SLOT = 15;

    public DispenserRulesPageRenderer(DispenserRulesPage page) { super(page); }

    @Override
    public void render(GuiGraphicsExtractor extractor, int mouseX, int mouseY, float partialTicks) {
        if (this.page.hasTitle()) renderTitle(extractor, this.page.getTitle(), true, BookEntryScreen.PAGE_WIDTH / 2, 0);
        GuidePageRenderUtils.drawDivider(extractor, 12, 12, BookEntryScreen.PAGE_WIDTH - 24);

        int ticks = this.parentScreen != null ? this.parentScreen.getTicksInBook() : 0;
        ItemStack bucketIcon = ((ticks / 28) % 2 == 0) ? WATER_BUCKET : EMPTY_BUCKET;

        renderCauldronCard(extractor, 16, KEY_REAGENTS, SUGAR, 0xEBD97834, false, mouseX, mouseY);
        renderCauldronCard(extractor, 47, KEY_BUCKETS, bucketIcon, 0xEB3F76E4, true, mouseX, mouseY);
        renderCauldronCard(extractor, 78, KEY_DYE, CYAN_DYE, 0xEB169C9C, false, mouseX, mouseY);
        renderBottleCard(extractor, 109, mouseX, mouseY);

        GuidePageRenderUtils.drawScaledCenteredText(extractor, this.font, Component.translatable(KEY_FOOTER),
                BookEntryScreen.PAGE_WIDTH / 2, 142, 0.68f, GuidePageRenderUtils.MUTED_INK_COLOR);
    }

    private void renderCauldronCard(GuiGraphicsExtractor extractor, int cardY, String labelKey, ItemStack item, int cauldronArgb, boolean doubleArrow, int mouseX, int mouseY) {
        GuidePageRenderUtils.drawCard(extractor, CARD_X, cardY, CARD_W, CARD_H);
        GuidePageRenderUtils.drawScaledText(extractor, this.font, Component.translatable(labelKey), CARD_X + 5, cardY + 3, 0.64f, GuidePageRenderUtils.GOLD_LABEL_COLOR);

        int arrowW = doubleArrow ? 9 : 7;
        int x = (BookEntryScreen.PAGE_WIDTH - (SLOT * 2 + arrowW + 6)) / 2, y = cardY + 11;
        boolean h1 = GuidePageRenderUtils.isHovered(mouseX, mouseY, x, y, SLOT, SLOT);
        GuidePageRenderUtils.drawSlot(extractor, x, y, SLOT, h1, false);
        GuidePageRenderUtils.drawScaledItem(extractor, item, x, y, SLOT, 0.80f);
        if (h1) this.parentScreen.setTooltipStack(item);
        x += SLOT + 3;
        if (doubleArrow) GuidePageRenderUtils.drawDoubleArrow(extractor, x, y + 5, GuidePageRenderUtils.INK_COLOR);
        else GuidePageRenderUtils.drawArrow(extractor, x, y + 5, GuidePageRenderUtils.INK_COLOR);
        x += arrowW + 3;
        boolean h2 = GuidePageRenderUtils.isHovered(mouseX, mouseY, x, y, SLOT, SLOT);
        GuidePageRenderUtils.drawSlot(extractor, x, y, SLOT, h2, true);
        GuidePageRenderUtils.drawTintedCauldron3D(extractor, this.parentScreen, this.left, this.top, x + SLOT / 2, y + SLOT / 2, SLOT, cauldronArgb, 40.0f, -28.0f, false);
        if (h2) this.parentScreen.setTooltipStack(CAULDRON);
    }

    private void renderBottleCard(GuiGraphicsExtractor extractor, int cardY, int mouseX, int mouseY) {
        GuidePageRenderUtils.drawCard(extractor, CARD_X, cardY, CARD_W, CARD_H);
        GuidePageRenderUtils.drawScaledText(extractor, this.font, Component.translatable(KEY_BOTTLE), CARD_X + 5, cardY + 3, 0.61f, GuidePageRenderUtils.GOLD_LABEL_COLOR);

        int x = (BookEntryScreen.PAGE_WIDTH - (SLOT * 3 + 24)) / 2, y = cardY + 11;
        boolean h1 = GuidePageRenderUtils.isHovered(mouseX, mouseY, x, y, SLOT, SLOT);
        GuidePageRenderUtils.drawSlot(extractor, x, y, SLOT, h1, false);
        GuidePageRenderUtils.drawScaledItem(extractor, GLASS_BOTTLE, x, y, SLOT, 0.80f);
        if (h1) this.parentScreen.setTooltipStack(GLASS_BOTTLE);
        x += SLOT + 3;
        GuidePageRenderUtils.drawArrow(extractor, x, y + 5, GuidePageRenderUtils.INK_COLOR);
        x += 10;
        boolean h2 = GuidePageRenderUtils.isHovered(mouseX, mouseY, x, y, SLOT, SLOT);
        GuidePageRenderUtils.drawSlot(extractor, x, y, SLOT, h2, true);
        GuidePageRenderUtils.drawScaledItem(extractor, POTION, x, y, SLOT, 0.80f);
        if (h2) this.parentScreen.setTooltipStack(POTION);
        x += SLOT + 3;
        GuidePageRenderUtils.drawPlus(extractor, x, y + 5, GuidePageRenderUtils.INK_COLOR);
        x += 8;
        boolean h3 = GuidePageRenderUtils.isHovered(mouseX, mouseY, x, y, SLOT, SLOT);
        GuidePageRenderUtils.drawSlot(extractor, x, y, SLOT, h3, false);
        GuidePageRenderUtils.drawScaledItem(extractor, COMPARATOR, x, y, SLOT, 0.80f);
        if (h3) this.parentScreen.setTooltipStack(COMPARATOR);
    }
}
