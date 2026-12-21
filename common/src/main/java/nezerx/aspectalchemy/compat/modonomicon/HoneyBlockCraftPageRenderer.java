package nezerx.aspectalchemy.compat.modonomicon;

import com.klikli_dev.modonomicon.client.gui.book.entry.BookEntryScreen;
import com.klikli_dev.modonomicon.client.render.page.BookPageRenderer;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import nezerx.aspectalchemy.init.ModItems;
import org.joml.Matrix3x2fStack;

import java.util.List;

public class HoneyBlockCraftPageRenderer extends BookPageRenderer<HoneyBlockCraftPage> {
    private static final String KEY_NOTE = "book.aspectalchemy.alchemists_guide.guide.fluid_flasks.honey_block.note";
    private static final String KEY_FOOTER = "book.aspectalchemy.alchemists_guide.guide.fluid_flasks.honey_block.footer";
    private static final int CARD_X = 5, CARD_W = BookEntryScreen.PAGE_WIDTH - 10;
    private static final ItemStack HONEY_BLOCK = new ItemStack(Items.HONEY_BLOCK);

    private record HoneyCombo(ItemStack input, int inputCount, ItemStack returned, int returnedCount) {}

    private static List<HoneyCombo> cachedCombos;

    public HoneyBlockCraftPageRenderer(HoneyBlockCraftPage page) { super(page); }

    private static List<HoneyCombo> getCombos() {
        if (cachedCombos == null) {
            cachedCombos = List.of(
                    new HoneyCombo(new ItemStack(ModItems.HONEY_BOTTLE_LARGE.get()), 1, new ItemStack(ModItems.GLASS_BOTTLE_LARGE.get()), 1),
                    new HoneyCombo(new ItemStack(Items.HONEY_BOTTLE), 4, new ItemStack(Items.GLASS_BOTTLE), 4),
                    new HoneyCombo(new ItemStack(ModItems.HONEY_BOTTLE_SMALL.get()), 2, new ItemStack(ModItems.GLASS_BOTTLE_SMALL.get()), 2)
            );
        }
        return cachedCombos;
    }

    @Override
    public void render(GuiGraphicsExtractor extractor, int mouseX, int mouseY, float partialTicks) {
        if (this.page.hasTitle()) renderTitle(extractor, this.page.getTitle(), true, BookEntryScreen.PAGE_WIDTH / 2, 0);
        GuidePageRenderUtils.drawDivider(extractor, 12, 12, BookEntryScreen.PAGE_WIDTH - 24);

        List<HoneyCombo> combos = getCombos();
        int ticks = this.parentScreen != null ? this.parentScreen.getTicksInBook() : 0;
        HoneyCombo combo = combos.get((ticks / 32) % combos.size());

        int cardY = 18, cardH = 58;
        GuidePageRenderUtils.drawCard(extractor, CARD_X, cardY, CARD_W, cardH);

        int inSize = 20, outSize = 22, retSize = 18;
        int x = (BookEntryScreen.PAGE_WIDTH - (inSize + 4 + 7 + 4 + outSize + 4 + 7 + 4 + retSize)) / 2;
        int centerY = cardY + cardH / 2;

        int inY = centerY - inSize / 2;
        boolean hIn = GuidePageRenderUtils.isHovered(mouseX, mouseY, x, inY, inSize, inSize);
        GuidePageRenderUtils.drawSlot(extractor, x, inY, inSize, hIn, false);
        GuidePageRenderUtils.drawScaledItem(extractor, combo.input(), x, inY, inSize, 0.95f);
        if (combo.inputCount() > 1) drawCountBadge(extractor, x, inY, inSize, combo.inputCount());
        if (hIn) this.parentScreen.setTooltipStack(combo.input());
        x += inSize + 4;

        GuidePageRenderUtils.drawArrow(extractor, x, centerY - 2, GuidePageRenderUtils.INK_COLOR);
        x += 11;

        int outY = centerY - outSize / 2;
        boolean hOut = GuidePageRenderUtils.isHovered(mouseX, mouseY, x, outY, outSize, outSize);
        GuidePageRenderUtils.drawSlot(extractor, x, outY, outSize, hOut, true);
        GuidePageRenderUtils.drawScaledItem(extractor, HONEY_BLOCK, x, outY, outSize, 1.05f);
        if (hOut) this.parentScreen.setTooltipStack(HONEY_BLOCK);
        x += outSize + 4;

        GuidePageRenderUtils.drawArrow(extractor, x, centerY - 2, GuidePageRenderUtils.INK_COLOR);
        x += 11;

        int retY = centerY - retSize / 2;
        boolean hRet = GuidePageRenderUtils.isHovered(mouseX, mouseY, x, retY, retSize, retSize);
        GuidePageRenderUtils.drawSlot(extractor, x, retY, retSize, hRet, false);
        GuidePageRenderUtils.drawScaledItem(extractor, combo.returned(), x, retY, retSize, 0.88f);
        if (combo.returnedCount() > 1) drawCountBadge(extractor, x, retY, retSize, combo.returnedCount());
        if (hRet) this.parentScreen.setTooltipStack(combo.returned());

        GuidePageRenderUtils.drawCard(extractor, CARD_X, 84, CARD_W, 44);
        GuidePageRenderUtils.drawWrappedText(extractor, this.font, Component.translatable(KEY_NOTE),
                CARD_X + 6, 88, CARD_W - 12, 36, 0.72f, 8, 4, GuidePageRenderUtils.INK_COLOR);

        GuidePageRenderUtils.drawScaledCenteredText(extractor, this.font, Component.translatable(KEY_FOOTER),
                BookEntryScreen.PAGE_WIDTH / 2, 140, 0.72f, GuidePageRenderUtils.MUTED_INK_COLOR);
    }

    private void drawCountBadge(GuiGraphicsExtractor extractor, int slotX, int slotY, int slotSize, int count) {
        String text = String.valueOf(count);
        int badgeW = Math.max(6, this.font.width(text) - 1);
        int bgX = slotX + slotSize - badgeW - 1, bgY = slotY + slotSize - 7;
        extractor.fill(bgX, bgY, slotX + slotSize - 1, slotY + slotSize - 1, 0xCC1E160E);
        Matrix3x2fStack pose = extractor.pose();
        pose.pushMatrix();
        pose.translate(bgX + 1.0f, bgY + 0.8f);
        pose.scale(0.68f, 0.68f);
        extractor.text(this.font, text, 0, 0, 0xFFFFD54A, false);
        pose.popMatrix();
    }
}
