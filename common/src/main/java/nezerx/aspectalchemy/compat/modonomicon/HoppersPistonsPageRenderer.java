package nezerx.aspectalchemy.compat.modonomicon;

import com.klikli_dev.modonomicon.client.gui.book.BookContentScreen;
import com.klikli_dev.modonomicon.client.render.page.BookPageRenderer;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionUtils;
import net.minecraft.world.item.alchemy.Potions;

import java.util.List;

/**
 * Client-side renderer for {@link HoppersPistonsPage}.
 * Displays a spacious Neutralizer hopper card plus a concise note on moving cauldrons.
 */
public class HoppersPistonsPageRenderer extends BookPageRenderer<HoppersPistonsPage> {
    private static final String KEY_TOP = "book.aspectalchemy.alchemists_guide.guide.automation.hp.top";
    private static final String KEY_SIDE = "book.aspectalchemy.alchemists_guide.guide.automation.hp.side";
    private static final String KEY_BOTTOM = "book.aspectalchemy.alchemists_guide.guide.automation.hp.bottom";
    private static final String KEY_NOTE = "book.aspectalchemy.alchemists_guide.guide.automation.hp.note";

    private static final ItemStack HOPPER = new ItemStack(Items.HOPPER);
    private static final ItemStack BLAZE_POWDER = new ItemStack(Items.BLAZE_POWDER);
    private static final ItemStack POTION_BREW = PotionUtils.setPotion(new ItemStack(Items.POTION), Potions.STRENGTH);
    private static final ItemStack POTION_CLEANSER = PotionUtils.setPotion(new ItemStack(Items.POTION), Potions.WEAKNESS);
    private static final ItemStack POTION_DONE = PotionUtils.setPotion(new ItemStack(Items.POTION), Potions.WATER);

    private static final int CARD_X = 4;
    private static final int CARD_W = BookContentScreen.PAGE_WIDTH - 8;
    private static final int SLOT = 16;

    public HoppersPistonsPageRenderer(HoppersPistonsPage page) {
        super(page);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTicks) {
        if (this.page.hasTitle()) {
            renderTitle(graphics, this.page.getTitle(), true, BookContentScreen.PAGE_WIDTH / 2, 0);
        }
        GuidePageRenderUtils.drawDivider(graphics, 12, 12, BookContentScreen.PAGE_WIDTH - 24);

        renderNeutralizerHoppersCard(graphics, 19, mouseX, mouseY);
        renderNoteCard(graphics, 100, 42);
    }

    private void renderNeutralizerHoppersCard(GuiGraphics graphics, int cardY, int mouseX, int mouseY) {
        GuidePageRenderUtils.drawCard(graphics, CARD_X, cardY, CARD_W, 74);

        renderHopperRow(graphics, cardY + 6, HOPPER, POTION_BREW, KEY_TOP, mouseX, mouseY);
        renderHopperRow(graphics, cardY + 29, POTION_CLEANSER, BLAZE_POWDER, KEY_SIDE, mouseX, mouseY);
        renderHopperRow(graphics, cardY + 52, HOPPER, POTION_DONE, KEY_BOTTOM, mouseX, mouseY);
    }

    private void renderHopperRow(
            GuiGraphics graphics,
            int y,
            ItemStack icon1,
            ItemStack icon2,
            String labelKey,
            int mouseX,
            int mouseY
    ) {
        int x = CARD_X + 5;
        boolean h1 = GuidePageRenderUtils.isHovered(mouseX, mouseY, x, y, SLOT, SLOT);
        GuidePageRenderUtils.drawSlot(graphics, x, y, SLOT, h1, false);
        GuidePageRenderUtils.drawScaledItem(graphics, icon1, x, y, SLOT, 0.82f);
        if (h1) this.parentScreen.setTooltipStack(icon1);
        x += SLOT + 2;

        boolean h2 = GuidePageRenderUtils.isHovered(mouseX, mouseY, x, y, SLOT, SLOT);
        GuidePageRenderUtils.drawSlot(graphics, x, y, SLOT, h2, false);
        GuidePageRenderUtils.drawScaledItem(graphics, icon2, x, y, SLOT, 0.82f);
        if (h2) this.parentScreen.setTooltipStack(icon2);
        x += SLOT + 3;

        GuidePageRenderUtils.drawArrow(graphics, x, y + 6, GuidePageRenderUtils.INK_COLOR);
        x += 9;

        GuidePageRenderUtils.drawScaledText(
                graphics, this.font, Component.translatable(labelKey),
                x, y + 5, 0.62f, GuidePageRenderUtils.INK_COLOR
        );
    }

    private void renderNoteCard(GuiGraphics graphics, int cardY, int cardH) {
        GuidePageRenderUtils.drawCard(graphics, CARD_X, cardY, CARD_W, cardH);

        float scale = 0.70f;
        int wrapW = Math.round((CARD_W - 12) / scale);
        List<FormattedCharSequence> lines = this.font.split(Component.translatable(KEY_NOTE), wrapW);
        int lineStep = 8;
        int visibleLines = Math.min(lines.size(), 4);
        int startY = cardY + Math.max(5, (cardH - visibleLines * lineStep) / 2);

        for (int i = 0; i < visibleLines; i++) {
            PoseStack pose = graphics.pose();
            pose.pushPose();
            pose.translate(CARD_X + 6.0f, startY + i * lineStep, 0.0f);
            pose.scale(scale, scale, 1.0f);
            graphics.drawString(this.font, lines.get(i), 0, 0, GuidePageRenderUtils.MUTED_INK_COLOR, false);
            pose.popPose();
        }
    }
}
