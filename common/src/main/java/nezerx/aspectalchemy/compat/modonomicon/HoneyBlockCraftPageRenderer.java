package nezerx.aspectalchemy.compat.modonomicon;

import com.klikli_dev.modonomicon.client.gui.book.entry.BookEntryScreen;
import com.klikli_dev.modonomicon.client.render.page.BookPageRenderer;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import nezerx.aspectalchemy.init.ModItems;

import java.util.List;

/**
 * Client-side renderer for {@link HoneyBlockCraftPage}.
 * Cycles real verified 4-measure honey combinations into a honey block with matching empty glass returned.
 */
public class HoneyBlockCraftPageRenderer extends BookPageRenderer<HoneyBlockCraftPage> {
    private static final String KEY_NOTE = "book.aspectalchemy.alchemists_guide.guide.fluid_flasks.honey_block.note";
    private static final String KEY_FOOTER = "book.aspectalchemy.alchemists_guide.guide.fluid_flasks.honey_block.footer";

    private static final int CARD_X = 5;
    private static final int CARD_W = BookEntryScreen.PAGE_WIDTH - 10;

    private static final ItemStack HONEY_BLOCK = new ItemStack(Items.HONEY_BLOCK);

    private record HoneyCombo(ItemStack input, int inputCount, ItemStack returned, int returnedCount) {}

    public HoneyBlockCraftPageRenderer(HoneyBlockCraftPage page) {
        super(page);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTicks) {
        if (this.page.hasTitle()) {
            renderTitle(graphics, this.page.getTitle(), true, BookEntryScreen.PAGE_WIDTH / 2, 0);
        }
        GuidePageRenderUtils.drawDivider(graphics, 12, 12, BookEntryScreen.PAGE_WIDTH - 24);

        List<HoneyCombo> combos = List.of(
                new HoneyCombo(new ItemStack(ModItems.HONEY_BOTTLE_LARGE.get()), 1, new ItemStack(ModItems.GLASS_BOTTLE_LARGE.get()), 1),
                new HoneyCombo(new ItemStack(Items.HONEY_BOTTLE), 4, new ItemStack(Items.GLASS_BOTTLE), 4),
                new HoneyCombo(new ItemStack(ModItems.HONEY_BOTTLE_SMALL.get()), 2, new ItemStack(ModItems.GLASS_BOTTLE_SMALL.get()), 2)
        );

        int ticks = this.parentScreen != null ? this.parentScreen.getTicksInBook() : 0;
        HoneyCombo combo = combos.get((ticks / 32) % combos.size());

        // 1. Main visual craft flow card (y = 18..76)
        int cardY = 18;
        int cardH = 58;
        GuidePageRenderUtils.drawCard(graphics, CARD_X, cardY, CARD_W, cardH);

        int inSize = 20;
        int outSize = 22;
        int retSize = 18;
        int totalRowW = inSize + 4 + 7 + 4 + outSize + 4 + 7 + 4 + retSize; // 90
        int x = (BookEntryScreen.PAGE_WIDTH - totalRowW) / 2;
        int centerY = cardY + cardH / 2;

        int inY = centerY - inSize / 2;
        boolean hIn = GuidePageRenderUtils.isHovered(mouseX, mouseY, x, inY, inSize, inSize);
        GuidePageRenderUtils.drawSlot(graphics, x, inY, inSize, hIn, false);
        GuidePageRenderUtils.drawScaledItem(graphics, combo.input(), x, inY, inSize, 0.95f);
        if (combo.inputCount() > 1) {
            drawCountBadge(graphics, x, inY, inSize, combo.inputCount());
        }
        if (hIn) this.parentScreen.setTooltipStack(combo.input());
        x += inSize + 4;

        GuidePageRenderUtils.drawArrow(graphics, x, centerY - 2, GuidePageRenderUtils.INK_COLOR);
        x += 7 + 4;

        int outY = centerY - outSize / 2;
        boolean hOut = GuidePageRenderUtils.isHovered(mouseX, mouseY, x, outY, outSize, outSize);
        GuidePageRenderUtils.drawSlot(graphics, x, outY, outSize, hOut, true);
        GuidePageRenderUtils.drawScaledItem(graphics, HONEY_BLOCK, x, outY, outSize, 1.05f);
        if (hOut) this.parentScreen.setTooltipStack(HONEY_BLOCK);
        x += outSize + 4;

        GuidePageRenderUtils.drawArrow(graphics, x, centerY - 2, GuidePageRenderUtils.INK_COLOR);
        x += 7 + 4;

        int retY = centerY - retSize / 2;
        boolean hRet = GuidePageRenderUtils.isHovered(mouseX, mouseY, x, retY, retSize, retSize);
        GuidePageRenderUtils.drawSlot(graphics, x, retY, retSize, hRet, false);
        GuidePageRenderUtils.drawScaledItem(graphics, combo.returned(), x, retY, retSize, 0.88f);
        if (combo.returnedCount() > 1) {
            drawCountBadge(graphics, x, retY, retSize, combo.returnedCount());
        }
        if (hRet) this.parentScreen.setTooltipStack(combo.returned());

        // 2. Clean wrapped note card (y = 84..128)
        renderNoteCard(graphics, 84, 44);

        // 3. Footer (y = 140)
        GuidePageRenderUtils.drawScaledCenteredText(
                graphics, this.font, Component.translatable(KEY_FOOTER),
                BookEntryScreen.PAGE_WIDTH / 2, 140, 0.72f, GuidePageRenderUtils.MUTED_INK_COLOR
        );
    }

    private void renderNoteCard(GuiGraphics graphics, int cardY, int cardH) {
        GuidePageRenderUtils.drawCard(graphics, CARD_X, cardY, CARD_W, cardH);

        float scale = 0.72f;
        int innerW = CARD_W - 12;
        int wrapW = Math.round(innerW / scale);
        List<FormattedCharSequence> lines = this.font.split(Component.translatable(KEY_NOTE), wrapW);
        int lineStep = 8;
        int visibleLines = Math.min(lines.size(), 4);
        int startY = cardY + Math.max(5, (cardH - visibleLines * lineStep) / 2);

        for (int i = 0; i < visibleLines; i++) {
            PoseStack pose = graphics.pose();
            pose.pushPose();
            pose.translate(CARD_X + 6.0f, startY + i * lineStep, 0.0f);
            pose.scale(scale, scale, 1.0f);
            graphics.drawString(this.font, lines.get(i), 0, 0, GuidePageRenderUtils.INK_COLOR, false);
            pose.popPose();
        }
    }

    private void drawCountBadge(GuiGraphics graphics, int slotX, int slotY, int slotSize, int count) {
        String text = String.valueOf(count);
        int badgeW = Math.max(6, this.font.width(text) - 1);
        int bgX = slotX + slotSize - badgeW - 1;
        int bgY = slotY + slotSize - 7;
        PoseStack pose = graphics.pose();
        pose.pushPose();
        pose.translate(0.0f, 0.0f, 300.0f);
        graphics.fill(bgX, bgY, slotX + slotSize - 1, slotY + slotSize - 1, 0xCC1E160E);
        pose.translate(bgX + 1.0f, bgY + 0.8f, 1.0f);
        pose.scale(0.68f, 0.68f, 1.0f);
        graphics.drawString(this.font, text, 0, 0, 0xFFFFD54A, false);
        pose.popPose();
    }
}
