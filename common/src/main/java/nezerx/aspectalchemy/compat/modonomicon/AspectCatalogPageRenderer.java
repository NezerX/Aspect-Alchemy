package nezerx.aspectalchemy.compat.modonomicon;

import com.klikli_dev.modonomicon.client.gui.book.entry.BookEntryScreen;
import com.klikli_dev.modonomicon.client.render.page.BookPageRenderer;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import nezerx.aspectalchemy.client.CatalogHoverState;
import nezerx.aspectalchemy.client.ClientDiscoveryCache;
import nezerx.aspectalchemy.data.AspectAlchemyData;
import nezerx.aspectalchemy.init.ModEffects;
import nezerx.aspectalchemy.util.RomanNumerals;
import net.minecraft.world.item.Items;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Full-spread 5x5 + 5x5 Aspect Catalog renderer for Minecraft 26.4 / Modonomicon 2.29.0.
 */
public class AspectCatalogPageRenderer extends BookPageRenderer<AspectCatalogPage> {
    private static final int COLUMNS = 5;
    private static final int ROWS = 5;
    private static final int ITEMS_PER_HALF = COLUMNS * ROWS;
    private static final int ITEMS_PER_SPREAD = ITEMS_PER_HALF * 2;
    private static final int SLOT_SIZE = 18;
    private static final int GAP = 3;
    private static final int CELL_STEP = SLOT_SIZE + GAP;
    private static final int GRID_WIDTH = COLUMNS * SLOT_SIZE + (COLUMNS - 1) * GAP;
    private static final int START_X = (BookEntryScreen.PAGE_WIDTH - GRID_WIDTH) / 2;
    private static final int START_Y = 20;
    private static final int NAV_Y = 132;
    private static final int NAV_WIDTH = 18;
    private static final int NAV_HEIGHT = 14;

    private static final Style GALACTIC_STYLE = Style.EMPTY
            .withFont(GuidePageRenderUtils.ALT_FONT_DESC)
            .withColor(0x9A8CB8);
    private static final Style INSIGHT_STYLE = Style.EMPTY
            .withItalic(true)
            .withColor(0x7AD7F0);

    private static WeakReference<BookEntryScreen> activeScreen = new WeakReference<>(null);
    private static int sharedSpread = 0;
    private static int cachedGeneration = -1;
    private static List<CatalogItem> cachedItems = List.of();

    private record CatalogItem(Item item, Identifier itemId, ItemStack stack, int sortDiscovered, boolean sortComplete) {}

    private Button navButton;
    private Button toggleButton;

    public AspectCatalogPageRenderer(AspectCatalogPage page) {
        super(page);
    }

    @Override
    public void onBeginDisplayPage(BookEntryScreen parentScreen, int left, int top) {
        super.onBeginDisplayPage(parentScreen, left, top);
        if (!GuideSpreadBakery.isBaking() && activeScreen.get() != parentScreen) {
            activeScreen = new WeakReference<>(parentScreen);
            sharedSpread = 0;
            cachedGeneration = -1;
        }
        ensureCacheFresh();

        if (!this.page.isRightHalf()) {
            this.navButton = Button.builder(Component.literal("<"), b -> {
                if (sharedSpread > 0) sharedSpread--;
                updateButton();
            }).bounds(START_X, NAV_Y, NAV_WIDTH, NAV_HEIGHT).build();
        } else {
            this.navButton = Button.builder(Component.literal(">"), b -> {
                int maxSpread = getTotalSpreads() - 1;
                if (sharedSpread < maxSpread) sharedSpread++;
                updateButton();
            }).bounds(START_X + GRID_WIDTH - NAV_WIDTH, NAV_Y, NAV_WIDTH, NAV_HEIGHT).build();
            this.toggleButton = new GuideCatalogToggleButton(
                    new ItemStack(Items.GLOW_INK_SAC),
                    Component.translatable("book.aspectalchemy.alchemists_guide.guide.catalog.switch_to_effects"),
                    GuideCatalogToggleButton.EFFECTS_ENTRY_ID
            );
            addButton(this.toggleButton);
        }

        addButton(this.navButton);
        updateButton();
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
        updateButton();

        if (this.page.hasTitle()) {
            int titleCenterX = this.page.isRightHalf()
                    ? (BookEntryScreen.PAGE_WIDTH - GuideCatalogToggleButton.WIDTH) / 2
                    : BookEntryScreen.PAGE_WIDTH / 2;
            renderTitle(extractor, this.page.getTitle(), true, titleCenterX, 0);
        }
        GuidePageRenderUtils.drawDivider(extractor, 12, 12, BookEntryScreen.PAGE_WIDTH - 24);

        int halfOffset = this.page.isRightHalf() ? ITEMS_PER_HALF : 0;
        int start = sharedSpread * ITEMS_PER_SPREAD + halfOffset;
        int end = Math.min(start + ITEMS_PER_HALF, cachedItems.size());
        boolean hoveredAny = false;

        for (int i = start; i < end; i++) {
            CatalogItem entry = cachedItems.get(i);
            int localSlot = i - start;
            int col = localSlot % COLUMNS;
            int row = localSlot / COLUMNS;

            int frameX = START_X + col * CELL_STEP;
            int frameY = START_Y + row * CELL_STEP;
            int itemX = frameX + 1;
            int itemY = frameY + 1;

            DiscoveryState state = getDiscoveryState(entry);
            boolean hovered = GuidePageRenderUtils.isHovered(mouseX, mouseY, frameX, frameY, SLOT_SIZE, SLOT_SIZE);
            drawCatalogSlot(extractor, frameX, frameY, hovered, state);

            extractor.item(entry.stack(), itemX, itemY);

            if (state == DiscoveryState.NONE) {
                extractor.fill(itemX, itemY, itemX + 16, itemY + 16, 0x55120F0C);
            }

            if (hovered) {
                hoveredAny = true;
                ClientDiscoveryCache.markSeen(entry.itemId());
                if (!GuideSpreadBakery.isBaking()) {
                    CatalogHoverState.setHovered(
                            this.parentScreen,
                            this.page.isRightHalf(),
                            entry.stack(),
                            this.left + frameX,
                            this.top + frameY,
                            SLOT_SIZE,
                            SLOT_SIZE
                    );
                }
                this.parentScreen.setTooltip(buildItemTooltip(entry));
            } else if (ClientDiscoveryCache.isUnseen(entry.itemId())) {
                extractor.text(this.font, "!", itemX + 12, itemY - 1, 0xFFFFD54A, true);
            }
        }

        if (!hoveredAny && !GuideSpreadBakery.isBaking()) {
            CatalogHoverState.clearHalf(this.parentScreen, this.page.isRightHalf());
        }

        int totalSpreads = getTotalSpreads();
        if (totalSpreads > 1 && !this.page.isRightHalf()) {
            String pageLabel = (sharedSpread + 1) + " / " + totalSpreads;
            GuidePageRenderUtils.drawScaledCenteredText(
                    extractor, this.font, Component.literal(pageLabel),
                    BookEntryScreen.PAGE_WIDTH / 2, NAV_Y + 3, 0.90f, GuidePageRenderUtils.INK_COLOR
            );
        }
    }

    private enum DiscoveryState { NONE, PARTIAL, COMPLETE }

    private static DiscoveryState getDiscoveryState(CatalogItem entry) {
        int[] counts = countDiscovered(entry.item(), entry.itemId());
        if (counts[1] > 0 && counts[0] >= counts[1]) return DiscoveryState.COMPLETE;
        return counts[0] == 0 ? DiscoveryState.NONE : DiscoveryState.PARTIAL;
    }

    private static int[] countDiscovered(Item item, Identifier itemId) {
        List<AspectAlchemyData.AspectEntry> aspects = AspectAlchemyData.getGroupedAspects(item);
        int total = aspects.size();
        int discovered = 0;
        for (AspectAlchemyData.AspectEntry aspect : aspects) {
            Identifier effectId = BuiltInRegistries.MOB_EFFECT.getKey(aspect.effect().value());
            if (effectId != null && ClientDiscoveryCache.isDiscovered(itemId, effectId)) {
                discovered++;
            }
        }
        return new int[]{discovered, total};
    }

    private static void drawCatalogSlot(GuiGraphicsExtractor extractor, int x, int y, boolean hovered, DiscoveryState state) {
        switch (state) {
            case NONE -> {
                int fill = hovered ? 0xCC5A5147 : 0xB8463F36;
                int border = hovered ? 0xCC4B4339 : 0xCC2C2721;
                extractor.fill(x, y, x + SLOT_SIZE, y + SLOT_SIZE, fill);
                GuidePageRenderUtils.drawBorder(extractor, x, y, SLOT_SIZE, SLOT_SIZE, border);
            }
            case COMPLETE -> {
                int fill = hovered ? 0xFFE6C978 : 0xFFEEDBA2;
                extractor.fill(x, y, x + SLOT_SIZE, y + SLOT_SIZE, fill);
                GuidePageRenderUtils.drawBorder(extractor, x, y, SLOT_SIZE, SLOT_SIZE, 0xFFD4A843);
            }
            case PARTIAL -> GuidePageRenderUtils.drawSlot(extractor, x, y, SLOT_SIZE, hovered, false);
        }
    }

    private static void ensureCacheFresh() {
        int gen = AspectAlchemyData.getGeneration();
        if (cachedGeneration == gen) {
            return;
        }
        cachedGeneration = gen;

        List<CatalogItem> items = new ArrayList<>();
        for (Item item : AspectAlchemyData.getAspectMap().keySet()) {
            Identifier id = BuiltInRegistries.ITEM.getKey(item);
            int[] counts = countDiscovered(item, id);
            boolean complete = counts[1] > 0 && counts[0] >= counts[1];
            items.add(new CatalogItem(item, id, new ItemStack(item), counts[0], complete));
        }
        items.sort(Comparator
                .comparingInt(CatalogItem::sortDiscovered).reversed()
                .thenComparing(Comparator.comparing(CatalogItem::sortComplete).reversed())
                .thenComparing(entry -> entry.item().getName(entry.stack()).getString(), String.CASE_INSENSITIVE_ORDER)
                .thenComparing(entry -> entry.itemId().toString()));
        cachedItems = items;

        int maxSpread = Math.max(0, getTotalSpreads() - 1);
        if (sharedSpread > maxSpread) sharedSpread = maxSpread;
    }

    private static int getTotalSpreads() {
        if (cachedItems.isEmpty()) return 1;
        return (cachedItems.size() + ITEMS_PER_SPREAD - 1) / ITEMS_PER_SPREAD;
    }

    private void updateButton() {
        if (this.navButton == null) return;
        int totalSpreads = getTotalSpreads();
        boolean showNav = totalSpreads > 1;
        this.navButton.setVisible(showNav);
        this.navButton.active = !this.page.isRightHalf()
                ? (showNav && sharedSpread > 0)
                : (showNav && sharedSpread < totalSpreads - 1);
    }

    private static List<Component> buildItemTooltip(CatalogItem entry) {
        List<Component> lines = new ArrayList<>();
        lines.add(entry.stack().getHoverName().copy().withStyle(s -> s.withColor(0xFFAA00)));

        int insightLevel = ModEffects.getInsightLevel(Minecraft.getInstance().player);
        List<AspectAlchemyData.AspectEntry> aspects = AspectAlchemyData.getGroupedAspects(entry.item());

        // Decipher only the last insightLevel undiscovered aspects (bottom-up), complementing top-down discovery.
        List<Integer> undiscoveredIndices = new ArrayList<>();
        for (int i = 0; i < aspects.size(); i++) {
            Identifier effectId = BuiltInRegistries.MOB_EFFECT.getKey(aspects.get(i).effect().value());
            if (effectId == null || !ClientDiscoveryCache.isDiscovered(entry.itemId(), effectId)) {
                undiscoveredIndices.add(i);
            }
        }
        int revealStart = Math.max(0, undiscoveredIndices.size() - insightLevel);
        Set<Integer> decipheredIndices = new HashSet<>();
        for (int k = revealStart; k < undiscoveredIndices.size(); k++) {
            decipheredIndices.add(undiscoveredIndices.get(k));
        }

        for (int i = 0; i < aspects.size(); i++) {
            AspectAlchemyData.AspectEntry aspect = aspects.get(i);
            Identifier effectId = BuiltInRegistries.MOB_EFFECT.getKey(aspect.effect().value());
            if (effectId != null && ClientDiscoveryCache.isDiscovered(entry.itemId(), effectId)) {
                String power = aspect.power() > 1 ? " (" + RomanNumerals.format(aspect.power()) + ")" : "";
                lines.add(Component.literal("- ")
                        .append(aspect.effect().value().getDisplayName())
                        .append(power)
                        .withStyle(ChatFormatting.GRAY));
            } else if (decipheredIndices.contains(i)) {
                String power = aspect.power() > 1 ? " (" + RomanNumerals.format(aspect.power()) + ")" : "";
                lines.add(Component.literal("- ")
                        .withStyle(ChatFormatting.DARK_AQUA)
                        .append(aspect.effect().value().getDisplayName().copy().append(power).withStyle(INSIGHT_STYLE)));
            } else {
                String hiddenName = effectId != null ? toAsciiEffectName(effectId) : "unknown";
                lines.add(Component.literal("- ")
                        .withStyle(ChatFormatting.DARK_GRAY)
                        .append(Component.literal(hiddenName).withStyle(GALACTIC_STYLE)));
            }
        }
        return lines;
    }

    static String toAsciiEffectName(Identifier effectId) {
        String raw = effectId.getPath().replace('_', ' ').toLowerCase(Locale.ROOT);
        StringBuilder sb = new StringBuilder(raw.length());
        for (int i = 0; i < raw.length(); i++) {
            char c = raw.charAt(i);
            if ((c >= 'a' && c <= 'z') || c == ' ') sb.append(c);
        }
        String result = sb.toString().trim();
        return result.isEmpty() ? "unknown" : result;
    }
}
