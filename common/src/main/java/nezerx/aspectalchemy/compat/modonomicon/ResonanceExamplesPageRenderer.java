package nezerx.aspectalchemy.compat.modonomicon;

import com.klikli_dev.modonomicon.client.gui.book.entry.BookEntryScreen;
import com.klikli_dev.modonomicon.client.render.page.BookPageRenderer;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import nezerx.aspectalchemy.alchemy.GuideExampleRecipes;
import nezerx.aspectalchemy.data.AspectAlchemyData;
import nezerx.aspectalchemy.network.DiscoverGuideExamplePayload;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Client-side renderer for {@link ResonanceExamplesPage}.
 * Displays three real brewing examples (Tier I, Tier II, Tier III) sourced from
 * {@link GuideExampleRecipes}, requesting discovery unlock of the Tier I starter pair
 * exactly once when the page opens (never in {@code render()}).
 */
public class ResonanceExamplesPageRenderer extends BookPageRenderer<ResonanceExamplesPage> {
    private static final String KEY_TIER_1 = "book.aspectalchemy.alchemists_guide.guide.intro.examples.tier1";
    private static final String KEY_TIER_2 = "book.aspectalchemy.alchemists_guide.guide.intro.examples.tier2";
    private static final String KEY_TIER_3 = "book.aspectalchemy.alchemists_guide.guide.intro.examples.tier3";
    private static final String KEY_SHARED = "book.aspectalchemy.alchemists_guide.guide.intro.examples.shared";
    private static final String KEY_FOOTER = "book.aspectalchemy.alchemists_guide.guide.intro.examples.footer";

    private int cachedGeneration = -1;
    private GuideExampleRecipes.ExampleBrew tier1;
    private GuideExampleRecipes.ExampleBrew tier2;
    private GuideExampleRecipes.ExampleBrew tier3;
    private Set<ResourceLocation> tier1SharedEffects = Set.of();

    public ResonanceExamplesPageRenderer(ResonanceExamplesPage page) {
        super(page);
    }

    @Override
    public void onBeginDisplayPage(BookEntryScreen parentScreen, int left, int top) {
        super.onBeginDisplayPage(parentScreen, left, top);
        ensureExamplesFresh();
        if (this.mc != null && this.mc.player != null) {
            DiscoverGuideExamplePayload.requestUnlockTier1Examples();
        }
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTicks) {
        ensureExamplesFresh();

        boolean hasTitle = this.page.hasTitle();
        if (hasTitle) {
            renderTitle(graphics, this.page.getTitle(), true, BookEntryScreen.PAGE_WIDTH / 2, 0);
        }

        renderTier1Card(graphics, mouseX, mouseY);
        renderCompactCard(graphics, 64, KEY_TIER_2, this.tier2, false, mouseX, mouseY);
        renderCompactCard(graphics, 102, KEY_TIER_3, this.tier3, true, mouseX, mouseY);

        GuidePageRenderUtils.drawScaledCenteredText(
                graphics, this.font, Component.translatable(KEY_FOOTER),
                BookEntryScreen.PAGE_WIDTH / 2, 140, 0.72f, GuidePageRenderUtils.MUTED_INK_COLOR
        );
    }

    private void renderTier1Card(GuiGraphics graphics, int mouseX, int mouseY) {
        int cardX = 3;
        int cardY = 17;
        int cardW = BookEntryScreen.PAGE_WIDTH - 6;
        int cardH = 43;
        GuidePageRenderUtils.drawCard(graphics, cardX, cardY, cardW, cardH);

        GuidePageRenderUtils.drawScaledText(
                graphics, this.font, Component.translatable(KEY_TIER_1),
                cardX + 4, cardY + 3, 0.74f, GuidePageRenderUtils.GOLD_LABEL_COLOR
        );

        int slot = 16;
        int itemY = cardY + 11;
        int ing0X = cardX + 16;
        int ing1X = cardX + 48;
        int arrowX = cardX + 74;
        int resX = cardX + 89;

        List<Item> ings = this.tier1.ingredients();
        if (ings.size() > 0) {
            Item item0 = ings.get(0);
            ItemStack stack0 = new ItemStack(item0);
            boolean hov0 = GuidePageRenderUtils.isHovered(mouseX, mouseY, ing0X, itemY, slot, slot);
            GuidePageRenderUtils.drawSlot(graphics, ing0X, itemY, slot, hov0, false);
            GuidePageRenderUtils.drawScaledItem(graphics, stack0, ing0X, itemY, slot, 0.82f);
            if (hov0) {
                this.parentScreen.setTooltip(GuidePageRenderUtils.buildUnfoggedAspectTooltip(item0));
            }
            renderAspectIconStrip(graphics, this.tier1.ingredientAspects().get(0), ing0X + slot / 2, itemY + slot + 2, mouseX, mouseY);
        }

        GuidePageRenderUtils.drawPlus(graphics, ing0X + slot + 5, itemY + 6, GuidePageRenderUtils.INK_COLOR);

        if (ings.size() > 1) {
            Item item1 = ings.get(1);
            ItemStack stack1 = new ItemStack(item1);
            boolean hov1 = GuidePageRenderUtils.isHovered(mouseX, mouseY, ing1X, itemY, slot, slot);
            GuidePageRenderUtils.drawSlot(graphics, ing1X, itemY, slot, hov1, false);
            GuidePageRenderUtils.drawScaledItem(graphics, stack1, ing1X, itemY, slot, 0.82f);
            if (hov1) {
                this.parentScreen.setTooltip(GuidePageRenderUtils.buildUnfoggedAspectTooltip(item1));
            }
            renderAspectIconStrip(graphics, this.tier1.ingredientAspects().get(1), ing1X + slot / 2, itemY + slot + 2, mouseX, mouseY);
        }

        GuidePageRenderUtils.drawArrow(graphics, arrowX - 1, itemY + 6, GuidePageRenderUtils.INK_COLOR);

        ItemStack result = this.tier1.potionStack();
        int resSize = 18;
        boolean resHov = GuidePageRenderUtils.isHovered(mouseX, mouseY, resX, itemY - 1, resSize, resSize);
        GuidePageRenderUtils.drawSlot(graphics, resX, itemY - 1, resSize, resHov, true);
        GuidePageRenderUtils.drawScaledItem(graphics, result, resX, itemY - 1, resSize, 0.90f);
        if (resHov) {
            this.parentScreen.setTooltipStack(result);
        }
    }

    private void renderAspectIconStrip(
            GuiGraphics graphics,
            List<AspectAlchemyData.AspectEntry> aspects,
            int centerX,
            int y,
            int mouseX,
            int mouseY
    ) {
        if (aspects.isEmpty()) {
            return;
        }
        int iconSize = 9;
        int step = 11;
        int count = Math.min(aspects.size(), 3);
        int totalW = (count - 1) * step + iconSize;
        int startX = centerX - totalW / 2;
        for (int i = 0; i < count; i++) {
            Holder<MobEffect> holder = aspects.get(i).effect();
            ResourceLocation effId = BuiltInRegistries.MOB_EFFECT.getKey(holder.value());
            boolean shared = effId != null && this.tier1SharedEffects.contains(effId);
            int ix = startX + i * step;
            GuidePageRenderUtils.drawMobEffectIcon(graphics, holder, ix, y, iconSize, shared);
            if (GuidePageRenderUtils.isHovered(mouseX, mouseY, ix - 1, y - 1, iconSize + 2, iconSize + 2)) {
                Component line = holder.value().getDisplayName().copy()
                        .withStyle(shared ? ChatFormatting.GOLD : ChatFormatting.GRAY);
                if (shared) {
                    this.parentScreen.setTooltip(List.of(
                            line,
                            Component.translatable(KEY_SHARED).withStyle(ChatFormatting.YELLOW)
                    ));
                } else {
                    this.parentScreen.setTooltip(List.of(line));
                }
            }
        }
    }

    private void renderCompactCard(
            GuiGraphics graphics,
            int cardY,
            String labelKey,
            GuideExampleRecipes.ExampleBrew example,
            boolean highlightRare,
            int mouseX,
            int mouseY
    ) {
        int cardX = 3;
        int cardW = BookEntryScreen.PAGE_WIDTH - 6;
        int cardH = 34;
        GuidePageRenderUtils.drawCard(graphics, cardX, cardY, cardW, cardH);

        GuidePageRenderUtils.drawScaledText(
                graphics, this.font, Component.translatable(labelKey),
                cardX + 4, cardY + 3, 0.74f, GuidePageRenderUtils.GOLD_LABEL_COLOR
        );

        int slot = 16;
        int itemY = cardY + 13;
        int x = cardX + 7;
        List<Item> ings = example.ingredients();

        for (int i = 0; i < 3; i++) {
            Item item = i < ings.size() ? ings.get(i) : null;
            ItemStack stack = item != null ? new ItemStack(item) : ItemStack.EMPTY;
            boolean isRare = highlightRare && item != null && item == example.rareIngredient();
            boolean hov = !stack.isEmpty() && GuidePageRenderUtils.isHovered(mouseX, mouseY, x, itemY, slot, slot);
            GuidePageRenderUtils.drawSlot(graphics, x, itemY, slot, hov, isRare);
            GuidePageRenderUtils.drawScaledItem(graphics, stack, x, itemY, slot, 0.82f);
            if (isRare) {
                drawDoubleBadge(graphics, x, itemY);
            }
            if (hov) {
                this.parentScreen.setTooltipStack(stack);
            }
            x += slot;
            if (i < 2) {
                GuidePageRenderUtils.drawPlus(graphics, x + 2, itemY + 6, GuidePageRenderUtils.INK_COLOR);
                x += 9;
            }
        }

        GuidePageRenderUtils.drawArrow(graphics, x + 3, itemY + 6, GuidePageRenderUtils.INK_COLOR);
        int resX = x + 13;
        int resSize = 18;
        ItemStack result = example.potionStack();
        boolean resHov = GuidePageRenderUtils.isHovered(mouseX, mouseY, resX, itemY - 1, resSize, resSize);
        GuidePageRenderUtils.drawSlot(graphics, resX, itemY - 1, resSize, resHov, true);
        GuidePageRenderUtils.drawScaledItem(graphics, result, resX, itemY - 1, resSize, 0.90f);
        if (resHov) {
            this.parentScreen.setTooltipStack(result);
        }
    }

    private void drawDoubleBadge(GuiGraphics graphics, int slotX, int slotY) {
        // Place cleanly inside bottom-right of slot with a subtle dark backing pill so it never clips.
        PoseStack pose = graphics.pose();
        pose.pushPose();
        pose.translate(0.0f, 0.0f, 300.0f);
        graphics.fill(slotX + 5, slotY + 8, slotX + 15, slotY + 15, 0xCC1E160E);
        pose.translate(slotX + 6.2f, slotY + 9.0f, 1.0f);
        pose.scale(0.68f, 0.68f, 1.0f);
        graphics.drawString(this.font, "\u00D72", 0, 0, 0xFFFFD54A, false);
        pose.popPose();
    }

    private void ensureExamplesFresh() {
        int gen = AspectAlchemyData.getGeneration();
        if (this.cachedGeneration == gen && this.tier1 != null) {
            return;
        }
        this.cachedGeneration = gen;
        this.tier1 = GuideExampleRecipes.tier1();
        this.tier2 = GuideExampleRecipes.tier2();
        this.tier3 = GuideExampleRecipes.tier3();

        Map<ResourceLocation, Integer> itemCounts = new HashMap<>();
        for (List<AspectAlchemyData.AspectEntry> list : this.tier1.ingredientAspects()) {
            Set<ResourceLocation> seenInItem = new HashSet<>();
            for (AspectAlchemyData.AspectEntry entry : list) {
                ResourceLocation id = BuiltInRegistries.MOB_EFFECT.getKey(entry.effect().value());
                if (id != null && seenInItem.add(id)) {
                    itemCounts.merge(id, 1, Integer::sum);
                }
            }
        }
        Set<ResourceLocation> shared = new HashSet<>();
        for (Map.Entry<ResourceLocation, Integer> e : itemCounts.entrySet()) {
            if (e.getValue() >= 2) {
                shared.add(e.getKey());
            }
        }
        this.tier1SharedEffects = Set.copyOf(shared);
    }
}
