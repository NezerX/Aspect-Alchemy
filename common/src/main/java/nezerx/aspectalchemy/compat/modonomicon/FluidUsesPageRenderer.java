package nezerx.aspectalchemy.compat.modonomicon;

import com.klikli_dev.modonomicon.client.gui.book.entry.BookEntryScreen;
import com.klikli_dev.modonomicon.client.render.page.BookPageRenderer;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import nezerx.aspectalchemy.init.ModItems;
import nezerx.aspectalchemy.item.MultiUseFluidBottleItem;

import java.util.List;

public class FluidUsesPageRenderer extends BookPageRenderer<FluidUsesPage> {
    private static final String KEY_WATER_NAME = "book.aspectalchemy.alchemists_guide.guide.fluid_flasks.uses.water.name";
    private static final String KEY_WATER_NOTE = "book.aspectalchemy.alchemists_guide.guide.fluid_flasks.uses.water.note";
    private static final String KEY_HONEY_NAME = "book.aspectalchemy.alchemists_guide.guide.fluid_flasks.uses.honey.name";
    private static final String KEY_HONEY_NOTE = "book.aspectalchemy.alchemists_guide.guide.fluid_flasks.uses.honey.note";
    private static final String KEY_MILK_NAME = "book.aspectalchemy.alchemists_guide.guide.fluid_flasks.uses.milk.name";
    private static final String KEY_MILK_NOTE = "book.aspectalchemy.alchemists_guide.guide.fluid_flasks.uses.milk.note";
    private static final String KEY_LAVA_NAME = "book.aspectalchemy.alchemists_guide.guide.fluid_flasks.uses.lava.name";
    private static final String KEY_LAVA_NOTE = "book.aspectalchemy.alchemists_guide.guide.fluid_flasks.uses.lava.note";

    private static final int LAVA_ITEMS_PER_DRAUGHT = 25;
    private static final int CARD_X = 4, CARD_W = 116, CARD_H = 28, CARD_GAP = 3, START_Y = 16;

    private static List<ItemStack> waterStacks;
    private static List<ItemStack> honeyStacks;
    private static List<ItemStack> milkStacks;
    private static ItemStack lavaStack;

    public FluidUsesPageRenderer(FluidUsesPage page) { super(page); }

    private static void ensureStacksCached() {
        if (waterStacks != null) {
            return;
        }
        waterStacks = List.of(
                new ItemStack(ModItems.WATER_BOTTLE_SMALL.get()),
                new ItemStack(ModItems.WATER_BOTTLE_MEDIUM.get()),
                new ItemStack(ModItems.WATER_BOTTLE_LARGE.get())
        );
        honeyStacks = List.of(
                new ItemStack(ModItems.HONEY_BOTTLE_SMALL.get()),
                new ItemStack(ModItems.HONEY_BOTTLE_MEDIUM.get()),
                new ItemStack(ModItems.HONEY_BOTTLE_LARGE.get())
        );
        milkStacks = List.of(
                new ItemStack(ModItems.MILK_BOTTLE_SMALL.get()),
                new ItemStack(ModItems.MILK_BOTTLE_MEDIUM.get()),
                new ItemStack(ModItems.MILK_BOTTLE_LARGE.get())
        );
        lavaStack = new ItemStack(ModItems.LAVA_BOTTLE_LARGE.get());
    }

    @Override
    public void render(GuiGraphicsExtractor extractor, int mouseX, int mouseY, float partialTicks) {
        ensureStacksCached();
        if (this.page.hasTitle()) renderTitle(extractor, this.page.getTitle(), true, BookEntryScreen.PAGE_WIDTH / 2, 0);
        GuidePageRenderUtils.drawDivider(extractor, 12, 12, BookEntryScreen.PAGE_WIDTH - 24);

        int cycleIdx = ((this.parentScreen != null ? this.parentScreen.getTicksInBook() : 0) / 30) % 3;
        ItemStack waterStack = waterStacks.get(cycleIdx);
        ItemStack honeyStack = honeyStacks.get(cycleIdx);
        ItemStack milkStack = milkStacks.get(cycleIdx);
        int maxSips = lavaStack.getItem() instanceof MultiUseFluidBottleItem bottle ? bottle.getMaxSips() : 4;

        renderFluidCard(extractor, START_Y + 0 * (CARD_H + CARD_GAP), waterStack, Component.translatable(KEY_WATER_NAME), Component.translatable(KEY_WATER_NOTE), mouseX, mouseY);
        renderFluidCard(extractor, START_Y + 1 * (CARD_H + CARD_GAP), honeyStack, Component.translatable(KEY_HONEY_NAME), Component.translatable(KEY_HONEY_NOTE), mouseX, mouseY);
        renderFluidCard(extractor, START_Y + 2 * (CARD_H + CARD_GAP), milkStack, Component.translatable(KEY_MILK_NAME), Component.translatable(KEY_MILK_NOTE), mouseX, mouseY);
        renderFluidCard(extractor, START_Y + 3 * (CARD_H + CARD_GAP), lavaStack, Component.translatable(KEY_LAVA_NAME), Component.translatable(KEY_LAVA_NOTE, LAVA_ITEMS_PER_DRAUGHT * maxSips, LAVA_ITEMS_PER_DRAUGHT), mouseX, mouseY);
    }

    private void renderFluidCard(GuiGraphicsExtractor extractor, int cardY, ItemStack icon, Component title, Component note, int mouseX, int mouseY) {
        GuidePageRenderUtils.drawCard(extractor, CARD_X, cardY, CARD_W, CARD_H);
        int slot = 18, slotX = CARD_X + 5, slotY = cardY + (CARD_H - slot) / 2;
        boolean hov = GuidePageRenderUtils.isHovered(mouseX, mouseY, slotX, slotY, slot, slot);
        GuidePageRenderUtils.drawSlot(extractor, slotX, slotY, slot, hov, false);
        GuidePageRenderUtils.drawScaledItem(extractor, icon, slotX, slotY, slot, 0.90f);
        if (hov) this.parentScreen.setTooltipStack(icon);
        int textX = slotX + slot + 5;
        GuidePageRenderUtils.drawScaledText(extractor, this.font, title, textX, cardY + 5, 0.80f, GuidePageRenderUtils.GOLD_LABEL_COLOR);
        GuidePageRenderUtils.drawScaledText(extractor, this.font, note, textX, cardY + 16, 0.63f, GuidePageRenderUtils.INK_COLOR);
    }
}
