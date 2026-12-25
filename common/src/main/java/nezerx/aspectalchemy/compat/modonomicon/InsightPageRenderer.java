package nezerx.aspectalchemy.compat.modonomicon;

import com.klikli_dev.modonomicon.client.gui.book.entry.BookEntryScreen;
import com.klikli_dev.modonomicon.client.render.page.BookPageRenderer;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import nezerx.aspectalchemy.init.ModEffects;
import nezerx.aspectalchemy.init.ModItems;

import java.util.ArrayList;
import java.util.List;

public class InsightPageRenderer extends BookPageRenderer<InsightPage> {
    private static final String KEY_TABLE = "book.aspectalchemy.alchemists_guide.guide.discovery.insight.table";
    private static final String KEY_VEIL = "book.aspectalchemy.alchemists_guide.guide.discovery.insight.veil";
    private static final String KEY_FOOTER = "book.aspectalchemy.alchemists_guide.guide.discovery.insight.footer";

    private static final ItemStack TABLE_STACK = new ItemStack(Items.ENCHANTING_TABLE);
    private static final ItemStack GUIDE_STACK = new ItemStack(ModItems.ALCHEMISTS_GUIDE.get());
    private static final Identifier OPEN_EYEBLOSSOM_ID =
            Identifier.withDefaultNamespace("open_eyeblossom");

    private final List<ItemStack> ingredients = buildIngredients();

    public InsightPageRenderer(InsightPage page) {
        super(page);
    }

    private static List<ItemStack> buildIngredients() {
        List<ItemStack> list = new ArrayList<>();
        list.add(new ItemStack(Items.EXPERIENCE_BOTTLE));
        list.add(new ItemStack(Items.GLOW_INK_SAC));
        list.add(new ItemStack(Items.ENDER_EYE));
        BuiltInRegistries.ITEM.getOptional(OPEN_EYEBLOSSOM_ID)
                .ifPresent(item -> list.add(new ItemStack(item)));
        return List.copyOf(list);
    }

    @Override
    public void render(GuiGraphicsExtractor extractor, int mouseX, int mouseY, float partialTicks) {
        if (this.page.hasTitle()) {
            renderTitle(extractor, this.page.getTitle(), true, BookEntryScreen.PAGE_WIDTH / 2, 0);
        }
        GuidePageRenderUtils.drawDivider(extractor, 12, 12, BookEntryScreen.PAGE_WIDTH - 24);

        int cardX = 3;
        int cardW = BookEntryScreen.PAGE_WIDTH - 6;

        // 1. Top hero card: Insight effect sprite + ingredients row (y = 17..65)
        int topY = 17;
        int topH = 48;
        GuidePageRenderUtils.drawCard(extractor, cardX, topY, cardW, topH);

        Holder<MobEffect> insight = ModEffects.getInsightHolder().orElse(null);
        if (insight != null) {
            int ix = (BookEntryScreen.PAGE_WIDTH - 18) / 2;
            int iy = topY + 5;
            GuidePageRenderUtils.drawMobEffectIcon(extractor, insight, ix, iy, 18, true);
            if (GuidePageRenderUtils.isHovered(mouseX, mouseY, ix, iy, 18, 18)) {
                this.parentScreen.setTooltip(List.of(insight.value().getDisplayName()));
            }
        }

        int slot = 16;
        int step = 20;
        int totalW = (this.ingredients.size() - 1) * step + slot;
        int startX = (BookEntryScreen.PAGE_WIDTH - totalW) / 2;
        int ingY = topY + 27;
        for (int i = 0; i < this.ingredients.size(); i++) {
            ItemStack st = this.ingredients.get(i);
            int sx = startX + i * step;
            boolean hov = GuidePageRenderUtils.isHovered(mouseX, mouseY, sx, ingY, slot, slot);
            GuidePageRenderUtils.drawSlot(extractor, sx, ingY, slot, hov, false);
            GuidePageRenderUtils.drawScaledItem(extractor, st, sx, ingY, slot, 0.78f);
            if (hov) {
                this.parentScreen.setTooltipStack(st);
            }
        }

        GuidePageRenderUtils.drawDownArrow(extractor, BookEntryScreen.PAGE_WIDTH / 2 - 2, 67, GuidePageRenderUtils.GOLD_LABEL_COLOR);

        // 2. Dual benefit cards (y = 76..134)
        int halfW = (cardW - 4) / 2;
        drawBenefitCard(extractor, mouseX, mouseY, cardX, 76, halfW, 58, TABLE_STACK, KEY_TABLE);
        drawBenefitCard(extractor, mouseX, mouseY, cardX + halfW + 4, 76, halfW, 58, GUIDE_STACK, KEY_VEIL);

        GuidePageRenderUtils.drawScaledCenteredText(
                extractor, this.font, Component.translatable(KEY_FOOTER),
                BookEntryScreen.PAGE_WIDTH / 2, 141, 0.72f, GuidePageRenderUtils.MUTED_INK_COLOR
        );
    }

    private void drawBenefitCard(GuiGraphicsExtractor extractor, int mouseX, int mouseY, int x, int y, int w, int h, ItemStack stack, String key) {
        GuidePageRenderUtils.drawCard(extractor, x, y, w, h);
        int sx = x + (w - 20) / 2;
        int sy = y + 6;
        boolean hov = GuidePageRenderUtils.isHovered(mouseX, mouseY, sx, sy, 20, 20);
        GuidePageRenderUtils.drawSlot(extractor, sx, sy, 20, hov, true);
        GuidePageRenderUtils.drawScaledItem(extractor, stack, sx, sy, 20, 0.95f);
        if (hov) {
            this.parentScreen.setTooltipStack(stack);
        }
        var lines = this.font.split(Component.translatable(key), 70);
        int maxLines = Math.min(lines.size(), 3);
        for (int i = 0; i < maxLines; i++) {
            var line = lines.get(i);
            float lw = this.font.width(line) * 0.68f;
            var pose = extractor.pose();
            pose.pushMatrix();
            pose.translate(x + (w - lw) / 2.0f, y + 31 + i * 7.5f);
            pose.scale(0.68f, 0.68f);
            extractor.text(this.font, line, 0, 0, GuidePageRenderUtils.INK_COLOR, false);
            pose.popMatrix();
        }
    }
}
