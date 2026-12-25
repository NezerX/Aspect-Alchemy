package nezerx.aspectalchemy.compat.modonomicon;

import com.klikli_dev.modonomicon.client.gui.book.entry.BookEntryScreen;
import com.klikli_dev.modonomicon.client.render.page.BookPageRenderer;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import nezerx.aspectalchemy.client.CatalogHoverState;
import nezerx.aspectalchemy.client.ClientDiscoveryCache;
import nezerx.aspectalchemy.data.AspectAlchemyData;
import nezerx.aspectalchemy.util.RomanNumerals;
import org.jetbrains.annotations.Nullable;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Client-side Modonomicon 26.4 renderer for {@link EffectCatalogPage}.
 * Left half shows discovered {@link MobEffect} icons (5x5 grid with gold selection highlight);
 * right half shows discovered ingredients carrying the selected effect with power badges,
 * unseen {@code !} badges, and {@link CatalogHoverState} forwarding.
 */
public class EffectCatalogPageRenderer extends BookPageRenderer<EffectCatalogPage> {
    private static final int COLUMNS = 5;
    private static final int ROWS = 5;
    private static final int ITEMS_PER_HALF = COLUMNS * ROWS;
    private static final int SLOT_SIZE = 18;
    private static final int GAP = 3;
    private static final int CELL_STEP = SLOT_SIZE + GAP;
    private static final int GRID_WIDTH = COLUMNS * SLOT_SIZE + (COLUMNS - 1) * GAP; // 102
    private static final int START_X = (BookEntryScreen.PAGE_WIDTH - GRID_WIDTH) / 2; // 11
    private static final int START_Y = 20;
    private static final int NAV_Y = 132;
    private static final int NAV_WIDTH = 18;
    private static final int NAV_HEIGHT = 14;

    private static WeakReference<BookEntryScreen> activeScreen = new WeakReference<>(null);
    private static int cachedGeneration = -1;
    private static int cachedDiscoveryVersion = -1;
    private static List<EffectEntry> cachedEffects = List.of();
    private static Map<Identifier, List<IngredientEntry>> cachedIngredientsByEffect = Map.of();
    private static @Nullable Identifier selectedEffectId = null;
    private static int leftPageIndex = 0;
    private static int rightPageIndex = 0;

    private record EffectEntry(Identifier id, Holder<MobEffect> effect, int ingredientCount) {}

    private record IngredientEntry(Item item, Identifier itemId, ItemStack stack, int power) {}

    private Button prevButton;
    private Button nextButton;
    private Button toggleButton;

    public EffectCatalogPageRenderer(EffectCatalogPage page) {
        super(page);
    }

    @Override
    public void onBeginDisplayPage(BookEntryScreen parentScreen, int left, int top) {
        super.onBeginDisplayPage(parentScreen, left, top);
        if (!GuideSpreadBakery.isBaking() && activeScreen.get() != parentScreen) {
            activeScreen = new WeakReference<>(parentScreen);
            cachedGeneration = -1;
            cachedDiscoveryVersion = -1;
        }
        ensureCacheFresh();

        this.prevButton = Button.builder(Component.literal("<"), b -> {
            if (!this.page.isRightHalf()) {
                if (leftPageIndex > 0) leftPageIndex--;
            } else {
                if (rightPageIndex > 0) rightPageIndex--;
            }
            updateButtons();
        }).bounds(START_X, NAV_Y, NAV_WIDTH, NAV_HEIGHT).build();

        this.nextButton = Button.builder(Component.literal(">"), b -> {
            if (!this.page.isRightHalf()) {
                if (leftPageIndex < getTotalEffectPages() - 1) leftPageIndex++;
            } else {
                if (rightPageIndex < getTotalIngredientPages() - 1) rightPageIndex++;
            }
            updateButtons();
        }).bounds(START_X + GRID_WIDTH - NAV_WIDTH, NAV_Y, NAV_WIDTH, NAV_HEIGHT).build();

        addButton(this.prevButton);
        addButton(this.nextButton);

        if (this.page.isRightHalf()) {
            this.toggleButton = new GuideCatalogToggleButton(
                    new ItemStack(Items.SUGAR),
                    Component.translatable("book.aspectalchemy.alchemists_guide.guide.catalog.switch_to_ingredients"),
                    GuideCatalogToggleButton.LIST_ENTRY_ID
            );
            addButton(this.toggleButton);
        }

        updateButtons();
    }

    @Override
    public void onEndDisplayPage(BookEntryScreen parentScreen) {
        if (!GuideSpreadBakery.isBaking()) {
            CatalogHoverState.clearHalf(parentScreen, this.page.isRightHalf());
        }
        super.onEndDisplayPage(parentScreen);
    }

    @Override
    public void render(GuiGraphicsExtractor extractor, int mouseX, int mouseY, float partialTicks) {
        ensureCacheFresh();
        updateButtons();

        if (!this.page.isRightHalf()) {
            renderLeftEffectsHalf(extractor, mouseX, mouseY);
        } else {
            renderRightIngredientsHalf(extractor, mouseX, mouseY);
        }
    }

    private void renderLeftEffectsHalf(GuiGraphicsExtractor extractor, int mouseX, int mouseY) {
        if (this.page.hasTitle()) {
            renderTitle(extractor, this.page.getTitle(), true, BookEntryScreen.PAGE_WIDTH / 2, 0);
        }
        GuidePageRenderUtils.drawDivider(extractor, 12, 12, BookEntryScreen.PAGE_WIDTH - 24);

        if (cachedEffects.isEmpty()) {
            GuidePageRenderUtils.drawWrappedText(
                    extractor, this.font,
                    Component.translatable("book.aspectalchemy.alchemists_guide.guide.effects.empty"),
                    8, 56, BookEntryScreen.PAGE_WIDTH - 16, 48, 0.78f, 9, 4,
                    GuidePageRenderUtils.MUTED_INK_COLOR
            );
            return;
        }

        int start = leftPageIndex * ITEMS_PER_HALF;
        int end = Math.min(start + ITEMS_PER_HALF, cachedEffects.size());
        for (int i = start; i < end; i++) {
            EffectEntry entry = cachedEffects.get(i);
            int localSlot = i - start;
            int col = localSlot % COLUMNS;
            int row = localSlot / COLUMNS;

            int frameX = START_X + col * CELL_STEP;
            int frameY = START_Y + row * CELL_STEP;
            boolean selected = entry.id().equals(selectedEffectId);
            boolean hovered = GuidePageRenderUtils.isHovered(mouseX, mouseY, frameX, frameY, SLOT_SIZE, SLOT_SIZE);

            GuidePageRenderUtils.drawSlot(extractor, frameX, frameY, SLOT_SIZE, hovered, selected);
            GuidePageRenderUtils.drawMobEffectIcon(extractor, entry.effect(), frameX + 2, frameY + 2, 14, selected);

            if (hovered) {
                this.parentScreen.setTooltip(List.of(
                        entry.effect().value().getDisplayName().copy().withStyle(s -> s.withColor(0xFFAA00)),
                        Component.translatable(
                                "book.aspectalchemy.alchemists_guide.guide.effects.count",
                                entry.ingredientCount()
                        ).withStyle(ChatFormatting.GRAY)
                ));
            }
        }

        int totalPages = getTotalEffectPages();
        if (totalPages > 1) {
            String label = (leftPageIndex + 1) + " / " + totalPages;
            GuidePageRenderUtils.drawScaledCenteredText(
                    extractor, this.font, Component.literal(label),
                    BookEntryScreen.PAGE_WIDTH / 2, NAV_Y + 3, 0.90f, GuidePageRenderUtils.INK_COLOR
            );
        }
    }

    private void renderRightIngredientsHalf(GuiGraphicsExtractor extractor, int mouseX, int mouseY) {
        EffectEntry selected = getSelectedEffect();
        if (selected != null) {
            renderTitle(extractor, new com.klikli_dev.modonomicon.book.BookTextHolder(selected.effect().value().getDisplayName()), true, (BookEntryScreen.PAGE_WIDTH - GuideCatalogToggleButton.WIDTH) / 2, 0);
        } else if (this.page.hasTitle()) {
            renderTitle(extractor, this.page.getTitle(), true, (BookEntryScreen.PAGE_WIDTH - GuideCatalogToggleButton.WIDTH) / 2, 0);
        }
        GuidePageRenderUtils.drawDivider(extractor, 12, 12, BookEntryScreen.PAGE_WIDTH - 24);

        List<IngredientEntry> list = selected != null
                ? cachedIngredientsByEffect.getOrDefault(selected.id(), List.of())
                : List.of();

        int start = rightPageIndex * ITEMS_PER_HALF;
        int end = Math.min(start + ITEMS_PER_HALF, list.size());
        boolean hoveredAny = false;

        for (int i = start; i < end; i++) {
            IngredientEntry entry = list.get(i);
            int localSlot = i - start;
            int col = localSlot % COLUMNS;
            int row = localSlot / COLUMNS;

            int frameX = START_X + col * CELL_STEP;
            int frameY = START_Y + row * CELL_STEP;
            int itemX = frameX + 1;
            int itemY = frameY + 1;

            boolean hovered = GuidePageRenderUtils.isHovered(mouseX, mouseY, frameX, frameY, SLOT_SIZE, SLOT_SIZE);
            GuidePageRenderUtils.drawSlot(extractor, frameX, frameY, SLOT_SIZE, hovered, entry.power() >= 2);
            extractor.item(entry.stack(), itemX, itemY);

            if (entry.power() > 1) {
                String num = RomanNumerals.format(entry.power());
                var pose = extractor.pose();
                pose.pushMatrix();
                pose.translate(frameX + SLOT_SIZE - 1.0f, frameY + SLOT_SIZE - 6.0f);
                pose.scale(0.65f, 0.65f);
                extractor.text(this.font, num, -this.font.width(num), 0, 0xFFFFD54A, true);
                pose.popMatrix();
            }

            if (hovered) {
                hoveredAny = true;
                ClientDiscoveryCache.markSeen(entry.itemId());
                if (!GuideSpreadBakery.isBaking()) {
                    CatalogHoverState.setHovered(
                            this.parentScreen,
                            true,
                            entry.stack(),
                            this.left + frameX,
                            this.top + frameY,
                            SLOT_SIZE,
                            SLOT_SIZE
                    );
                }
                List<Component> tooltip = new ArrayList<>();
                tooltip.add(entry.stack().getHoverName().copy().withStyle(s -> s.withColor(0xFFAA00)));
                if (selected != null) {
                    String powerSuffix = entry.power() > 1 ? " (" + RomanNumerals.format(entry.power()) + ")" : "";
                    tooltip.add(Component.literal("- ")
                            .append(selected.effect().value().getDisplayName())
                            .append(powerSuffix)
                            .withStyle(ChatFormatting.GRAY));
                }
                this.parentScreen.setTooltip(tooltip);
            } else if (ClientDiscoveryCache.isUnseen(entry.itemId())) {
                extractor.text(this.font, "!", itemX + 12, itemY - 1, 0xFFFFD54A, true);
            }
        }

        if (!hoveredAny && !GuideSpreadBakery.isBaking()) {
            CatalogHoverState.clearHalf(this.parentScreen, true);
        }

        int totalPages = getTotalIngredientPages();
        if (totalPages > 1) {
            String label = (rightPageIndex + 1) + " / " + totalPages;
            GuidePageRenderUtils.drawScaledCenteredText(
                    extractor, this.font, Component.literal(label),
                    BookEntryScreen.PAGE_WIDTH / 2, NAV_Y + 3, 0.90f, GuidePageRenderUtils.INK_COLOR
            );
        }
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() != 0 || this.page.isRightHalf() || cachedEffects.isEmpty()) {
            return super.mouseClicked(event, doubleClick);
        }
        int start = leftPageIndex * ITEMS_PER_HALF;
        int end = Math.min(start + ITEMS_PER_HALF, cachedEffects.size());
        for (int i = start; i < end; i++) {
            EffectEntry entry = cachedEffects.get(i);
            int localSlot = i - start;
            int col = localSlot % COLUMNS;
            int row = localSlot / COLUMNS;
            int frameX = START_X + col * CELL_STEP;
            int frameY = START_Y + row * CELL_STEP;
            if (GuidePageRenderUtils.isHovered((int) event.x(), (int) event.y(), frameX, frameY, SLOT_SIZE, SLOT_SIZE)) {
                if (!entry.id().equals(selectedEffectId)) {
                    selectedEffectId = entry.id();
                    rightPageIndex = 0;
                }
                Minecraft.getInstance().getSoundManager().play(
                        SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK)
                );
                updateButtons();
                return true;
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    private static void ensureCacheFresh() {
        int gen = AspectAlchemyData.getGeneration();
        int discVer = ClientDiscoveryCache.getVersion();
        if (cachedGeneration == gen && cachedDiscoveryVersion == discVer) {
            return;
        }
        cachedGeneration = gen;
        cachedDiscoveryVersion = discVer;

        Map<Identifier, Holder<MobEffect>> effectHolders = new LinkedHashMap<>();
        Map<Identifier, List<IngredientEntry>> byEffect = new LinkedHashMap<>();

        for (Item item : AspectAlchemyData.getAspectMap().keySet()) {
            Identifier itemId = BuiltInRegistries.ITEM.getKey(item);
            if (itemId == null) {
                continue;
            }
            for (AspectAlchemyData.AspectEntry aspect : AspectAlchemyData.getGroupedAspects(item)) {
                Identifier effectId = BuiltInRegistries.MOB_EFFECT.getKey(aspect.effect().value());
                if (effectId == null || !ClientDiscoveryCache.isDiscovered(itemId, effectId)) {
                    continue;
                }
                effectHolders.putIfAbsent(effectId, aspect.effect());
                byEffect.computeIfAbsent(effectId, k -> new ArrayList<>())
                        .add(new IngredientEntry(item, itemId, new ItemStack(item), aspect.power()));
            }
        }

        List<EffectEntry> effects = new ArrayList<>(byEffect.size());
        for (Map.Entry<Identifier, List<IngredientEntry>> e : byEffect.entrySet()) {
            List<IngredientEntry> list = e.getValue();
            list.sort(Comparator
                    .comparingInt(IngredientEntry::power).reversed()
                    .thenComparing(ing -> ing.item().getName(ing.stack()).getString(), String.CASE_INSENSITIVE_ORDER)
                    .thenComparing(ing -> ing.itemId().toString()));
            effects.add(new EffectEntry(e.getKey(), effectHolders.get(e.getKey()), list.size()));
        }
        effects.sort(Comparator.comparing(e -> e.id().toString()));

        cachedEffects = effects;
        cachedIngredientsByEffect = byEffect;

        if (cachedEffects.isEmpty()) {
            selectedEffectId = null;
            leftPageIndex = 0;
            rightPageIndex = 0;
            return;
        }

        boolean stillPresent = selectedEffectId != null && byEffect.containsKey(selectedEffectId);
        if (!stillPresent) {
            selectedEffectId = cachedEffects.get(0).id();
            rightPageIndex = 0;
        }

        int maxLeft = Math.max(0, getTotalEffectPages() - 1);
        if (leftPageIndex > maxLeft) {
            leftPageIndex = maxLeft;
        }
        int maxRight = Math.max(0, getTotalIngredientPages() - 1);
        if (rightPageIndex > maxRight) {
            rightPageIndex = maxRight;
        }
    }

    private static @Nullable EffectEntry getSelectedEffect() {
        if (selectedEffectId == null || cachedEffects.isEmpty()) {
            return null;
        }
        for (EffectEntry e : cachedEffects) {
            if (e.id().equals(selectedEffectId)) {
                return e;
            }
        }
        return null;
    }

    private static int getTotalEffectPages() {
        return Math.max(1, (cachedEffects.size() + ITEMS_PER_HALF - 1) / ITEMS_PER_HALF);
    }

    private static int getTotalIngredientPages() {
        EffectEntry selected = getSelectedEffect();
        if (selected == null) {
            return 1;
        }
        int count = cachedIngredientsByEffect.getOrDefault(selected.id(), List.of()).size();
        return Math.max(1, (count + ITEMS_PER_HALF - 1) / ITEMS_PER_HALF);
    }

    private void updateButtons() {
        if (this.prevButton == null || this.nextButton == null) {
            return;
        }
        int totalPages = this.page.isRightHalf() ? getTotalIngredientPages() : getTotalEffectPages();
        int current = this.page.isRightHalf() ? rightPageIndex : leftPageIndex;
        boolean show = totalPages > 1;
        this.prevButton.setVisible(show);
        this.nextButton.setVisible(show);
        this.prevButton.active = show && current > 0;
        this.nextButton.active = show && current < totalPages - 1;
    }
}
