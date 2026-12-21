package nezerx.aspectalchemy.compat.modonomicon;

import com.klikli_dev.modonomicon.client.gui.book.entry.BookEntryScreen;
import com.klikli_dev.modonomicon.client.render.page.BookPageRenderer;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import nezerx.aspectalchemy.alchemy.AlchemyConstants;
import nezerx.aspectalchemy.alchemy.GuideExampleRecipes;
import nezerx.aspectalchemy.config.AlchemyConfig;
import nezerx.aspectalchemy.data.AspectAlchemyData;
import nezerx.aspectalchemy.item.PotionStackAdapter;
import nezerx.aspectalchemy.util.RomanNumerals;

import java.util.List;

/**
 * Client-side renderer for {@link TippedArrowsRulesPage}.
 * Displays 3 crisp rule cards: action, live configured arrow yield, and inherited brew effects.
 */
public class TippedArrowsRulesPageRenderer extends BookPageRenderer<TippedArrowsRulesPage> {
    private static final String KEY_ACTION = "book.aspectalchemy.alchemists_guide.guide.tipped_arrows.rules.action";
    private static final String KEY_YIELD = "book.aspectalchemy.alchemists_guide.guide.tipped_arrows.rules.yield";
    private static final String KEY_KEEPS = "book.aspectalchemy.alchemists_guide.guide.tipped_arrows.rules.keeps";
    private static final String KEY_FOOTER = "book.aspectalchemy.alchemists_guide.guide.tipped_arrows.rules.footer";

    private static final ItemStack ARROW_STACK = new ItemStack(Items.ARROW);
    private static final ItemStack CAULDRON_STACK = new ItemStack(Items.CAULDRON);

    private int cachedGeneration = -1;
    private List<GuideExampleRecipes.ExampleBrew> brews = List.of();

    public TippedArrowsRulesPageRenderer(TippedArrowsRulesPage page) {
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

        int yield = Math.max(1, AlchemyConfig.get().arrowsPerLevel);

        renderActionCard(graphics, 18, rgb, mouseX, mouseY);
        renderYieldCard(graphics, 58, rgb, tipped, yield, mouseX, mouseY);
        renderKeepsCard(graphics, 98, tipped, active, mouseX, mouseY);

        GuidePageRenderUtils.drawScaledCenteredText(
                graphics, this.font, Component.translatable(KEY_FOOTER),
                BookEntryScreen.PAGE_WIDTH / 2, 141, 0.72f, GuidePageRenderUtils.MUTED_INK_COLOR
        );
    }

    private void renderActionCard(GuiGraphics graphics, int cardY, int rgb, int mouseX, int mouseY) {
        int cardX = 5;
        int cardW = BookEntryScreen.PAGE_WIDTH - 10;
        GuidePageRenderUtils.drawCard(graphics, cardX, cardY, cardW, 35);
        GuidePageRenderUtils.drawScaledText(
                graphics, this.font, Component.translatable(KEY_ACTION),
                cardX + 5, cardY + 3, 0.74f, GuidePageRenderUtils.GOLD_LABEL_COLOR
        );

        int slot = 16;
        int totalW = slot * 2 + 7 + 6;
        int x = (BookEntryScreen.PAGE_WIDTH - totalW) / 2;
        int y = cardY + 13;

        boolean h1 = GuidePageRenderUtils.isHovered(mouseX, mouseY, x, y, slot, slot);
        GuidePageRenderUtils.drawSlot(graphics, x, y, slot, h1, false);
        GuidePageRenderUtils.drawScaledItem(graphics, ARROW_STACK, x, y, slot, 0.85f);
        if (h1) this.parentScreen.setTooltipStack(ARROW_STACK);
        x += slot + 3;

        GuidePageRenderUtils.drawArrow(graphics, x, y + 6, GuidePageRenderUtils.INK_COLOR);
        x += 7 + 3;

        boolean h2 = GuidePageRenderUtils.isHovered(mouseX, mouseY, x, y, slot, slot);
        GuidePageRenderUtils.drawSlot(graphics, x, y, slot, h2, false);
        GuidePageRenderUtils.drawTintedCauldron3D(graphics, x + slot / 2, y + slot / 2, slot, 0xEB000000 | rgb, 40.0f, -28.0f, false);
        if (h2) this.parentScreen.setTooltipStack(CAULDRON_STACK);
    }

    private void renderYieldCard(
            GuiGraphics graphics,
            int cardY,
            int rgb,
            ItemStack tipped,
            int yield,
            int mouseX,
            int mouseY
    ) {
        int cardX = 5;
        int cardW = BookEntryScreen.PAGE_WIDTH - 10;
        GuidePageRenderUtils.drawCard(graphics, cardX, cardY, cardW, 35);
        GuidePageRenderUtils.drawScaledText(
                graphics, this.font, Component.translatable(KEY_YIELD, yield),
                cardX + 5, cardY + 3, 0.74f, GuidePageRenderUtils.GOLD_LABEL_COLOR
        );

        int slot = 16;
        int totalW = slot * 2 + 7 + 6;
        int x = (BookEntryScreen.PAGE_WIDTH - totalW) / 2;
        int y = cardY + 13;

        boolean h1 = GuidePageRenderUtils.isHovered(mouseX, mouseY, x, y, slot, slot);
        GuidePageRenderUtils.drawSlot(graphics, x, y, slot, h1, false);
        GuidePageRenderUtils.drawTintedCauldron3D(graphics, x + slot / 2, y + slot / 2, slot, 0xEB000000 | rgb, 40.0f, -28.0f, false);
        if (h1) this.parentScreen.setTooltipStack(CAULDRON_STACK);
        x += slot + 3;

        GuidePageRenderUtils.drawArrow(graphics, x, y + 6, GuidePageRenderUtils.INK_COLOR);
        x += 7 + 3;

        boolean h2 = GuidePageRenderUtils.isHovered(mouseX, mouseY, x, y, slot, slot);
        GuidePageRenderUtils.drawSlot(graphics, x, y, slot, h2, true);
        GuidePageRenderUtils.drawScaledItem(graphics, tipped, x, y, slot, 0.85f);
        drawCountBadge(graphics, x, y, yield);
        if (h2) this.parentScreen.setTooltipStack(tipped);
    }

    private void renderKeepsCard(
            GuiGraphics graphics,
            int cardY,
            ItemStack tipped,
            GuideExampleRecipes.ExampleBrew active,
            int mouseX,
            int mouseY
    ) {
        int cardX = 5;
        int cardW = BookEntryScreen.PAGE_WIDTH - 10;
        GuidePageRenderUtils.drawCard(graphics, cardX, cardY, cardW, 35);
        GuidePageRenderUtils.drawScaledText(
                graphics, this.font, Component.translatable(KEY_KEEPS),
                cardX + 5, cardY + 3, 0.74f, GuidePageRenderUtils.GOLD_LABEL_COLOR
        );

        List<MobEffectInstance> effects = (active != null && !active.isEmpty())
                ? active.result().activeEffects()
                : List.of();
        int effCount = Math.max(1, Math.min(2, effects.size()));
        int slot = 16;
        int totalW = slot + 3 + 7 + 3 + effCount * slot + (effCount - 1) * 3;
        int x = (BookEntryScreen.PAGE_WIDTH - totalW) / 2;
        int y = cardY + 13;

        boolean hArrow = GuidePageRenderUtils.isHovered(mouseX, mouseY, x, y, slot, slot);
        GuidePageRenderUtils.drawSlot(graphics, x, y, slot, hArrow, true);
        GuidePageRenderUtils.drawScaledItem(graphics, tipped, x, y, slot, 0.85f);
        if (hArrow) this.parentScreen.setTooltipStack(tipped);
        x += slot + 3;

        GuidePageRenderUtils.drawArrow(graphics, x, y + 6, GuidePageRenderUtils.INK_COLOR);
        x += 7 + 3;

        for (int i = 0; i < Math.min(2, effects.size()); i++) {
            MobEffectInstance eff = effects.get(i);
            boolean hov = GuidePageRenderUtils.isHovered(mouseX, mouseY, x, y, slot, slot);
            GuidePageRenderUtils.drawSlot(graphics, x, y, slot, hov, false);
            GuidePageRenderUtils.drawMobEffectIcon(graphics, eff.getEffect(), x + 2, y + 2, 12, false);
            if (hov) {
                Component line = eff.getEffect().value().getDisplayName().copy()
                        .append(" " + RomanNumerals.format(eff.getAmplifier() + 1))
                        .withStyle(ChatFormatting.BLUE);
                this.parentScreen.setTooltip(List.of(line));
            }
            x += slot + 3;
        }
    }

    private void drawCountBadge(GuiGraphics graphics, int slotX, int slotY, int count) {
        String label = String.valueOf(count);
        PoseStack pose = graphics.pose();
        pose.pushPose();
        pose.translate(0.0f, 0.0f, 300.0f);
        graphics.fill(slotX + 5, slotY + 8, slotX + 15, slotY + 15, 0xCC1E160E);
        pose.translate(slotX + 6.2f, slotY + 9.0f, 1.0f);
        pose.scale(0.66f, 0.66f, 1.0f);
        graphics.drawString(this.font, label, 0, 0, 0xFFFFD54A, false);
        pose.popPose();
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
