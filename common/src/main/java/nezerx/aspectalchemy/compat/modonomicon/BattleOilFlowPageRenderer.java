package nezerx.aspectalchemy.compat.modonomicon;

import com.klikli_dev.modonomicon.client.gui.book.entry.BookEntryScreen;
import com.klikli_dev.modonomicon.client.render.page.BookPageRenderer;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import nezerx.aspectalchemy.init.ModItems;

import java.util.List;

public class BattleOilFlowPageRenderer extends BookPageRenderer<BattleOilFlowPage> {
    private static final String KEY_MEASURE = "book.aspectalchemy.alchemists_guide.guide.battle_oil.flow.measure";
    private static final String KEY_NO_BOTTLE = "book.aspectalchemy.alchemists_guide.guide.battle_oil.flow.no_bottle";
    private static final String KEY_FOOTER = "book.aspectalchemy.alchemists_guide.guide.battle_oil.flow.footer";

    private static final List<ItemStack> WEAPONS = List.of(
            new ItemStack(Items.IRON_SWORD),
            new ItemStack(Items.DIAMOND_AXE)
    );
    private static final ItemStack BOTTLE_STACK = new ItemStack(ModItems.POTION_SMALL.get());
    private static final ItemStack CAULDRON_STACK = new ItemStack(Items.CAULDRON);
    private static final int OIL_COLOR = 0xFF56C2A8;

    public BattleOilFlowPageRenderer(BattleOilFlowPage page) {
        super(page);
    }

    @Override
    public void render(GuiGraphicsExtractor extractor, int mouseX, int mouseY, float partialTicks) {
        if (this.page.hasTitle()) {
            renderTitle(extractor, this.page.getTitle(), true, BookEntryScreen.PAGE_WIDTH / 2, 0);
        }
        GuidePageRenderUtils.drawDivider(extractor, 12, 12, BookEntryScreen.PAGE_WIDTH - 24);

        int ticks = this.parentScreen != null ? this.parentScreen.getTicksInBook() : 0;
        ItemStack weapon = WEAPONS.get((ticks / 50) % WEAPONS.size());
        boolean showCauldron = ((ticks / 50) % 2) == 1;

        int cardX = 3;
        int cardW = BookEntryScreen.PAGE_WIDTH - 6;

        // 1. Coating flow card (y = 17..90)
        int cardY = 17;
        int cardH = 73;
        GuidePageRenderUtils.drawCard(extractor, cardX, cardY, cardW, cardH);

        int slot = 20;
        int wx = 12;
        int wy = cardY + 26;
        boolean hovW = GuidePageRenderUtils.isHovered(mouseX, mouseY, wx, wy, slot, slot);
        GuidePageRenderUtils.drawSlot(extractor, wx, wy, slot, hovW, false);
        GuidePageRenderUtils.drawScaledItem(extractor, weapon, wx, wy, slot, 0.95f);
        if (hovW) {
            this.parentScreen.setTooltipStack(weapon);
        }

        GuidePageRenderUtils.drawPlus(extractor, 35, wy + 7, GuidePageRenderUtils.INK_COLOR);

        int srcX = 43;
        int srcY = wy;
        if (showCauldron) {
            float yaw = 38.0f + (float) Math.sin(ticks * 0.05) * 6.0f;
            boolean hovC = GuidePageRenderUtils.isHovered(mouseX, mouseY, srcX - 2, srcY - 4, 28, 28);
            GuidePageRenderUtils.drawTintedCauldron3D(extractor, this.parentScreen, this.left, this.top, srcX + 12, srcY + 10, 28, 0xEC000000 | (OIL_COLOR & 0x00FFFFFF), yaw, -28.0f, false);
            if (hovC) {
                this.parentScreen.setTooltipStack(CAULDRON_STACK);
            }
        } else {
            boolean hovB = GuidePageRenderUtils.isHovered(mouseX, mouseY, srcX + 2, srcY, slot, slot);
            GuidePageRenderUtils.drawSlot(extractor, srcX + 2, srcY, slot, hovB, false);
            GuidePageRenderUtils.drawScaledItem(extractor, BOTTLE_STACK, srcX + 2, srcY, slot, 0.95f);
            if (hovB) {
                this.parentScreen.setTooltipStack(BOTTLE_STACK);
            }
        }

        GuidePageRenderUtils.drawArrow(extractor, 72, wy + 7, GuidePageRenderUtils.INK_COLOR);

        int rx = 83;
        int ry = wy - 2;
        int rSize = 24;
        boolean hovR = GuidePageRenderUtils.isHovered(mouseX, mouseY, rx, ry, rSize, rSize);
        GuidePageRenderUtils.drawSlot(extractor, rx, ry, rSize, hovR, true);
        GuidePageRenderUtils.drawScaledItem(extractor, weapon, rx, ry - 1, rSize, 1.05f);
        extractor.fill(rx + 4, ry + rSize - 6, rx + rSize - 4, ry + rSize - 4, 0xFF000000);
        extractor.fill(rx + 4, ry + rSize - 6, rx + rSize - 7, ry + rSize - 5, OIL_COLOR);
        extractor.fill(rx + 4, ry + rSize - 3, rx + rSize - 4, ry + rSize - 2, 0xFF39E639);
        if (hovR) {
            this.parentScreen.setTooltipStack(weapon);
        }

        int dropY = cardY + 56 + (ticks % 4);
        extractor.fill(54, dropY, 56, dropY + 2, OIL_COLOR);

        // 2. Concise rule card (y = 95..134)
        int infoY = 95;
        int infoH = 39;
        GuidePageRenderUtils.drawCard(extractor, cardX, infoY, cardW, infoH);
        GuidePageRenderUtils.drawScaledCenteredText(
                extractor, this.font, Component.translatable(KEY_MEASURE),
                BookEntryScreen.PAGE_WIDTH / 2, infoY + 7, 0.72f, GuidePageRenderUtils.GOLD_LABEL_COLOR
        );
        var lines = this.font.split(Component.translatable(KEY_NO_BOTTLE), 144);
        int maxLines = Math.min(lines.size(), 2);
        for (int i = 0; i < maxLines; i++) {
            var line = lines.get(i);
            float lw = this.font.width(line) * 0.72f;
            var pose = extractor.pose();
            pose.pushMatrix();
            pose.translate(BookEntryScreen.PAGE_WIDTH / 2.0f - lw / 2.0f, infoY + 19 + i * 8.0f);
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
