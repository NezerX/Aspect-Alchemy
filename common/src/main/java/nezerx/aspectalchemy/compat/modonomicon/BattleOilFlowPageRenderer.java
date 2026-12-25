package nezerx.aspectalchemy.compat.modonomicon;

import com.klikli_dev.modonomicon.client.gui.book.entry.BookEntryScreen;
import com.klikli_dev.modonomicon.client.render.page.BookPageRenderer;
import net.minecraft.client.gui.GuiGraphics;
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
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTicks) {
        if (this.page.hasTitle()) {
            renderTitle(graphics, this.page.getTitle(), true, BookEntryScreen.PAGE_WIDTH / 2, 0);
        }
        GuidePageRenderUtils.drawDivider(graphics, 12, 12, BookEntryScreen.PAGE_WIDTH - 24);

        int ticks = this.parentScreen != null ? this.parentScreen.getTicksInBook() : 0;
        ItemStack weapon = WEAPONS.get((ticks / 50) % WEAPONS.size());
        boolean showCauldron = ((ticks / 50) % 2) == 1;

        int cardX = 3;
        int cardW = BookEntryScreen.PAGE_WIDTH - 6;

        // 1. Coating flow card (y = 17..90)
        int cardY = 17;
        int cardH = 73;
        GuidePageRenderUtils.drawCard(graphics, cardX, cardY, cardW, cardH);

        int slot = 20;
        int wx = 12;
        int wy = cardY + 26;
        boolean hovW = GuidePageRenderUtils.isHovered(mouseX, mouseY, wx, wy, slot, slot);
        GuidePageRenderUtils.drawSlot(graphics, wx, wy, slot, hovW, false);
        GuidePageRenderUtils.drawScaledItem(graphics, weapon, wx, wy, slot, 0.95f);
        if (hovW) {
            this.parentScreen.setTooltipStack(weapon);
        }

        GuidePageRenderUtils.drawPlus(graphics, 35, wy + 7, GuidePageRenderUtils.INK_COLOR);

        int srcX = 43;
        int srcY = wy;
        if (showCauldron) {
            float yaw = 38.0f + (float) Math.sin(ticks * 0.05) * 6.0f;
            boolean hovC = GuidePageRenderUtils.isHovered(mouseX, mouseY, srcX - 2, srcY - 4, 28, 28);
            GuidePageRenderUtils.drawTintedCauldron3D(graphics, srcX + 12, srcY + 10, 28, 0xEC000000 | (OIL_COLOR & 0x00FFFFFF), yaw, -28.0f, false);
            if (hovC) {
                this.parentScreen.setTooltipStack(CAULDRON_STACK);
            }
        } else {
            boolean hovB = GuidePageRenderUtils.isHovered(mouseX, mouseY, srcX + 2, srcY, slot, slot);
            GuidePageRenderUtils.drawSlot(graphics, srcX + 2, srcY, slot, hovB, false);
            GuidePageRenderUtils.drawScaledItem(graphics, BOTTLE_STACK, srcX + 2, srcY, slot, 0.95f);
            if (hovB) {
                this.parentScreen.setTooltipStack(BOTTLE_STACK);
            }
        }

        GuidePageRenderUtils.drawArrow(graphics, 72, wy + 7, GuidePageRenderUtils.INK_COLOR);

        int rx = 83;
        int ry = wy - 2;
        int rSize = 24;
        boolean hovR = GuidePageRenderUtils.isHovered(mouseX, mouseY, rx, ry, rSize, rSize);
        GuidePageRenderUtils.drawSlot(graphics, rx, ry, rSize, hovR, true);
        GuidePageRenderUtils.drawScaledItem(graphics, weapon, rx, ry - 1, rSize, 1.05f);
        // Tiny colored blade oil bar above durability mock bar
        graphics.fill(rx + 4, ry + rSize - 6, rx + rSize - 4, ry + rSize - 4, 0xFF000000);
        graphics.fill(rx + 4, ry + rSize - 6, rx + rSize - 7, ry + rSize - 5, OIL_COLOR);
        graphics.fill(rx + 4, ry + rSize - 3, rx + rSize - 4, ry + rSize - 2, 0xFF39E639);
        if (hovR) {
            this.parentScreen.setTooltipStack(weapon);
        }

        // Small decorative oil drip
        int dropY = cardY + 56 + (ticks % 4);
        graphics.fill(54, dropY, 56, dropY + 2, OIL_COLOR);

        // 2. Concise rule card (y = 95..134)
        int infoY = 95;
        int infoH = 39;
        GuidePageRenderUtils.drawCard(graphics, cardX, infoY, cardW, infoH);
        GuidePageRenderUtils.drawScaledCenteredText(
                graphics, this.font, Component.translatable(KEY_MEASURE),
                BookEntryScreen.PAGE_WIDTH / 2, infoY + 8, 0.72f, GuidePageRenderUtils.INK_COLOR
        );
        GuidePageRenderUtils.drawDivider(graphics, cardX + 10, infoY + 20, cardW - 20);
        GuidePageRenderUtils.drawScaledCenteredText(
                graphics, this.font, Component.translatable(KEY_NO_BOTTLE),
                BookEntryScreen.PAGE_WIDTH / 2, infoY + 25, 0.70f, GuidePageRenderUtils.CROSS_COLOR
        );

        // 3. Footer (y = 141)
        GuidePageRenderUtils.drawScaledCenteredText(
                graphics, this.font, Component.translatable(KEY_FOOTER),
                BookEntryScreen.PAGE_WIDTH / 2, 141, 0.72f, GuidePageRenderUtils.MUTED_INK_COLOR
        );
    }
}
