package nezerx.aspectalchemy.compat.modonomicon;

import com.klikli_dev.modonomicon.client.gui.book.BookContentScreen;
import com.klikli_dev.modonomicon.client.render.page.BookPageRenderer;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import nezerx.aspectalchemy.init.ModEffects;
import nezerx.aspectalchemy.init.ModItems;

import java.util.List;

public class InsightPageRenderer extends BookPageRenderer<SimpleTitledPage> {
    private static final String KEY_TABLE = "book.aspectalchemy.alchemists_guide.guide.discovery.insight.table";
    private static final String KEY_VEIL = "book.aspectalchemy.alchemists_guide.guide.discovery.insight.veil";
    private static final String KEY_FOOTER = "book.aspectalchemy.alchemists_guide.guide.discovery.insight.footer";

    private static final ItemStack TABLE_STACK = new ItemStack(Items.ENCHANTING_TABLE);
    private static final ItemStack GUIDE_STACK = new ItemStack(ModItems.ALCHEMISTS_GUIDE.get());
    private static final List<ItemStack> INGREDIENTS = List.of(
            new ItemStack(Items.EXPERIENCE_BOTTLE),
            new ItemStack(Items.GLOW_INK_SAC),
            new ItemStack(Items.ENDER_EYE)
    );

    public InsightPageRenderer(SimpleTitledPage page) {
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

        int topY = 17;
        int topH = 48;
        GuidePageRenderUtils.drawCard(graphics, cardX, topY, cardW, topH);

        MobEffect insight = ModEffects.INSIGHT.get();
        int ix = (BookContentScreen.PAGE_WIDTH - 18) / 2;
        int iy = topY + 5;
        GuidePageRenderUtils.drawMobEffectIcon(graphics, insight, ix, iy, 18, true);
        if (GuidePageRenderUtils.isHovered(mouseX, mouseY, ix, iy, 18, 18)) {
            this.parentScreen.setTooltip(List.of(insight.getDisplayName()));
        }

        int slot = 16;
        int step = 20;
        int totalW = (INGREDIENTS.size() - 1) * step + slot;
        int startX = (BookContentScreen.PAGE_WIDTH - totalW) / 2;
        int ingY = topY + 27;
        for (int i = 0; i < INGREDIENTS.size(); i++) {
            ItemStack st = INGREDIENTS.get(i);
            int sx = startX + i * step;
            boolean hov = GuidePageRenderUtils.isHovered(mouseX, mouseY, sx, ingY, slot, slot);
            GuidePageRenderUtils.drawSlot(graphics, sx, ingY, slot, hov, false);
            GuidePageRenderUtils.drawScaledItem(graphics, st, sx, ingY, slot, 0.78f);
            if (hov) {
                this.parentScreen.setTooltipStack(st);
            }
        }

        GuidePageRenderUtils.drawDownArrow(graphics, BookContentScreen.PAGE_WIDTH / 2 - 2, 67, GuidePageRenderUtils.GOLD_LABEL_COLOR);

        int halfW = (cardW - 4) / 2;
        drawBenefitCard(graphics, mouseX, mouseY, cardX, 76, halfW, 58, TABLE_STACK, KEY_TABLE);
        drawBenefitCard(graphics, mouseX, mouseY, cardX + halfW + 4, 76, halfW, 58, GUIDE_STACK, KEY_VEIL);

        GuidePageRenderUtils.drawScaledCenteredText(
                graphics, this.font, Component.translatable(KEY_FOOTER),
                BookContentScreen.PAGE_WIDTH / 2, 141, 0.72f, GuidePageRenderUtils.MUTED_INK_COLOR
        );
    }

    private void drawBenefitCard(GuiGraphics graphics, int mouseX, int mouseY, int x, int y, int w, int h, ItemStack stack, String key) {
        GuidePageRenderUtils.drawCard(graphics, x, y, w, h);
        int sx = x + (w - 20) / 2;
        int sy = y + 6;
        boolean hov = GuidePageRenderUtils.isHovered(mouseX, mouseY, sx, sy, 20, 20);
        GuidePageRenderUtils.drawSlot(graphics, sx, sy, 20, hov, false);
        GuidePageRenderUtils.drawScaledItem(graphics, stack, sx, sy, 20, 0.95f);
        if (hov) {
            this.parentScreen.setTooltipStack(stack);
        }
        var lines = this.font.split(Component.translatable(key), Math.max(40, (int) ((w - 6) / 0.68f)));
        int maxLines = Math.min(lines.size(), 3);
        int startY = y + 30;
        for (int i = 0; i < maxLines; i++) {
            var line = lines.get(i);
            float lw = this.font.width(line) * 0.68f;
            var pose = graphics.pose();
            pose.pushPose();
            pose.translate(x + w / 2.0f - lw / 2.0f, startY + i * 7.5f, 0.0f);
            pose.scale(0.68f, 0.68f, 1.0f);
            graphics.drawString(this.font, line, 0, 0, GuidePageRenderUtils.INK_COLOR, false);
            pose.popPose();
        }
    }
}
