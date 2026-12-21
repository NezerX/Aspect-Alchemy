package nezerx.aspectalchemy.compat.modonomicon;

import com.klikli_dev.modonomicon.client.gui.book.entry.BookEntryScreen;
import com.klikli_dev.modonomicon.client.render.page.BookPageRenderer;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffects;

import java.util.List;

/**
 * Client-side renderer for {@link ArmorInfusionRulesPage}.
 * Displays tier drop, rejected effects, and a clean wrapped note card.
 */
public class ArmorInfusionRulesPageRenderer extends BookPageRenderer<ArmorInfusionRulesPage> {
    private static final String KEY_CANNOT_BIND = "book.aspectalchemy.alchemists_guide.guide.armor_infusion.rules.cannot_bind";
    private static final String KEY_NOTE = "book.aspectalchemy.alchemists_guide.guide.armor_infusion.rules.note";
    private static final String KEY_FOOTER = "book.aspectalchemy.alchemists_guide.guide.armor_infusion.rules.footer";

    public ArmorInfusionRulesPageRenderer(ArmorInfusionRulesPage page) {
        super(page);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTicks) {
        if (this.page.hasTitle()) {
            renderTitle(graphics, this.page.getTitle(), true, BookEntryScreen.PAGE_WIDTH / 2, 0);
        }
        GuidePageRenderUtils.drawDivider(graphics, 12, 12, BookEntryScreen.PAGE_WIDTH - 24);

        renderTierDropCard(graphics, 17, mouseX, mouseY);
        renderRejectedCard(graphics, 47, mouseX, mouseY);
        renderNoteCard(graphics, 80, 52);

        GuidePageRenderUtils.drawScaledCenteredText(
                graphics, this.font, Component.translatable(KEY_FOOTER),
                BookEntryScreen.PAGE_WIDTH / 2, 141, 0.72f, GuidePageRenderUtils.MUTED_INK_COLOR
        );
    }

    private void renderTierDropCard(GuiGraphics graphics, int cardY, int mouseX, int mouseY) {
        int cardX = 3;
        int cardW = BookEntryScreen.PAGE_WIDTH - 6;
        int cardH = 27;
        GuidePageRenderUtils.drawCard(graphics, cardX, cardY, cardW, cardH);

        // Center divider between II -> I and III -> II
        graphics.fill(BookEntryScreen.PAGE_WIDTH / 2, cardY + 5, BookEntryScreen.PAGE_WIDTH / 2 + 1, cardY + cardH - 5, GuidePageRenderUtils.CARD_BORDER);

        renderTierPair(graphics, cardX + 6, cardY + 7, MobEffects.MOVEMENT_SPEED, "II", "I", mouseX, mouseY);
        renderTierPair(graphics, BookEntryScreen.PAGE_WIDTH / 2 + 5, cardY + 7, MobEffects.DAMAGE_BOOST, "III", "II", mouseX, mouseY);
    }

    private void renderTierPair(
            GuiGraphics graphics,
            int x,
            int y,
            Holder<MobEffect> effect,
            String from,
            String to,
            int mouseX,
            int mouseY
    ) {
        GuidePageRenderUtils.drawMobEffectIcon(graphics, effect, x, y, 12, false);
        if (GuidePageRenderUtils.isHovered(mouseX, mouseY, x - 1, y - 1, 14, 14)) {
            this.parentScreen.setTooltip(List.of(effect.value().getDisplayName()));
        }
        GuidePageRenderUtils.drawScaledText(
                graphics, this.font, Component.literal(from),
                x + 15, y + 3, 0.78f, GuidePageRenderUtils.INK_COLOR
        );
        int arrowX = x + 15 + Math.round(this.font.width(from) * 0.78f) + 3;
        GuidePageRenderUtils.drawArrow(graphics, arrowX, y + 4, GuidePageRenderUtils.INK_COLOR);
        GuidePageRenderUtils.drawScaledText(
                graphics, this.font, Component.literal(to),
                arrowX + 10, y + 3, 0.78f, GuidePageRenderUtils.GOLD_LABEL_COLOR
        );
    }

    private void renderRejectedCard(GuiGraphics graphics, int cardY, int mouseX, int mouseY) {
        int cardX = 3;
        int cardW = BookEntryScreen.PAGE_WIDTH - 6;
        int cardH = 27;
        GuidePageRenderUtils.drawCard(graphics, cardX, cardY, cardW, cardH);

        GuidePageRenderUtils.drawCross(graphics, cardX + 5, cardY + 11, GuidePageRenderUtils.CROSS_COLOR);

        // Tier I pill badge
        int pillX = cardX + 13;
        int pillY = cardY + 7;
        graphics.fill(pillX, pillY, pillX + 12, pillY + 12, 0x22A32626);
        GuidePageRenderUtils.drawBorder(graphics, pillX, pillY, 12, 12, GuidePageRenderUtils.CROSS_COLOR);
        GuidePageRenderUtils.drawScaledCenteredText(
                graphics, this.font, Component.literal("I"),
                pillX + 6, pillY + 3, 0.78f, GuidePageRenderUtils.CROSS_COLOR
        );

        renderEffectMini(graphics, MobEffects.HEAL, pillX + 15, pillY, mouseX, mouseY);
        renderEffectMini(graphics, MobEffects.HARM, pillX + 30, pillY, mouseX, mouseY);

        GuidePageRenderUtils.drawScaledText(
                graphics, this.font, Component.translatable(KEY_CANNOT_BIND),
                pillX + 46, cardY + 10, 0.72f, GuidePageRenderUtils.CROSS_COLOR
        );
    }

    private void renderEffectMini(GuiGraphics graphics, Holder<MobEffect> effect, int x, int y, int mouseX, int mouseY) {
        GuidePageRenderUtils.drawMobEffectIcon(graphics, effect, x, y, 12, false);
        if (GuidePageRenderUtils.isHovered(mouseX, mouseY, x - 1, y - 1, 14, 14)) {
            this.parentScreen.setTooltip(List.of(effect.value().getDisplayName()));
        }
    }

    private void renderNoteCard(GuiGraphics graphics, int cardY, int cardH) {
        int cardX = 3;
        int cardW = BookEntryScreen.PAGE_WIDTH - 6;
        GuidePageRenderUtils.drawCard(graphics, cardX, cardY, cardW, cardH);

        float scale = 0.70f;
        int wrapW = Math.round((cardW - 12) / scale);
        List<FormattedCharSequence> lines = this.font.split(Component.translatable(KEY_NOTE), wrapW);
        int lineStep = 8;
        int visibleLines = Math.min(lines.size(), 5);
        int startY = cardY + Math.max(5, (cardH - visibleLines * lineStep) / 2);

        for (int i = 0; i < visibleLines; i++) {
            PoseStack pose = graphics.pose();
            pose.pushPose();
            pose.translate(cardX + 6.0f, startY + i * lineStep, 0.0f);
            pose.scale(scale, scale, 1.0f);
            graphics.drawString(this.font, lines.get(i), 0, 0, GuidePageRenderUtils.INK_COLOR, false);
            pose.popPose();
        }
    }
}
