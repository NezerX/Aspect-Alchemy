package nezerx.aspectalchemy.compat.modonomicon;

import com.klikli_dev.modonomicon.client.gui.book.entry.BookEntryScreen;
import com.klikli_dev.modonomicon.client.render.page.BookPageRenderer;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import nezerx.aspectalchemy.alchemy.AlchemyConstants;
import nezerx.aspectalchemy.alchemy.GuideExampleRecipes;
import nezerx.aspectalchemy.data.AspectAlchemyData;
import nezerx.aspectalchemy.item.PotionStackAdapter;

import java.util.List;

/**
 * Client-side renderer for {@link TippedArrowsFlowPage}.
 * Displays a spacious animated 3D coating scene cycling real brews from {@link GuideExampleRecipes}.
 */
public class TippedArrowsFlowPageRenderer extends BookPageRenderer<TippedArrowsFlowPage> {
    private static final String KEY_FOOTER = "book.aspectalchemy.alchemists_guide.guide.tipped_arrows.flow.footer";

    private static final ItemStack ARROW_STACK = new ItemStack(Items.ARROW);
    private static final ItemStack CAULDRON_STACK = new ItemStack(Items.CAULDRON);

    private int cachedGeneration = -1;
    private List<GuideExampleRecipes.ExampleBrew> brews = List.of();

    public TippedArrowsFlowPageRenderer(TippedArrowsFlowPage page) {
        super(page);
    }

    @Override
    public void onBeginDisplayPage(BookEntryScreen parentScreen, int left, int top) {
        super.onBeginDisplayPage(parentScreen, left, top);
        ensureBrewsFresh();
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTicks) {
        ensureBrewsFresh();

        if (this.page.hasTitle()) {
            renderTitle(graphics, this.page.getTitle(), true, BookEntryScreen.PAGE_WIDTH / 2, 0);
        }
        GuidePageRenderUtils.drawDivider(graphics, 12, 12, BookEntryScreen.PAGE_WIDTH - 24);

        int ticks = this.parentScreen != null ? this.parentScreen.getTicksInBook() : 0;
        GuideExampleRecipes.ExampleBrew active = this.brews.isEmpty()
                ? null
                : this.brews.get((ticks / 36) % this.brews.size());
        int rgb = (active != null && !active.isEmpty())
                ? (active.result().waterColor() & 0x00FFFFFF)
                : AlchemyConstants.DEFAULT_WATER_COLOR;
        ItemStack tipped = (active != null && !active.isEmpty())
                ? PotionStackAdapter.createTippedArrowStack(1, active.result())
                : new ItemStack(Items.TIPPED_ARROW);

        // Generous animated 3D coating scene with extra margin away from center spine
        int cardX = 5;
        int cardY = 17;
        int cardW = BookEntryScreen.PAGE_WIDTH - 10;
        int cardH = 116;
        GuidePageRenderUtils.drawCard(graphics, cardX, cardY, cardW, cardH);

        int leftCX = 40;
        int bob = (ticks / 8) % 2;
        int arrowSize = 20;
        int arrowX = leftCX - arrowSize / 2;
        int arrowY = cardY + 13 + bob;
        boolean hovArrow = GuidePageRenderUtils.isHovered(mouseX, mouseY, arrowX, arrowY, arrowSize, arrowSize);
        GuidePageRenderUtils.drawSlot(graphics, arrowX, arrowY, arrowSize, hovArrow, false);
        GuidePageRenderUtils.drawScaledItem(graphics, ARROW_STACK, arrowX, arrowY, arrowSize, 0.96f);
        if (hovArrow) {
            this.parentScreen.setTooltipStack(ARROW_STACK);
        }

        GuidePageRenderUtils.drawDownArrow(graphics, leftCX - 2, cardY + 37, GuidePageRenderUtils.INK_COLOR);
        int dropY = cardY + 44 + (ticks % 7);
        graphics.fill(leftCX - 1, dropY, leftCX + 1, dropY + 2, 0xFF000000 | rgb);

        int caulSize = 44;
        int caulCY = cardY + 75;
        float yaw = 38.0f + (float) Math.sin(ticks * 0.05) * 6.0f;
        GuidePageRenderUtils.drawTintedCauldron3D(graphics, leftCX, caulCY, caulSize, 0xEC000000 | rgb, yaw, -28.0f, false);
        if (GuidePageRenderUtils.isHovered(mouseX, mouseY, leftCX - caulSize / 2, caulCY - caulSize / 2, caulSize, caulSize)) {
            this.parentScreen.setTooltipStack(CAULDRON_STACK);
        }

        GuidePageRenderUtils.drawArrow(graphics, 66, caulCY - 2, GuidePageRenderUtils.INK_COLOR);

        int resSize = 28;
        int resX = 80;
        int resY = caulCY - resSize / 2;
        boolean hovRes = GuidePageRenderUtils.isHovered(mouseX, mouseY, resX, resY, resSize, resSize);
        GuidePageRenderUtils.drawSlot(graphics, resX, resY, resSize, hovRes, true);
        GuidePageRenderUtils.drawScaledItem(graphics, tipped, resX, resY, resSize, 1.35f);
        if (hovRes) {
            this.parentScreen.setTooltipStack(tipped);
        }

        // Footer (y = 141)
        GuidePageRenderUtils.drawScaledCenteredText(
                graphics, this.font, Component.translatable(KEY_FOOTER),
                BookEntryScreen.PAGE_WIDTH / 2, 141, 0.72f, GuidePageRenderUtils.MUTED_INK_COLOR
        );
    }

    private void ensureBrewsFresh() {
        int gen = AspectAlchemyData.getGeneration();
        if (this.cachedGeneration == gen && !this.brews.isEmpty()) {
            return;
        }
        this.cachedGeneration = gen;
        this.brews = List.of(
                GuideExampleRecipes.tier1(),
                GuideExampleRecipes.tier2(),
                GuideExampleRecipes.tier3()
        );
    }
}
