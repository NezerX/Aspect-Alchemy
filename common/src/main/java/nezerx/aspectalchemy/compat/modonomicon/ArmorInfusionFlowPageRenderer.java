package nezerx.aspectalchemy.compat.modonomicon;

import com.klikli_dev.modonomicon.client.gui.book.entry.BookEntryScreen;
import com.klikli_dev.modonomicon.client.render.page.BookPageRenderer;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import nezerx.aspectalchemy.alchemy.AlchemyConstants;
import nezerx.aspectalchemy.alchemy.AlchemyEngine;
import nezerx.aspectalchemy.alchemy.GuideExampleRecipes;
import nezerx.aspectalchemy.data.AspectAlchemyData;
import nezerx.aspectalchemy.item.PotionStackAdapter;
import nezerx.aspectalchemy.util.RomanNumerals;

import java.util.ArrayList;
import java.util.List;

/**
 * Client-side renderer for {@link ArmorInfusionFlowPage} on Minecraft 26.4.
 * Showcases the three dyeable/infusible armor pieces ({@code leather_chestplate},
 * {@code leather_horse_armor}, and {@code wolf_armor}).
 */
public class ArmorInfusionFlowPageRenderer extends BookPageRenderer<ArmorInfusionFlowPage> {
    private static final String KEY_ELIGIBLE = "book.aspectalchemy.alchemists_guide.guide.armor_infusion.flow.eligible";
    private static final String KEY_FOOTER = "book.aspectalchemy.alchemists_guide.guide.armor_infusion.flow.footer";

    private static final ItemStack CAULDRON_STACK = new ItemStack(Items.CAULDRON);
    private static final List<ItemStack> ELIGIBLE_GEAR = List.of(
            new ItemStack(Items.LEATHER_CHESTPLATE),
            new ItemStack(Items.LEATHER_HORSE_ARMOR),
            new ItemStack(Items.WOLF_ARMOR)
    );

    private int cachedGeneration = -1;
    private List<GuideExampleRecipes.ExampleBrew> eligibleBrews = List.of();

    public ArmorInfusionFlowPageRenderer(ArmorInfusionFlowPage page) { super(page); }

    @Override
    public void onBeginDisplayPage(BookEntryScreen parentScreen, int left, int top) {
        super.onBeginDisplayPage(parentScreen, left, top);
        ensureBrewsFresh();
    }

    @Override
    public void render(GuiGraphicsExtractor extractor, int mouseX, int mouseY, float partialTicks) {
        ensureBrewsFresh();
        if (this.page.hasTitle()) renderTitle(extractor, this.page.getTitle(), true, BookEntryScreen.PAGE_WIDTH / 2, 0);
        GuidePageRenderUtils.drawDivider(extractor, 12, 12, BookEntryScreen.PAGE_WIDTH - 24);

        int ticks = this.parentScreen != null ? this.parentScreen.getTicksInBook() : 0;
        GuideExampleRecipes.ExampleBrew active = this.eligibleBrews.isEmpty() ? null : this.eligibleBrews.get((ticks / 40) % this.eligibleBrews.size());
        ItemStack baseGear = ELIGIBLE_GEAR.get((ticks / 40) % ELIGIBLE_GEAR.size());

        int rgb = (active != null && !active.isEmpty()) ? (active.result().waterColor() & 0x00FFFFFF) : AlchemyConstants.DEFAULT_WATER_COLOR;
        List<MobEffectInstance> infusedEffects = (active != null && !active.isEmpty())
                ? AlchemyEngine.computeArmorInfusionEffects(active.result().activeEffects()) : List.of();
        ItemStack infusedStack = infusedEffects.isEmpty()
                ? PotionStackAdapter.applyArmorDye(baseGear, rgb)
                : PotionStackAdapter.infuseArmor(baseGear, infusedEffects, rgb);

        int cardX = 3, cardY = 17, cardW = BookEntryScreen.PAGE_WIDTH - 6, cardH = 70;
        GuidePageRenderUtils.drawCard(extractor, cardX, cardY, cardW, cardH);

        int gearSize = 18, gearX = 29, gearY = cardY + 4 + (ticks / 8) % 2;
        boolean hovBase = GuidePageRenderUtils.isHovered(mouseX, mouseY, gearX, gearY, gearSize, gearSize);
        GuidePageRenderUtils.drawSlot(extractor, gearX, gearY, gearSize, hovBase, false);
        GuidePageRenderUtils.drawScaledItem(extractor, baseGear, gearX, gearY, gearSize, 0.90f);
        if (hovBase) this.parentScreen.setTooltipStack(baseGear);

        GuidePageRenderUtils.drawDownArrow(extractor, 36, cardY + 24, GuidePageRenderUtils.INK_COLOR);
        int dropY = cardY + 30 + (ticks % 4);
        extractor.fill(37, dropY, 39, dropY + 2, 0xFF000000 | rgb);

        int caulSize = 36, caulCX = 38, caulCY = cardY + 50;
        float yaw = 38.0f + (float) Math.sin(ticks * 0.05) * 6.0f;
        GuidePageRenderUtils.drawTintedCauldron3D(extractor, this.parentScreen, this.left, this.top, caulCX, caulCY, caulSize, 0xEC000000 | rgb, yaw, -28.0f, false);
        if (GuidePageRenderUtils.isHovered(mouseX, mouseY, caulCX - caulSize / 2, caulCY - caulSize / 2, caulSize, caulSize)) {
            this.parentScreen.setTooltipStack(CAULDRON_STACK);
        }

        GuidePageRenderUtils.drawArrow(extractor, 62, caulCY - 2, GuidePageRenderUtils.INK_COLOR);

        int resSize = 24, resX = 75, resY = caulCY - resSize / 2;
        boolean hovRes = GuidePageRenderUtils.isHovered(mouseX, mouseY, resX, resY, resSize, resSize);
        GuidePageRenderUtils.drawSlot(extractor, resX, resY, resSize, hovRes, true);
        GuidePageRenderUtils.drawScaledItem(extractor, infusedStack, resX, resY, resSize, 1.15f);
        if (hovRes) this.parentScreen.setTooltip(buildInfusedTooltip(baseGear, infusedEffects));

        int eligY = 93, eligH = 41;
        GuidePageRenderUtils.drawCard(extractor, cardX, eligY, cardW, eligH);
        GuidePageRenderUtils.drawScaledCenteredText(extractor, this.font, Component.translatable(KEY_ELIGIBLE),
                BookEntryScreen.PAGE_WIDTH / 2, eligY + 4, 0.74f, GuidePageRenderUtils.GOLD_LABEL_COLOR);

        int slot = 18, step = 22;
        int startX = (BookEntryScreen.PAGE_WIDTH - ((ELIGIBLE_GEAR.size() - 1) * step + slot)) / 2;
        int sy = eligY + 16;
        for (int i = 0; i < ELIGIBLE_GEAR.size(); i++) {
            ItemStack stack = ELIGIBLE_GEAR.get(i);
            int sx = startX + i * step;
            boolean hov = GuidePageRenderUtils.isHovered(mouseX, mouseY, sx, sy, slot, slot);
            GuidePageRenderUtils.drawSlot(extractor, sx, sy, slot, hov, false);
            GuidePageRenderUtils.drawScaledItem(extractor, stack, sx, sy, slot, 0.90f);
            if (hov) this.parentScreen.setTooltipStack(stack);
        }

        GuidePageRenderUtils.drawScaledCenteredText(extractor, this.font, Component.translatable(KEY_FOOTER),
                BookEntryScreen.PAGE_WIDTH / 2, 141, 0.72f, GuidePageRenderUtils.MUTED_INK_COLOR);
    }

    private static List<Component> buildInfusedTooltip(ItemStack baseGear, List<MobEffectInstance> infusedEffects) {
        List<Component> lines = new ArrayList<>();
        lines.add(baseGear.getHoverName().copy().withStyle(s -> s.withColor(0xFFAA00)));
        if (!infusedEffects.isEmpty()) {
            lines.add(Component.translatable("tooltip.aspectalchemy.infused_effects").withStyle(ChatFormatting.GOLD));
            for (MobEffectInstance eff : infusedEffects) {
                lines.add(Component.literal("- ").append(eff.getEffect().value().getDisplayName())
                        .append(" " + RomanNumerals.format(eff.getAmplifier() + 1)).withStyle(ChatFormatting.BLUE));
            }
        }
        return lines;
    }

    private void ensureBrewsFresh() {
        int gen = AspectAlchemyData.getGeneration();
        if (this.cachedGeneration == gen && !this.eligibleBrews.isEmpty()) return;
        this.cachedGeneration = gen;
        this.eligibleBrews = List.of(GuideExampleRecipes.tier2(), GuideExampleRecipes.tier3());
    }
}
