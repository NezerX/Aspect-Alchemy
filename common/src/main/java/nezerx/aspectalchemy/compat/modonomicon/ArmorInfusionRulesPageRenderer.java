package nezerx.aspectalchemy.compat.modonomicon;

import com.klikli_dev.modonomicon.client.gui.book.entry.BookEntryScreen;
import com.klikli_dev.modonomicon.client.render.page.BookPageRenderer;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffects;

import java.util.List;

public class ArmorInfusionRulesPageRenderer extends BookPageRenderer<ArmorInfusionRulesPage> {
    private static final String KEY_CANNOT_BIND = "book.aspectalchemy.alchemists_guide.guide.armor_infusion.rules.cannot_bind";
    private static final String KEY_NOTE = "book.aspectalchemy.alchemists_guide.guide.armor_infusion.rules.note";
    private static final String KEY_FOOTER = "book.aspectalchemy.alchemists_guide.guide.armor_infusion.rules.footer";

    public ArmorInfusionRulesPageRenderer(ArmorInfusionRulesPage page) { super(page); }

    @Override
    public void render(GuiGraphicsExtractor extractor, int mouseX, int mouseY, float partialTicks) {
        if (this.page.hasTitle()) renderTitle(extractor, this.page.getTitle(), true, BookEntryScreen.PAGE_WIDTH / 2, 0);
        GuidePageRenderUtils.drawDivider(extractor, 12, 12, BookEntryScreen.PAGE_WIDTH - 24);

        renderTierDropCard(extractor, 17, mouseX, mouseY);
        renderRejectedCard(extractor, 47, mouseX, mouseY);

        int cardX = 3, cardW = BookEntryScreen.PAGE_WIDTH - 6, cardY = 80, cardH = 52;
        GuidePageRenderUtils.drawCard(extractor, cardX, cardY, cardW, cardH);
        GuidePageRenderUtils.drawWrappedText(extractor, this.font, Component.translatable(KEY_NOTE),
                cardX + 6, cardY + 4, cardW - 12, cardH - 8, 0.70f, 8, 5, GuidePageRenderUtils.INK_COLOR);

        GuidePageRenderUtils.drawScaledCenteredText(extractor, this.font, Component.translatable(KEY_FOOTER),
                BookEntryScreen.PAGE_WIDTH / 2, 141, 0.72f, GuidePageRenderUtils.MUTED_INK_COLOR);
    }

    private void renderTierDropCard(GuiGraphicsExtractor extractor, int cardY, int mouseX, int mouseY) {
        int cardX = 3, cardW = BookEntryScreen.PAGE_WIDTH - 6, cardH = 27;
        GuidePageRenderUtils.drawCard(extractor, cardX, cardY, cardW, cardH);
        extractor.fill(BookEntryScreen.PAGE_WIDTH / 2, cardY + 5, BookEntryScreen.PAGE_WIDTH / 2 + 1, cardY + cardH - 5, GuidePageRenderUtils.CARD_BORDER);
        renderTierPair(extractor, cardX + 6, cardY + 7, MobEffects.SPEED, "II", "I", mouseX, mouseY);
        renderTierPair(extractor, BookEntryScreen.PAGE_WIDTH / 2 + 5, cardY + 7, MobEffects.STRENGTH, "III", "II", mouseX, mouseY);
    }

    private void renderTierPair(GuiGraphicsExtractor extractor, int x, int y, Holder<MobEffect> effect, String from, String to, int mouseX, int mouseY) {
        GuidePageRenderUtils.drawMobEffectIcon(extractor, effect, x, y, 12, false);
        if (GuidePageRenderUtils.isHovered(mouseX, mouseY, x - 1, y - 1, 14, 14)) {
            this.parentScreen.setTooltip(List.of(effect.value().getDisplayName()));
        }
        GuidePageRenderUtils.drawScaledText(extractor, this.font, Component.literal(from), x + 15, y + 3, 0.78f, GuidePageRenderUtils.INK_COLOR);
        int arrowX = x + 15 + Math.round(this.font.width(from) * 0.78f) + 3;
        GuidePageRenderUtils.drawArrow(extractor, arrowX, y + 4, GuidePageRenderUtils.INK_COLOR);
        GuidePageRenderUtils.drawScaledText(extractor, this.font, Component.literal(to), arrowX + 10, y + 3, 0.78f, GuidePageRenderUtils.GOLD_LABEL_COLOR);
    }

    private void renderRejectedCard(GuiGraphicsExtractor extractor, int cardY, int mouseX, int mouseY) {
        int cardX = 3, cardW = BookEntryScreen.PAGE_WIDTH - 6, cardH = 27;
        GuidePageRenderUtils.drawCard(extractor, cardX, cardY, cardW, cardH);
        GuidePageRenderUtils.drawCross(extractor, cardX + 5, cardY + 11, GuidePageRenderUtils.CROSS_COLOR);
        int pillX = cardX + 13, pillY = cardY + 7;
        extractor.fill(pillX, pillY, pillX + 12, pillY + 12, 0x22A32626);
        GuidePageRenderUtils.drawBorder(extractor, pillX, pillY, 12, 12, GuidePageRenderUtils.CROSS_COLOR);
        GuidePageRenderUtils.drawScaledCenteredText(extractor, this.font, Component.literal("I"), pillX + 6, pillY + 3, 0.78f, GuidePageRenderUtils.CROSS_COLOR);

        renderEffectMini(extractor, MobEffects.INSTANT_HEALTH, pillX + 15, pillY, mouseX, mouseY);
        renderEffectMini(extractor, MobEffects.INSTANT_DAMAGE, pillX + 30, pillY, mouseX, mouseY);
        GuidePageRenderUtils.drawScaledText(extractor, this.font, Component.translatable(KEY_CANNOT_BIND), pillX + 46, cardY + 10, 0.72f, GuidePageRenderUtils.CROSS_COLOR);
    }

    private void renderEffectMini(GuiGraphicsExtractor extractor, Holder<MobEffect> effect, int x, int y, int mouseX, int mouseY) {
        GuidePageRenderUtils.drawMobEffectIcon(extractor, effect, x, y, 12, false);
        if (GuidePageRenderUtils.isHovered(mouseX, mouseY, x - 1, y - 1, 14, 14)) {
            this.parentScreen.setTooltip(List.of(effect.value().getDisplayName()));
        }
    }
}
