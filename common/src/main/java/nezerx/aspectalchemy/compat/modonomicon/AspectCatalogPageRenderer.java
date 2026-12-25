package nezerx.aspectalchemy.compat.modonomicon;

import com.klikli_dev.modonomicon.client.gui.book.BookContentScreen;
import com.klikli_dev.modonomicon.client.render.page.BookPageRenderer;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import nezerx.aspectalchemy.client.CatalogHoverState;
import nezerx.aspectalchemy.client.ClientDiscoveryCache;
import nezerx.aspectalchemy.client.ClientGuideState;
import nezerx.aspectalchemy.data.AspectAlchemyData;
import nezerx.aspectalchemy.init.ModEffects;
import nezerx.aspectalchemy.util.RomanNumerals;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * Full-spread 5x5 + 5x5 Aspect Catalog renderer with synchronized spread pagination,
 * frozen open-time sort snapshot, 3 discovery slot states, golden unseen {@code !} badges,
 * and {@code minecraft:alt} Standard Galactic Alphabet cipher tooltips.
 */
public class AspectCatalogPageRenderer extends BookPageRenderer<AspectCatalogPage> {
    private static final int COLUMNS = 5;
    private static final int ROWS = 5;
    private static final int ITEMS_PER_HALF = COLUMNS * ROWS;
    private static final int ITEMS_PER_SPREAD = ITEMS_PER_HALF * 2;
    private static final int SLOT_SIZE = 18;
    private static final int GAP = 3;
    private static final int CELL_STEP = SLOT_SIZE + GAP;
    private static final int GRID_WIDTH = COLUMNS * SLOT_SIZE + (COLUMNS - 1) * GAP; // 102
    private static final int START_X = (BookContentScreen.PAGE_WIDTH - GRID_WIDTH) / 2; // 11
    private static final int START_Y = 20;
    private static final int NAV_Y = 132;
    private static final int NAV_WIDTH = 18;
    private static final int NAV_HEIGHT = 14;

    private static final ResourceLocation ALT_FONT = new ResourceLocation("minecraft", "alt");
    private static final Style GALACTIC_STYLE = Style.EMPTY.withFont(ALT_FONT).withColor(0x9A8CB8);
    private static final Style INSIGHT_STYLE = Style.EMPTY.withItalic(true).withColor(0x7AD7F0);

    private static WeakReference<BookContentScreen> activeScreen = new WeakReference<>(null);
    private static int sharedSpread = 0;
    private static int cachedGeneration = -1;
    private static List<CatalogItem> cachedItems = List.of();

    private record CatalogItem(Item item, ResourceLocation itemId, ItemStack stack, int sortDiscovered, boolean sortComplete) {}

    private Button navButton;
    private Button toggleButton;

    public AspectCatalogPageRenderer(AspectCatalogPage page) {
        super(page);
    }

    @Override
    public void onBeginDisplayPage(BookContentScreen parentScreen, int left, int top) {
        super.onBeginDisplayPage(parentScreen, left, top);
        if (!GuideSpreadBakery.isBaking() && activeScreen.get() != parentScreen) {
            activeScreen = new WeakReference<>(parentScreen);
            sharedSpread = 0;
            cachedGeneration = -1;
            ClientGuideState.setLastEntry(
                    GuideCatalogToggleButton.LIST_ENTRY_ID,
                    Component.translatable("book.aspectalchemy.alchemists_guide.guide.list.name"),
                    new ItemStack(Items.SUGAR),
                    0
            );
        }
        ensureCacheFresh();

        if (!this.page.isRightHalf()) {
            this.navButton = Button.builder(Component.literal("<"), b -> {
                if (sharedSpread > 0) {
                    sharedSpread--;
                }
                updateButton();
            }).bounds(START_X, NAV_Y, NAV_WIDTH, NAV_HEIGHT).build();
        } else {
            this.navButton = Button.builder(Component.literal(">"), b -> {
                int maxSpread = getTotalSpreads() - 1;
                if (sharedSpread < maxSpread) {
                    sharedSpread++;
                }
                updateButton();
            }).bounds(START_X + GRID_WIDTH - NAV_WIDTH, NAV_Y, NAV_WIDTH, NAV_HEIGHT).build();
        }

        addButton(this.navButton);
        if (this.page.isRightHalf()) {
            this.toggleButton = new GuideCatalogToggleButton(
                    new ItemStack(Items.GLOW_INK_SAC),
                    Component.translatable("book.aspectalchemy.alchemists_guide.guide.list.toggle_to_effects"),
                    GuideCatalogToggleButton.EFFECTS_ENTRY_ID
            );
            addButton(this.toggleButton);
        }
        updateButton();
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTicks) {
        ensureCacheFresh();
        updateButton();

        if (this.page.hasTitle()) {
            renderTitle(graphics, this.page.getTitle(), true, BookContentScreen.PAGE_WIDTH / 2, 0);
        }
        GuidePageRenderUtils.drawDivider(graphics, 12, 12, BookContentScreen.PAGE_WIDTH - 24);

        int halfOffset = this.page.isRightHalf() ? ITEMS_PER_HALF : 0;
        int start = sharedSpread * ITEMS_PER_SPREAD + halfOffset;
        int end = Math.min(start + ITEMS_PER_HALF, cachedItems.size());

        boolean anyHovered = false;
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
            drawCatalogSlot(graphics, frameX, frameY, hovered, state);

            // Pass (-1, -1) so BookContentScreen's plain tooltipStack does not mask our aspect tooltip.
            this.parentScreen.renderItemStack(graphics, itemX, itemY, -1, -1, entry.stack());

            if (state == DiscoveryState.NONE) {
                PoseStack pose = graphics.pose();
                pose.pushPose();
                pose.translate(0.0f, 0.0f, 185.0f);
                graphics.fill(itemX, itemY, itemX + 16, itemY + 16, 0x55120F0C);
                pose.popPose();
            }

            if (hovered) {
                anyHovered = true;
                CatalogHoverState.setHovered(
                        this.parentScreen,
                        this.page.isRightHalf(),
                        entry.stack(),
                        this.left + frameX,
                        this.top + frameY,
                        SLOT_SIZE,
                        SLOT_SIZE
                );
                ClientDiscoveryCache.markSeen(entry.itemId());
                this.parentScreen.setTooltip(buildItemTooltip(entry));
            } else if (ClientDiscoveryCache.isUnseen(entry.itemId())) {
                drawUnseenBadge(graphics, itemX, itemY);
            }
        }
        if (!anyHovered) {
            CatalogHoverState.clearHalf(this.parentScreen, this.page.isRightHalf());
        }

        int totalSpreads = getTotalSpreads();
        if (totalSpreads > 1 && !this.page.isRightHalf()) {
            String pageLabel = (sharedSpread + 1) + " / " + totalSpreads;
            GuidePageRenderUtils.drawScaledCenteredText(
                    graphics, this.font, Component.literal(pageLabel),
                    BookContentScreen.PAGE_WIDTH / 2, NAV_Y + 3, 0.90f, GuidePageRenderUtils.INK_COLOR
            );
        }
    }

    @Override
    public void onEndDisplayPage(BookContentScreen parentScreen) {
        CatalogHoverState.clearHalf(parentScreen, this.page.isRightHalf());
        super.onEndDisplayPage(parentScreen);
    }

    private enum DiscoveryState {
        NONE, PARTIAL, COMPLETE
    }

    private static DiscoveryState getDiscoveryState(CatalogItem entry) {
        int[] counts = countDiscovered(entry.item(), entry.itemId());
        if (counts[1] > 0 && counts[0] >= counts[1]) {
            return DiscoveryState.COMPLETE;
        }
        return counts[0] == 0 ? DiscoveryState.NONE : DiscoveryState.PARTIAL;
    }

    private static int[] countDiscovered(Item item, ResourceLocation itemId) {
        List<AspectAlchemyData.AspectEntry> aspects = AspectAlchemyData.getGroupedAspects(item);
        int total = aspects.size();
        int discovered = 0;
        for (AspectAlchemyData.AspectEntry aspect : aspects) {
            ResourceLocation effectId = BuiltInRegistries.MOB_EFFECT.getKey(aspect.effect());
            if (effectId != null && ClientDiscoveryCache.isDiscovered(itemId, effectId)) {
                discovered++;
            }
        }
        return new int[]{discovered, total};
    }

    private static void drawCatalogSlot(GuiGraphics graphics, int x, int y, boolean hovered, DiscoveryState state) {
        switch (state) {
            case NONE -> {
                int fill = hovered ? 0xCC5A5147 : 0xB8463F36;
                int border = hovered ? 0xCC4B4339 : 0xCC2C2721;
                graphics.fill(x, y, x + SLOT_SIZE, y + SLOT_SIZE, fill);
                GuidePageRenderUtils.drawBorder(graphics, x, y, SLOT_SIZE, SLOT_SIZE, border);
            }
            case COMPLETE -> {
                int fill = hovered ? 0xFFE6C978 : 0xFFEEDBA2;
                int border = 0xFFD4A843;
                graphics.fill(x, y, x + SLOT_SIZE, y + SLOT_SIZE, fill);
                GuidePageRenderUtils.drawBorder(graphics, x, y, SLOT_SIZE, SLOT_SIZE, border);
            }
            case PARTIAL -> GuidePageRenderUtils.drawSlot(graphics, x, y, SLOT_SIZE, hovered, false);
        }
    }

    private void drawUnseenBadge(GuiGraphics graphics, int itemX, int itemY) {
        PoseStack pose = graphics.pose();
        pose.pushPose();
        pose.translate(0.0f, 0.0f, 220.0f);
        graphics.drawString(this.font, "!", itemX + 12, itemY - 1, 0xFFFFD54A, true);
        pose.popPose();
    }

    private static void ensureCacheFresh() {
        int gen = AspectAlchemyData.getGeneration();
        if (cachedGeneration == gen) {
            return;
        }
        cachedGeneration = gen;

        List<CatalogItem> items = new ArrayList<>();
        for (Item item : AspectAlchemyData.getAspectMap().keySet()) {
            ResourceLocation id = BuiltInRegistries.ITEM.getKey(item);
            int[] counts = countDiscovered(item, id);
            boolean complete = counts[1] > 0 && counts[0] >= counts[1];
            items.add(new CatalogItem(item, id, new ItemStack(item), counts[0], complete));
        }
        items.sort(Comparator
                .comparingInt(CatalogItem::sortDiscovered).reversed()
                .thenComparing(Comparator.comparing(CatalogItem::sortComplete).reversed())
                .thenComparing(entry -> entry.item().getDescription().getString(), String.CASE_INSENSITIVE_ORDER)
                .thenComparing(entry -> entry.itemId().toString()));
        cachedItems = items;

        int maxSpread = Math.max(0, getTotalSpreads() - 1);
        if (sharedSpread > maxSpread) {
            sharedSpread = maxSpread;
        }
    }

    private static int getTotalSpreads() {
        if (cachedItems.isEmpty()) {
            return 1;
        }
        return (cachedItems.size() + ITEMS_PER_SPREAD - 1) / ITEMS_PER_SPREAD;
    }

    private void updateButton() {
        if (this.navButton == null) {
            return;
        }
        int totalSpreads = getTotalSpreads();
        boolean showNav = totalSpreads > 1;
        this.navButton.visible = showNav;
        if (!this.page.isRightHalf()) {
            this.navButton.active = showNav && sharedSpread > 0;
        } else {
            this.navButton.active = showNav && sharedSpread < totalSpreads - 1;
        }
    }

    private static List<Component> buildItemTooltip(CatalogItem entry) {
        List<Component> lines = new ArrayList<>();
        lines.add(entry.stack().getHoverName().copy().withStyle(s -> s.withColor(0xFFAA00)));

        int insightLevel = ModEffects.getInsightLevel(Minecraft.getInstance().player);
        List<AspectAlchemyData.AspectEntry> aspects = AspectAlchemyData.getGroupedAspects(entry.item());

        // Decipher only the last insightLevel undiscovered aspects (bottom-up), complementing top-down discovery.
        List<Integer> undiscoveredIndices = new ArrayList<>();
        for (int i = 0; i < aspects.size(); i++) {
            ResourceLocation effectId = BuiltInRegistries.MOB_EFFECT.getKey(aspects.get(i).effect());
            if (effectId == null || !ClientDiscoveryCache.isDiscovered(entry.itemId(), effectId)) {
                undiscoveredIndices.add(i);
            }
        }
        int revealStart = Math.max(0, undiscoveredIndices.size() - insightLevel);
        java.util.Set<Integer> decipheredIndices = new java.util.HashSet<>();
        for (int k = revealStart; k < undiscoveredIndices.size(); k++) {
            decipheredIndices.add(undiscoveredIndices.get(k));
        }

        for (int i = 0; i < aspects.size(); i++) {
            AspectAlchemyData.AspectEntry aspect = aspects.get(i);
            ResourceLocation effectId = BuiltInRegistries.MOB_EFFECT.getKey(aspect.effect());
            if (effectId != null && ClientDiscoveryCache.isDiscovered(entry.itemId(), effectId)) {
                String power = aspect.power() > 1 ? " (" + RomanNumerals.format(aspect.power()) + ")" : "";
                lines.add(Component.literal("- ")
                        .append(aspect.effect().getDisplayName())
                        .append(power)
                        .withStyle(ChatFormatting.GRAY));
            } else if (decipheredIndices.contains(i)) {
                String power = aspect.power() > 1 ? " (" + RomanNumerals.format(aspect.power()) + ")" : "";
                lines.add(Component.literal("- ")
                        .withStyle(ChatFormatting.DARK_AQUA)
                        .append(aspect.effect().getDisplayName().copy().append(power).withStyle(INSIGHT_STYLE)));
            } else {
                String hiddenName = effectId != null ? toAsciiEffectName(effectId) : "unknown";
                lines.add(Component.literal("- ")
                        .withStyle(ChatFormatting.DARK_GRAY)
                        .append(Component.literal(hiddenName).withStyle(GALACTIC_STYLE)));
            }
        }
        return lines;
    }

    static String toAsciiEffectName(ResourceLocation effectId) {
        String raw = effectId.getPath().replace('_', ' ').toLowerCase(Locale.ROOT);
        StringBuilder sb = new StringBuilder(raw.length());
        for (int i = 0; i < raw.length(); i++) {
            char c = raw.charAt(i);
            if ((c >= 'a' && c <= 'z') || c == ' ') {
                sb.append(c);
            }
        }
        String result = sb.toString().trim();
        return result.isEmpty() ? "unknown" : result;
    }
}
