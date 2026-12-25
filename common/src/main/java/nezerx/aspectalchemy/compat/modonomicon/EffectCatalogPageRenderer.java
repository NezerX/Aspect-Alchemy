package nezerx.aspectalchemy.compat.modonomicon;

import com.klikli_dev.modonomicon.client.gui.book.BookContentScreen;
import com.klikli_dev.modonomicon.client.render.page.BookPageRenderer;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import nezerx.aspectalchemy.client.CatalogHoverState;
import nezerx.aspectalchemy.client.ClientDiscoveryCache;
import nezerx.aspectalchemy.client.ClientGuideState;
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
 * Client-side Modonomicon 1.79.3 renderer for {@link EffectCatalogPage}.
 * Left half shows discovered {@link MobEffect} icons (5x5 grid with gold selection highlight);
 * right half shows discovered ingredients carrying the selected effect with power badges,
 * unseen {@code !} badges, and {@link CatalogHoverState} forwarding for EMI/JEI/REI lookups.
 */
public class EffectCatalogPageRenderer extends BookPageRenderer<EffectCatalogPage> {
    private static final int COLUMNS = 5;
    private static final int ROWS = 5;
    private static final int ITEMS_PER_HALF = COLUMNS * ROWS;
    private static final int SLOT_SIZE = 18;
    private static final int GAP = 3;
    private static final int CELL_STEP = SLOT_SIZE + GAP;
    private static final int GRID_WIDTH = COLUMNS * SLOT_SIZE + (COLUMNS - 1) * GAP;
    private static final int START_X = (BookContentScreen.PAGE_WIDTH - GRID_WIDTH) / 2;
    private static final int START_Y = 20;
    private static final int NAV_Y = 132;
    private static final int NAV_WIDTH = 18;
    private static final int NAV_HEIGHT = 14;

    private static WeakReference<BookContentScreen> activeScreen = new WeakReference<>(null);
    private static int cachedGeneration = -1;
    private static int cachedDiscoveryVersion = -1;
    private static List<EffectEntry> cachedEffects = List.of();
    private static Map<ResourceLocation, List<IngredientEntry>> cachedIngredientsByEffect = Map.of();
    private static @Nullable ResourceLocation selectedEffectId = null;
    private static int leftPageIndex = 0;
    private static int rightPageIndex = 0;

    private record EffectEntry(ResourceLocation id, MobEffect effect, int ingredientCount) {}

    private record IngredientEntry(Item item, ResourceLocation itemId, ItemStack stack, int power) {}

    private Button prevButton;
    private Button nextButton;
    private Button toggleButton;

    public EffectCatalogPageRenderer(EffectCatalogPage page) {
        super(page);
    }

    @Override
    public void onBeginDisplayPage(BookContentScreen parentScreen, int left, int top) {
        super.onBeginDisplayPage(parentScreen, left, top);
        if (!GuideSpreadBakery.isBaking() && activeScreen.get() != parentScreen) {
            activeScreen = new WeakReference<>(parentScreen);
            cachedGeneration = -1;
            cachedDiscoveryVersion = -1;
            ClientGuideState.setLastEntry(
                    GuideCatalogToggleButton.EFFECTS_ENTRY_ID,
                    Component.translatable("book.aspectalchemy.alchemists_guide.guide.effects.name"),
                    new ItemStack(Items.GLOW_INK_SAC),
                    0
            );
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
                    Component.translatable("book.aspectalchemy.alchemists_guide.guide.effects.toggle_to_list"),
                    GuideCatalogToggleButton.LIST_ENTRY_ID
            );
            addButton(this.toggleButton);
        }

        updateButtons();
    }

    @Override
    public void onEndDisplayPage(BookContentScreen parentScreen) {
        if (!GuideSpreadBakery.isBaking()) {
            CatalogHoverState.clearHalf(parentScreen, this.page.isRightHalf());
        }
        super.onEndDisplayPage(parentScreen);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTicks) {
        ensureCacheFresh();
        updateButtons();

        if (this.page.hasTitle()) {
            renderTitle(graphics, this.page.getTitle(), true, BookContentScreen.PAGE_WIDTH / 2, 0);
        }
        GuidePageRenderUtils.drawDivider(graphics, 12, 12, BookContentScreen.PAGE_WIDTH - 24);

        if (!this.page.isRightHalf()) {
            renderEffectsGrid(graphics, mouseX, mouseY);
        } else {
            renderIngredientsGrid(graphics, mouseX, mouseY);
        }
    }

    private void renderEffectsGrid(GuiGraphics graphics, int mouseX, int mouseY) {
        if (cachedEffects.isEmpty()) {
            Component emptyMsg = Component.translatable("book.aspectalchemy.alchemists_guide.guide.effects.page.empty");
            GuidePageRenderUtils.drawWrappedCenteredText(
                    graphics, this.font, emptyMsg,
                    BookContentScreen.PAGE_WIDTH / 2, 62, 100, GuidePageRenderUtils.MUTED_INK_COLOR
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

            GuidePageRenderUtils.drawSlot(graphics, frameX, frameY, SLOT_SIZE, hovered, selected);
            GuidePageRenderUtils.drawMobEffectIcon(graphics, entry.effect(), frameX + 1, frameY + 1, 16, false);

            if (hovered) {
                List<Component> tooltip = List.of(
                        entry.effect().getDisplayName().copy().withStyle(s -> s.withColor(0xFFAA00)),
                        Component.translatable(
                                "book.aspectalchemy.alchemists_guide.guide.effects.count",
                                entry.ingredientCount()
                        ).withStyle(ChatFormatting.GRAY)
                );
                this.parentScreen.setTooltip(tooltip);
            }
        }

        int totalPages = getTotalEffectPages();
        if (totalPages > 1) {
            String label = (leftPageIndex + 1) + " / " + totalPages;
            GuidePageRenderUtils.drawScaledCenteredText(
                    graphics, this.font, Component.literal(label),
                    BookContentScreen.PAGE_WIDTH / 2, NAV_Y + 3, 0.90f, GuidePageRenderUtils.INK_COLOR
            );
        }
    }

    private void renderIngredientsGrid(GuiGraphics graphics, int mouseX, int mouseY) {
        EffectEntry selected = getSelectedEffect();
        if (selected == null) {
            if (!GuideSpreadBakery.isBaking()) {
                CatalogHoverState.clearHalf(this.parentScreen, true);
            }
            return;
        }

        List<IngredientEntry> ingredients = cachedIngredientsByEffect.getOrDefault(selected.id(), List.of());
        int start = rightPageIndex * ITEMS_PER_HALF;
        int end = Math.min(start + ITEMS_PER_HALF, ingredients.size());
        boolean hoveredAny = false;

        for (int i = start; i < end; i++) {
            IngredientEntry entry = ingredients.get(i);
            int localSlot = i - start;
            int col = localSlot % COLUMNS;
            int row = localSlot / COLUMNS;

            int frameX = START_X + col * CELL_STEP;
            int frameY = START_Y + row * CELL_STEP;
            int itemX = frameX + 1;
            int itemY = frameY + 1;

            boolean hovered = GuidePageRenderUtils.isHovered(mouseX, mouseY, frameX, frameY, SLOT_SIZE, SLOT_SIZE);
            GuidePageRenderUtils.drawSlot(graphics, frameX, frameY, SLOT_SIZE, hovered, entry.power() >= 2);
            this.parentScreen.renderItemStack(graphics, itemX, itemY, -1, -1, entry.stack());

            if (entry.power() >= 2) {
                PoseStack pose = graphics.pose();
                pose.pushPose();
                pose.translate(itemX + 16.0F, itemY + 11.0F, 210.0F);
                pose.scale(0.65F, 0.65F, 1.0F);
                String badge = "\u00D7" + entry.power();
                graphics.drawString(this.font, badge, -this.font.width(badge), 0, 0xFFFFD54A, true);
                pose.popPose();
            }

            if (hovered) {
                hoveredAny = true;
                ClientDiscoveryCache.markSeen(entry.itemId());
                CatalogHoverState.setHovered(
                        this.parentScreen,
                        true,
                        entry.stack(),
                        this.parentScreen.getBookLeft() + this.left + frameX,
                        this.parentScreen.getBookTop() + this.top + frameY,
                        SLOT_SIZE,
                        SLOT_SIZE
                );
                List<Component> tooltip = new ArrayList<>();
                tooltip.add(entry.stack().getHoverName().copy().withStyle(s -> s.withColor(0xFFAA00)));
                String power = entry.power() > 1 ? " (" + RomanNumerals.format(entry.power()) + ")" : "";
                tooltip.add(Component.literal("- ")
                        .append(selected.effect().getDisplayName())
                        .append(power)
                        .withStyle(ChatFormatting.GRAY));
                this.parentScreen.setTooltip(tooltip);
            } else if (ClientDiscoveryCache.isUnseen(entry.itemId())) {
                PoseStack pose = graphics.pose();
                pose.pushPose();
                pose.translate(0.0f, 0.0f, 220.0f);
                graphics.drawString(this.font, "!", itemX + 12, itemY - 1, 0xFFFFD54A, true);
                pose.popPose();
            }
        }

        if (!hoveredAny && !GuideSpreadBakery.isBaking()) {
            CatalogHoverState.clearHalf(this.parentScreen, true);
        }

        int totalPages = getTotalIngredientPages();
        if (totalPages > 1) {
            String label = (rightPageIndex + 1) + " / " + totalPages;
            GuidePageRenderUtils.drawScaledCenteredText(
                    graphics, this.font, Component.literal(label),
                    BookContentScreen.PAGE_WIDTH / 2, NAV_Y + 3, 0.90f, GuidePageRenderUtils.INK_COLOR
            );
        }
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button != 0 || this.page.isRightHalf() || cachedEffects.isEmpty()) {
            return super.mouseClicked(mouseX, mouseY, button);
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
            if (GuidePageRenderUtils.isHovered((int) mouseX, (int) mouseY, frameX, frameY, SLOT_SIZE, SLOT_SIZE)) {
                if (!entry.id().equals(selectedEffectId)) {
                    selectedEffectId = entry.id();
                    rightPageIndex = 0;
                }
                Minecraft.getInstance().getSoundManager().play(
                        SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F)
                );
                updateButtons();
                return true;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    private static void ensureCacheFresh() {
        int gen = AspectAlchemyData.getGeneration();
        int discVer = ClientDiscoveryCache.getVersion();
        if (cachedGeneration == gen && cachedDiscoveryVersion == discVer) {
            return;
        }
        cachedGeneration = gen;
        cachedDiscoveryVersion = discVer;

        Map<ResourceLocation, MobEffect> effectsById = new LinkedHashMap<>();
        Map<ResourceLocation, List<IngredientEntry>> byEffect = new LinkedHashMap<>();

        for (Item item : AspectAlchemyData.getAspectMap().keySet()) {
            ResourceLocation itemId = BuiltInRegistries.ITEM.getKey(item);
            if (itemId == null) {
                continue;
            }
            for (AspectAlchemyData.AspectEntry aspect : AspectAlchemyData.getGroupedAspects(item)) {
                ResourceLocation effectId = BuiltInRegistries.MOB_EFFECT.getKey(aspect.effect());
                if (effectId == null || !ClientDiscoveryCache.isDiscovered(itemId, effectId)) {
                    continue;
                }
                effectsById.putIfAbsent(effectId, aspect.effect());
                byEffect.computeIfAbsent(effectId, k -> new ArrayList<>())
                        .add(new IngredientEntry(item, itemId, new ItemStack(item), aspect.power()));
            }
        }

        List<EffectEntry> effects = new ArrayList<>(byEffect.size());
        for (Map.Entry<ResourceLocation, List<IngredientEntry>> e : byEffect.entrySet()) {
            List<IngredientEntry> list = e.getValue();
            list.sort(Comparator
                    .comparingInt(IngredientEntry::power).reversed()
                    .thenComparing(ing -> ing.item().getDescription().getString(), String.CASE_INSENSITIVE_ORDER)
                    .thenComparing(ing -> ing.itemId().toString()));
            effects.add(new EffectEntry(e.getKey(), effectsById.get(e.getKey()), list.size()));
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

        if (selectedEffectId == null || !byEffect.containsKey(selectedEffectId)) {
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
        return cachedEffects.isEmpty() ? 1 : (cachedEffects.size() + ITEMS_PER_HALF - 1) / ITEMS_PER_HALF;
    }

    private static int getTotalIngredientPages() {
        if (selectedEffectId == null) {
            return 1;
        }
        List<IngredientEntry> list = cachedIngredientsByEffect.get(selectedEffectId);
        return (list == null || list.isEmpty()) ? 1 : (list.size() + ITEMS_PER_HALF - 1) / ITEMS_PER_HALF;
    }

    private void updateButtons() {
        if (this.prevButton == null || this.nextButton == null) {
            return;
        }
        if (!this.page.isRightHalf()) {
            int total = getTotalEffectPages();
            boolean show = total > 1;
            this.prevButton.visible = show;
            this.nextButton.visible = show;
            this.prevButton.active = show && leftPageIndex > 0;
            this.nextButton.active = show && leftPageIndex < total - 1;
        } else {
            int total = getTotalIngredientPages();
            boolean show = total > 1;
            this.prevButton.visible = show;
            this.nextButton.visible = show;
            this.prevButton.active = show && rightPageIndex > 0;
            this.nextButton.active = show && rightPageIndex < total - 1;
        }
    }
}
