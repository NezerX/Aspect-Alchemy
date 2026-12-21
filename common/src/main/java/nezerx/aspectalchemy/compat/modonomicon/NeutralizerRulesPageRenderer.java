package nezerx.aspectalchemy.compat.modonomicon;

import com.klikli_dev.modonomicon.client.gui.book.entry.BookEntryScreen;
import com.klikli_dev.modonomicon.client.render.page.BookPageRenderer;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;

import java.util.List;

/**
 * Client-side renderer for {@link NeutralizerRulesPage}.
 * Displays the apparatus anchor, an icon equation (Strength II - Weakness I = Strength I),
 * a short plain note on unstable reactions, and a concise footer.
 */
public class NeutralizerRulesPageRenderer extends BookPageRenderer<NeutralizerRulesPage> {
    private static final String KEY_IMPURE = "book.aspectalchemy.alchemists_guide.guide.neutralization.rules.impure";
    private static final String KEY_FOOTER = "book.aspectalchemy.alchemists_guide.guide.neutralization.rules.footer";

    private static final ItemStack STAND_STACK = new ItemStack(Items.BREWING_STAND);
    private static final ItemStack POTION_LEFT = PotionContents.createItemStack(Items.POTION, Potions.STRENGTH);
    private static final ItemStack POTION_RIGHT = PotionContents.createItemStack(Items.POTION, Potions.WEAKNESS);
    private static final ItemStack POTION_RESULT = PotionContents.createItemStack(Items.POTION, Potions.WATER);

    public NeutralizerRulesPageRenderer(NeutralizerRulesPage page) {
        super(page);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTicks) {
        if (this.page.hasTitle()) {
            renderTitle(graphics, this.page.getTitle(), true, BookEntryScreen.PAGE_WIDTH / 2, 0);
        }
        GuidePageRenderUtils.drawDivider(graphics, 12, 12, BookEntryScreen.PAGE_WIDTH - 24);

        // 1. Apparatus anchor + compact flow row (y = 16..66)
        renderFlowCard(graphics, mouseX, mouseY);

        // 2. Icon equation card: Strength II - Weakness I = Strength I (y = 71..100)
        renderEquationCard(graphics, 71, mouseX, mouseY);

        // 3. Unstable reaction plain-text band (y = 105..136)
        renderUnstableNoteCard(graphics, 105);

        // 4. Concise centered footer (y = 141)
        GuidePageRenderUtils.drawScaledCenteredText(
                graphics, this.font, Component.translatable(KEY_FOOTER),
                BookEntryScreen.PAGE_WIDTH / 2, 141, 0.72f, GuidePageRenderUtils.MUTED_INK_COLOR
        );
    }

    private void renderFlowCard(GuiGraphics graphics, int mouseX, int mouseY) {
        int cardX = 3;
        int cardY = 16;
        int cardW = BookEntryScreen.PAGE_WIDTH - 6;
        int cardH = 50;
        GuidePageRenderUtils.drawCard(graphics, cardX, cardY, cardW, cardH);

        int standSize = 20;
        int standX = (BookEntryScreen.PAGE_WIDTH - standSize) / 2;
        int standY = cardY + 4;
        boolean standHov = GuidePageRenderUtils.isHovered(mouseX, mouseY, standX, standY, standSize, standSize);
        GuidePageRenderUtils.drawSlot(graphics, standX, standY, standSize, standHov, true);
        GuidePageRenderUtils.drawScaledItem(graphics, STAND_STACK, standX, standY, standSize, 0.92f);
        if (standHov) {
            this.parentScreen.setTooltipStack(STAND_STACK);
        }

        int slot = 16;
        int totalW = slot * 3 + 5 + 7 + 3 * 4;
        int x = (BookEntryScreen.PAGE_WIDTH - totalW) / 2;
        int y = cardY + 29;

        renderFlowSlot(graphics, POTION_LEFT, x, y, slot, false, mouseX, mouseY);
        x += slot + 3;
        GuidePageRenderUtils.drawPlus(graphics, x, y + 6, GuidePageRenderUtils.INK_COLOR);
        x += 5 + 3;
        renderFlowSlot(graphics, POTION_RIGHT, x, y, slot, false, mouseX, mouseY);
        x += slot + 3;
        GuidePageRenderUtils.drawArrow(graphics, x, y + 6, GuidePageRenderUtils.INK_COLOR);
        x += 7 + 3;
        renderFlowSlot(graphics, POTION_RESULT, x, y, slot, true, mouseX, mouseY);
    }

    private void renderFlowSlot(
            GuiGraphics graphics,
            ItemStack stack,
            int x,
            int y,
            int size,
            boolean highlight,
            int mouseX,
            int mouseY
    ) {
        boolean hov = GuidePageRenderUtils.isHovered(mouseX, mouseY, x, y, size, size);
        GuidePageRenderUtils.drawSlot(graphics, x, y, size, hov, highlight);
        GuidePageRenderUtils.drawScaledItem(graphics, stack, x, y, size, 0.84f);
        if (hov) {
            this.parentScreen.setTooltipStack(stack);
        }
    }

    private void renderEquationCard(GuiGraphics graphics, int cardY, int mouseX, int mouseY) {
        int cardX = 3;
        int cardW = BookEntryScreen.PAGE_WIDTH - 6;
        int cardH = 29;
        GuidePageRenderUtils.drawCard(graphics, cardX, cardY, cardW, cardH);

        int slot = 19;
        int totalW = slot * 3 + 7 * 2 + 4 * 4;
        int x = (BookEntryScreen.PAGE_WIDTH - totalW) / 2;
        int y = cardY + 5;

        renderEffectTierSlot(graphics, MobEffects.DAMAGE_BOOST, "II", x, y, slot, false, mouseX, mouseY);
        x += slot + 4;
        GuidePageRenderUtils.drawMinus(graphics, x, y + 7, GuidePageRenderUtils.INK_COLOR);
        x += 7 + 4;
        renderEffectTierSlot(graphics, MobEffects.WEAKNESS, "I", x, y, slot, false, mouseX, mouseY);
        x += slot + 4;
        GuidePageRenderUtils.drawEquals(graphics, x, y + 7, GuidePageRenderUtils.INK_COLOR);
        x += 7 + 4;
        renderEffectTierSlot(graphics, MobEffects.DAMAGE_BOOST, "I", x, y, slot, true, mouseX, mouseY);
    }

    private void renderEffectTierSlot(
            GuiGraphics graphics,
            Holder<MobEffect> effect,
            String tier,
            int x,
            int y,
            int size,
            boolean highlight,
            int mouseX,
            int mouseY
    ) {
        boolean hov = GuidePageRenderUtils.isHovered(mouseX, mouseY, x, y, size, size);
        GuidePageRenderUtils.drawSlot(graphics, x, y, size, hov, highlight);
        GuidePageRenderUtils.drawMobEffectIcon(graphics, effect, x + 2, y + 2, size - 4, false);

        PoseStack pose = graphics.pose();
        pose.pushPose();
        pose.translate(0.0f, 0.0f, 300.0f);
        int pillW = tier.length() > 1 ? 9 : 6;
        graphics.fill(x + size - pillW - 1, y + size - 7, x + size - 1, y + size - 1, 0xCC1E160E);
        pose.translate(x + size - pillW, y + size - 6.2f, 1.0f);
        pose.scale(0.62f, 0.62f, 1.0f);
        graphics.drawString(this.font, tier, 0, 0, 0xFFFFD54A, false);
        pose.popPose();

        if (hov) {
            Component line = effect.value().getDisplayName().copy()
                    .append(" " + tier)
                    .withStyle(ChatFormatting.BLUE);
            this.parentScreen.setTooltip(List.of(line));
        }
    }

    private void renderUnstableNoteCard(GuiGraphics graphics, int cardY) {
        int cardX = 3;
        int cardW = BookEntryScreen.PAGE_WIDTH - 6;
        int cardH = 32;
        GuidePageRenderUtils.drawCard(graphics, cardX, cardY, cardW, cardH);

        float scale = 0.68f;
        int innerW = cardW - 10;
        int wrapW = Math.round(innerW / scale);
        List<FormattedCharSequence> lines = this.font.split(Component.translatable(KEY_IMPURE), wrapW);
        int lineStep = 7;
        int totalTextH = Math.min(lines.size(), 4) * lineStep;
        int startY = cardY + Math.max(4, (cardH - totalTextH) / 2);

        for (int i = 0; i < Math.min(lines.size(), 4); i++) {
            PoseStack pose = graphics.pose();
            pose.pushPose();
            pose.translate(cardX + 5.0f, startY + i * lineStep, 0.0f);
            pose.scale(scale, scale, 1.0f);
            graphics.drawString(this.font, lines.get(i), 0, 0, GuidePageRenderUtils.INK_COLOR, false);
            pose.popPose();
        }
    }
}
