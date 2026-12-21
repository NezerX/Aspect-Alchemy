package nezerx.aspectalchemy.compat.modonomicon;

import com.klikli_dev.modonomicon.client.gui.book.entry.BookEntryScreen;
import com.klikli_dev.modonomicon.client.render.page.BookPageRenderer;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.DyeItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import nezerx.aspectalchemy.item.PotionStackAdapter;

import java.util.List;

/**
 * Client-side renderer for {@link DyeingPage}.
 * Animates a cycling dye tossed into a cauldron and shows matching dyeable gear and blocks.
 */
public class DyeingPageRenderer extends BookPageRenderer<DyeingPage> {
    private static final String KEY_FOOTER = "book.aspectalchemy.alchemists_guide.guide.bathing_dyeing.dyeing.footer";

    private static final List<DyeColor> CYCLE_COLORS = List.of(
            DyeColor.RED,
            DyeColor.CYAN,
            DyeColor.YELLOW,
            DyeColor.PURPLE,
            DyeColor.LIME
    );

    private static final ItemStack CAULDRON_STACK = new ItemStack(Items.CAULDRON);
    private static final ItemStack LEATHER_CHEST_BASE = new ItemStack(Items.LEATHER_CHESTPLATE);
    private static final ItemStack LEATHER_HORSE_BASE = new ItemStack(Items.LEATHER_HORSE_ARMOR);

    public DyeingPageRenderer(DyeingPage page) {
        super(page);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTicks) {
        if (this.page.hasTitle()) {
            renderTitle(graphics, this.page.getTitle(), true, BookEntryScreen.PAGE_WIDTH / 2, 0);
        }
        GuidePageRenderUtils.drawDivider(graphics, 12, 12, BookEntryScreen.PAGE_WIDTH - 24);

        int ticks = this.parentScreen != null ? this.parentScreen.getTicksInBook() : 0;
        DyeColor activeColor = CYCLE_COLORS.get((ticks / 28) % CYCLE_COLORS.size());
        int rgb = activeColor.getFireworkColor() & 0x00FFFFFF;

        // 1. Main visual card: dye dropping into a tinted water cauldron (y = 17..88)
        int cardX = 3;
        int cardY = 17;
        int cardW = BookEntryScreen.PAGE_WIDTH - 6;
        int cardH = 71;
        GuidePageRenderUtils.drawCard(graphics, cardX, cardY, cardW, cardH);

        // Gentle bobbing dye item above cauldron
        int bob = (ticks / 8) % 2;
        int dyeSize = 18;
        int dyeX = (BookEntryScreen.PAGE_WIDTH - dyeSize) / 2;
        int dyeY = cardY + 4 + bob;
        ItemStack dyeStack = new ItemStack(DyeItem.byColor(activeColor));
        boolean dyeHov = GuidePageRenderUtils.isHovered(mouseX, mouseY, dyeX, dyeY, dyeSize, dyeSize);
        GuidePageRenderUtils.drawSlot(graphics, dyeX, dyeY, dyeSize, dyeHov, false);
        GuidePageRenderUtils.drawScaledItem(graphics, dyeStack, dyeX, dyeY, dyeSize, 0.90f);
        if (dyeHov) {
            this.parentScreen.setTooltipStack(dyeStack);
        }

        // Falling droplet & down arrow
        GuidePageRenderUtils.drawDownArrow(graphics, BookEntryScreen.PAGE_WIDTH / 2 - 2, cardY + 24, GuidePageRenderUtils.INK_COLOR);
        int dropY = cardY + 30 + (ticks % 5);
        graphics.fill(BookEntryScreen.PAGE_WIDTH / 2 - 1, dropY, BookEntryScreen.PAGE_WIDTH / 2 + 1, dropY + 2, 0xFF000000 | rgb);

        // Large centered 3D tinted cauldron (no separate side swatch needed)
        int caulSize = 40;
        int caulCX = BookEntryScreen.PAGE_WIDTH / 2;
        int caulCY = cardY + 51;
        boolean caulHov = GuidePageRenderUtils.isHovered(mouseX, mouseY, caulCX - caulSize / 2, caulCY - caulSize / 2, caulSize, caulSize);
        float yaw = 38.0f + (float) Math.sin(ticks * 0.05) * 6.0f;
        GuidePageRenderUtils.drawTintedCauldron3D(graphics, caulCX, caulCY, caulSize, 0xEC000000 | rgb, yaw, -28.0f, false);
        if (caulHov) {
            this.parentScreen.setTooltipStack(CAULDRON_STACK);
        }

        // 2. Output row card: cycling dyed armor & blocks (y = 94..132)
        int outY = 94;
        int outH = 38;
        GuidePageRenderUtils.drawCard(graphics, cardX, outY, cardW, outH);

        List<ItemStack> outputs = List.of(
                PotionStackAdapter.applyArmorDye(LEATHER_CHEST_BASE, rgb),
                PotionStackAdapter.applyArmorDye(LEATHER_HORSE_BASE, rgb),
                coloredBlock(activeColor, "_wool"),
                coloredBlock(activeColor, "_terracotta"),
                coloredBlock(activeColor, "_shulker_box")
        );

        int slot = 18;
        int step = 21;
        int totalW = (outputs.size() - 1) * step + slot;
        int startX = (BookEntryScreen.PAGE_WIDTH - totalW) / 2;
        int itemY = outY + (outH - slot) / 2;
        for (int i = 0; i < outputs.size(); i++) {
            ItemStack stack = outputs.get(i);
            int sx = startX + i * step;
            boolean hov = GuidePageRenderUtils.isHovered(mouseX, mouseY, sx, itemY, slot, slot);
            GuidePageRenderUtils.drawSlot(graphics, sx, itemY, slot, hov, false);
            GuidePageRenderUtils.drawScaledItem(graphics, stack, sx, itemY, slot, 0.90f);
            if (hov) {
                this.parentScreen.setTooltipStack(stack);
            }
        }

        // 3. Concise centered footer (y = 141)
        GuidePageRenderUtils.drawScaledCenteredText(
                graphics, this.font, Component.translatable(KEY_FOOTER),
                BookEntryScreen.PAGE_WIDTH / 2, 141, 0.72f, GuidePageRenderUtils.MUTED_INK_COLOR
        );
    }

    private static ItemStack coloredBlock(DyeColor color, String suffix) {
        ResourceLocation id = ResourceLocation.withDefaultNamespace(color.getName() + suffix);
        return new ItemStack(BuiltInRegistries.ITEM.get(id));
    }
}
