package nezerx.aspectalchemy.compat.modonomicon;

import com.klikli_dev.modonomicon.client.gui.book.entry.BookEntryScreen;
import com.klikli_dev.modonomicon.client.render.page.BookPageRenderer;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import org.joml.Matrix3x2fStack;

import java.util.List;

public class NeutralizerRulesPageRenderer extends BookPageRenderer<NeutralizerRulesPage> {
    private static final String KEY_IMPURE = "book.aspectalchemy.alchemists_guide.guide.neutralization.rules.impure";
    private static final String KEY_FOOTER = "book.aspectalchemy.alchemists_guide.guide.neutralization.rules.footer";

    private static final ItemStack STAND_STACK = new ItemStack(Items.BREWING_STAND);
    private static final ItemStack POTION_LEFT = PotionContents.createItemStack(Items.POTION, Potions.STRENGTH);
    private static final ItemStack POTION_RIGHT = PotionContents.createItemStack(Items.POTION, Potions.WEAKNESS);
    private static final ItemStack POTION_RESULT = PotionContents.createItemStack(Items.POTION, Potions.WATER);

    public NeutralizerRulesPageRenderer(NeutralizerRulesPage page) { super(page); }

    @Override
    public void render(GuiGraphicsExtractor extractor, int mouseX, int mouseY, float partialTicks) {
        if (this.page.hasTitle()) renderTitle(extractor, this.page.getTitle(), true, BookEntryScreen.PAGE_WIDTH / 2, 0);
        GuidePageRenderUtils.drawDivider(extractor, 12, 12, BookEntryScreen.PAGE_WIDTH - 24);

        renderFlowCard(extractor, mouseX, mouseY);
        renderEquationCard(extractor, 71, mouseX, mouseY);

        int cardX = 3, cardW = BookEntryScreen.PAGE_WIDTH - 6, cardY = 105, cardH = 32;
        GuidePageRenderUtils.drawCard(extractor, cardX, cardY, cardW, cardH);
        GuidePageRenderUtils.drawWrappedText(extractor, this.font, Component.translatable(KEY_IMPURE),
                cardX + 5, cardY + 3, cardW - 10, cardH - 6, 0.68f, 7, 4, GuidePageRenderUtils.INK_COLOR);

        GuidePageRenderUtils.drawScaledCenteredText(extractor, this.font, Component.translatable(KEY_FOOTER),
                BookEntryScreen.PAGE_WIDTH / 2, 141, 0.72f, GuidePageRenderUtils.MUTED_INK_COLOR);
    }

    private void renderFlowCard(GuiGraphicsExtractor extractor, int mouseX, int mouseY) {
        int cardX = 3, cardY = 16, cardW = BookEntryScreen.PAGE_WIDTH - 6, cardH = 50;
        GuidePageRenderUtils.drawCard(extractor, cardX, cardY, cardW, cardH);

        int standSize = 20, standX = (BookEntryScreen.PAGE_WIDTH - standSize) / 2, standY = cardY + 4;
        boolean standHov = GuidePageRenderUtils.isHovered(mouseX, mouseY, standX, standY, standSize, standSize);
        GuidePageRenderUtils.drawSlot(extractor, standX, standY, standSize, standHov, true);
        GuidePageRenderUtils.drawScaledItem(extractor, STAND_STACK, standX, standY, standSize, 0.92f);
        if (standHov) this.parentScreen.setTooltipStack(STAND_STACK);

        int slot = 16, x = (BookEntryScreen.PAGE_WIDTH - (slot * 3 + 24)) / 2, y = cardY + 29;
        renderFlowSlot(extractor, POTION_LEFT, x, y, slot, false, mouseX, mouseY);
        x += slot + 3;
        GuidePageRenderUtils.drawPlus(extractor, x, y + 6, GuidePageRenderUtils.INK_COLOR);
        x += 8;
        renderFlowSlot(extractor, POTION_RIGHT, x, y, slot, false, mouseX, mouseY);
        x += slot + 3;
        GuidePageRenderUtils.drawArrow(extractor, x, y + 6, GuidePageRenderUtils.INK_COLOR);
        x += 10;
        renderFlowSlot(extractor, POTION_RESULT, x, y, slot, true, mouseX, mouseY);
    }

    private void renderFlowSlot(GuiGraphicsExtractor extractor, ItemStack stack, int x, int y, int size, boolean highlight, int mouseX, int mouseY) {
        boolean hov = GuidePageRenderUtils.isHovered(mouseX, mouseY, x, y, size, size);
        GuidePageRenderUtils.drawSlot(extractor, x, y, size, hov, highlight);
        GuidePageRenderUtils.drawScaledItem(extractor, stack, x, y, size, 0.84f);
        if (hov) this.parentScreen.setTooltipStack(stack);
    }

    private void renderEquationCard(GuiGraphicsExtractor extractor, int cardY, int mouseX, int mouseY) {
        int cardX = 3, cardW = BookEntryScreen.PAGE_WIDTH - 6, cardH = 29;
        GuidePageRenderUtils.drawCard(extractor, cardX, cardY, cardW, cardH);

        int slot = 19, x = (BookEntryScreen.PAGE_WIDTH - (slot * 3 + 30)) / 2, y = cardY + 5;
        renderEffectTierSlot(extractor, MobEffects.STRENGTH, "II", x, y, slot, false, mouseX, mouseY);
        x += slot + 4;
        GuidePageRenderUtils.drawMinus(extractor, x, y + 7, GuidePageRenderUtils.INK_COLOR);
        x += 11;
        renderEffectTierSlot(extractor, MobEffects.WEAKNESS, "I", x, y, slot, false, mouseX, mouseY);
        x += slot + 4;
        GuidePageRenderUtils.drawEquals(extractor, x, y + 7, GuidePageRenderUtils.INK_COLOR);
        x += 11;
        renderEffectTierSlot(extractor, MobEffects.STRENGTH, "I", x, y, slot, true, mouseX, mouseY);
    }

    private void renderEffectTierSlot(GuiGraphicsExtractor extractor, Holder<MobEffect> effect, String tier, int x, int y, int size, boolean highlight, int mouseX, int mouseY) {
        boolean hov = GuidePageRenderUtils.isHovered(mouseX, mouseY, x, y, size, size);
        GuidePageRenderUtils.drawSlot(extractor, x, y, size, hov, highlight);
        GuidePageRenderUtils.drawMobEffectIcon(extractor, effect, x + 2, y + 2, size - 4, false);
        int pillW = tier.length() > 1 ? 9 : 6;
        extractor.fill(x + size - pillW - 1, y + size - 7, x + size - 1, y + size - 1, 0xCC1E160E);
        Matrix3x2fStack pose = extractor.pose();
        pose.pushMatrix();
        pose.translate(x + size - pillW, y + size - 6.2f);
        pose.scale(0.62f, 0.62f);
        extractor.text(this.font, tier, 0, 0, 0xFFFFD54A, false);
        pose.popMatrix();
        if (hov) {
            this.parentScreen.setTooltip(List.of(effect.value().getDisplayName().copy().append(" " + tier).withStyle(ChatFormatting.BLUE)));
        }
    }
}
