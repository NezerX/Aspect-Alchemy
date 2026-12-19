package nezerx.aspectalchemy.client.patchouli;

import com.google.gson.JsonElement;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import nezerx.aspectalchemy.client.ClientDiscoveryCache;
import nezerx.aspectalchemy.data.AspectAlchemyData;
import nezerx.aspectalchemy.util.RomanNumerals;
import vazkii.patchouli.api.IComponentRenderContext;
import vazkii.patchouli.api.ICustomComponent;
import vazkii.patchouli.api.IVariable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.UnaryOperator;

public class AspectCatalogComponent implements ICustomComponent {

    private static final int COLUMNS = 4;
    private static final int ROWS = 5;
    private static final int ITEMS_PER_PAGE = COLUMNS * ROWS;
    private static final int START_X = 10;
    private static final int START_Y = 10;
    private static final int CELL_STEP = 25;
    private static final int SLOT_SIZE = 18;

    public String page_index = "0";

    private transient int compX;
    private transient int compY;
    private transient int resolvedPageIndex = 0;
    private transient int cachedGeneration = -1;
    private transient List<CatalogItem> cachedItems = List.of();

    private record CatalogItem(Item item, ResourceLocation itemId, ItemStack stack) {
    }

    @Override
    public void onVariablesAvailable(UnaryOperator<IVariable> lookup, HolderLookup.Provider registries) {
        if (page_index != null && !page_index.isEmpty()) {
            IVariable resolved = lookup.apply(IVariable.wrap(page_index, registries));
            JsonElement element = resolved.unwrap();
            if (element != null && element.isJsonPrimitive()) {
                if (element.getAsJsonPrimitive().isNumber()) {
                    resolvedPageIndex = Math.max(0, element.getAsInt());
                } else {
                    String raw = element.getAsString().trim();
                    try {
                        resolvedPageIndex = Math.max(0, Integer.parseInt(raw));
                    } catch (NumberFormatException ignored) {
                        resolvedPageIndex = 0;
                    }
                }
            }
        }
    }

    @Override
    public void build(int componentX, int componentY, int pageNum) {
        this.compX = componentX;
        this.compY = componentY;
    }

    @Override
    public void onDisplayed(IComponentRenderContext context) {
        ensureCacheFresh();
    }

    @Override
    public void render(GuiGraphics graphics, IComponentRenderContext context, float pticks, int mouseX, int mouseY) {
        ensureCacheFresh();

        int start = resolvedPageIndex * ITEMS_PER_PAGE;
        if (start >= cachedItems.size()) {
            return;
        }
        int end = Math.min(start + ITEMS_PER_PAGE, cachedItems.size());

        for (int i = start; i < end; i++) {
            CatalogItem entry = cachedItems.get(i);
            int slot = i - start;
            int col = slot % COLUMNS;
            int row = slot / COLUMNS;

            int cellX = compX + START_X + col * CELL_STEP;
            int cellY = compY + START_Y + row * CELL_STEP;

            boolean hovered = context.isAreaHovered(mouseX, mouseY, cellX - 1, cellY - 1, SLOT_SIZE, SLOT_SIZE);
            if (hovered) {
                drawSlotHighlight(graphics, cellX - 1, cellY - 1);
            }

            graphics.renderItem(entry.stack(), cellX, cellY);

            if (hovered) {
                ClientDiscoveryCache.markSeen(entry.itemId());
                context.setHoverTooltipComponents(buildItemTooltip(entry));
            } else if (ClientDiscoveryCache.isUnseen(entry.itemId())) {
                drawUnseenBadge(graphics, cellX, cellY);
            }
        }
    }

    private static void drawUnseenBadge(GuiGraphics graphics, int cellX, int cellY) {
        Font font = Minecraft.getInstance().font;
        PoseStack pose = graphics.pose();
        pose.pushPose();
        pose.translate(0.0f, 0.0f, 200.0f);
        graphics.drawString(font, "!", cellX + 12, cellY - 1, 0xFFFFD54A, true);
        pose.popPose();
    }

    private static void drawSlotHighlight(GuiGraphics graphics, int x, int y) {
        int fill = 0x338B6F47;
        int border = 0x666B5030;
        graphics.fill(x, y, x + SLOT_SIZE, y + SLOT_SIZE, fill);
        graphics.fill(x, y, x + SLOT_SIZE, y + 1, border);
        graphics.fill(x, y + SLOT_SIZE - 1, x + SLOT_SIZE, y + SLOT_SIZE, border);
        graphics.fill(x, y, x + 1, y + SLOT_SIZE, border);
        graphics.fill(x + SLOT_SIZE - 1, y, x + SLOT_SIZE, y + SLOT_SIZE, border);
    }

    private void ensureCacheFresh() {
        int gen = AspectAlchemyData.getGeneration();
        if (cachedGeneration == gen) return;
        cachedGeneration = gen;

        List<CatalogItem> items = new ArrayList<>();
        for (Item item : AspectAlchemyData.getAspectMap().keySet()) {
            ResourceLocation id = BuiltInRegistries.ITEM.getKey(item);
            items.add(new CatalogItem(item, id, new ItemStack(item)));
        }
        items.sort(Comparator
                .comparing((CatalogItem entry) -> entry.item().getDescription().getString(), String.CASE_INSENSITIVE_ORDER)
                .thenComparing(entry -> entry.itemId().toString()));
        cachedItems = items;
    }

    private static List<Component> buildItemTooltip(CatalogItem entry) {
        List<Component> lines = new ArrayList<>();
        lines.add(entry.stack().getHoverName().copy().withStyle(s -> s.withColor(0xFFAA00)));

        List<AspectAlchemyData.AspectEntry> aspects = AspectAlchemyData.getGroupedAspects(entry.item());
        for (AspectAlchemyData.AspectEntry aspect : aspects) {
            ResourceLocation effectId = BuiltInRegistries.MOB_EFFECT.getKey(aspect.effect().value());
            if (effectId != null && ClientDiscoveryCache.isDiscovered(entry.itemId(), effectId)) {
                String power = aspect.power() > 1 ? " (" + RomanNumerals.format(aspect.power()) + ")" : "";
                lines.add(Component.literal("- ")
                        .append(aspect.effect().value().getDisplayName())
                        .append(power)
                        .withStyle(ChatFormatting.GRAY));
            } else {
                lines.add(Component.literal("- ???").withStyle(ChatFormatting.DARK_GRAY));
            }
        }
        return lines;
    }
}
