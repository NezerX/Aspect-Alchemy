package nezerx.aspectalchemy.compat.modonomicon;

import com.klikli_dev.modonomicon.client.gui.book.entry.BookEntryScreen;
import com.klikli_dev.modonomicon.client.render.page.BookPageRenderer;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import nezerx.aspectalchemy.alchemy.DyeMixer;
import nezerx.aspectalchemy.item.PotionStackAdapter;

import java.util.List;

public class DyeingPageRenderer extends BookPageRenderer<DyeingPage> {
    private static final String KEY_FOOTER = "book.aspectalchemy.alchemists_guide.guide.bathing_dyeing.dyeing.footer";
    private static final List<DyeColor> CYCLE_COLORS = List.of(DyeColor.RED, DyeColor.CYAN, DyeColor.YELLOW, DyeColor.PURPLE, DyeColor.LIME);
    private static final ItemStack CAULDRON_STACK = new ItemStack(Items.CAULDRON);
    private static final ItemStack LEATHER_CHEST_BASE = new ItemStack(Items.LEATHER_CHESTPLATE);
    private static final ItemStack LEATHER_HORSE_BASE = new ItemStack(Items.LEATHER_HORSE_ARMOR);

    public DyeingPageRenderer(DyeingPage page) { super(page); }

    @Override
    public void render(GuiGraphicsExtractor extractor, int mouseX, int mouseY, float partialTicks) {
        if (this.page.hasTitle()) renderTitle(extractor, this.page.getTitle(), true, BookEntryScreen.PAGE_WIDTH / 2, 0);
        GuidePageRenderUtils.drawDivider(extractor, 12, 12, BookEntryScreen.PAGE_WIDTH - 24);

        int ticks = this.parentScreen != null ? this.parentScreen.getTicksInBook() : 0;
        DyeColor activeColor = CYCLE_COLORS.get((ticks / 28) % CYCLE_COLORS.size());
        int rgb = DyeMixer.blendColors(List.of(activeColor)) & 0x00FFFFFF;

        int cardX = 3, cardY = 17, cardW = BookEntryScreen.PAGE_WIDTH - 6, cardH = 71;
        GuidePageRenderUtils.drawCard(extractor, cardX, cardY, cardW, cardH);

        int dyeSize = 18, dyeX = (BookEntryScreen.PAGE_WIDTH - dyeSize) / 2, dyeY = cardY + 4 + (ticks / 8) % 2;
        ItemStack dyeStack = new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.withDefaultNamespace(activeColor.getName() + "_dye")));
        boolean dyeHov = GuidePageRenderUtils.isHovered(mouseX, mouseY, dyeX, dyeY, dyeSize, dyeSize);
        GuidePageRenderUtils.drawSlot(extractor, dyeX, dyeY, dyeSize, dyeHov, false);
        GuidePageRenderUtils.drawScaledItem(extractor, dyeStack, dyeX, dyeY, dyeSize, 0.90f);
        if (dyeHov) this.parentScreen.setTooltipStack(dyeStack);

        GuidePageRenderUtils.drawDownArrow(extractor, BookEntryScreen.PAGE_WIDTH / 2 - 2, cardY + 24, GuidePageRenderUtils.INK_COLOR);
        int dropY = cardY + 30 + (ticks % 5);
        extractor.fill(BookEntryScreen.PAGE_WIDTH / 2 - 1, dropY, BookEntryScreen.PAGE_WIDTH / 2 + 1, dropY + 2, 0xFF000000 | rgb);

        int caulSize = 40, caulCX = BookEntryScreen.PAGE_WIDTH / 2, caulCY = cardY + 51;
        float yaw = 38.0f + (float) Math.sin(ticks * 0.05) * 6.0f;
        GuidePageRenderUtils.drawTintedCauldron3D(extractor, this.parentScreen, this.left, this.top, caulCX, caulCY, caulSize, 0xEC000000 | rgb, yaw, -28.0f, false);
        if (GuidePageRenderUtils.isHovered(mouseX, mouseY, caulCX - caulSize / 2, caulCY - caulSize / 2, caulSize, caulSize)) {
            this.parentScreen.setTooltipStack(CAULDRON_STACK);
        }

        int outY = 94, outH = 38;
        GuidePageRenderUtils.drawCard(extractor, cardX, outY, cardW, outH);
        List<ItemStack> outputs = List.of(
                PotionStackAdapter.applyArmorDye(LEATHER_CHEST_BASE, rgb),
                PotionStackAdapter.applyArmorDye(LEATHER_HORSE_BASE, rgb),
                coloredBlock(activeColor, "_wool"),
                coloredBlock(activeColor, "_terracotta"),
                coloredBlock(activeColor, "_shulker_box")
        );
        int slot = 18, step = 21, startX = (BookEntryScreen.PAGE_WIDTH - ((outputs.size() - 1) * step + slot)) / 2, itemY = outY + (outH - slot) / 2;
        for (int i = 0; i < outputs.size(); i++) {
            ItemStack stack = outputs.get(i);
            int sx = startX + i * step;
            boolean hov = GuidePageRenderUtils.isHovered(mouseX, mouseY, sx, itemY, slot, slot);
            GuidePageRenderUtils.drawSlot(extractor, sx, itemY, slot, hov, false);
            GuidePageRenderUtils.drawScaledItem(extractor, stack, sx, itemY, slot, 0.90f);
            if (hov) this.parentScreen.setTooltipStack(stack);
        }

        GuidePageRenderUtils.drawScaledCenteredText(extractor, this.font, Component.translatable(KEY_FOOTER),
                BookEntryScreen.PAGE_WIDTH / 2, 141, 0.72f, GuidePageRenderUtils.MUTED_INK_COLOR);
    }

    private static ItemStack coloredBlock(DyeColor color, String suffix) {
        return new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.withDefaultNamespace(color.getName() + suffix)));
    }
}
