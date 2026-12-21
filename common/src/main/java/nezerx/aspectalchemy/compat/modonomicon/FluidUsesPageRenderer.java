package nezerx.aspectalchemy.compat.modonomicon;

import com.klikli_dev.modonomicon.client.gui.book.entry.BookEntryScreen;
import com.klikli_dev.modonomicon.client.render.page.BookPageRenderer;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import nezerx.aspectalchemy.init.ModItems;
import nezerx.aspectalchemy.item.MultiUseFluidBottleItem;

import java.util.List;

/**
 * Client-side renderer for {@link FluidUsesPage}.
 * Stacks 4 compact parchment cards (Water, Honey, Milk, Lava) cleanly across y=16..137.
 */
public class FluidUsesPageRenderer extends BookPageRenderer<FluidUsesPage> {
    private static final String KEY_WATER_NAME = "book.aspectalchemy.alchemists_guide.guide.fluid_flasks.uses.water.name";
    private static final String KEY_WATER_NOTE = "book.aspectalchemy.alchemists_guide.guide.fluid_flasks.uses.water.note";
    private static final String KEY_HONEY_NAME = "book.aspectalchemy.alchemists_guide.guide.fluid_flasks.uses.honey.name";
    private static final String KEY_HONEY_NOTE = "book.aspectalchemy.alchemists_guide.guide.fluid_flasks.uses.honey.note";
    private static final String KEY_MILK_NAME = "book.aspectalchemy.alchemists_guide.guide.fluid_flasks.uses.milk.name";
    private static final String KEY_MILK_NOTE = "book.aspectalchemy.alchemists_guide.guide.fluid_flasks.uses.milk.note";
    private static final String KEY_LAVA_NAME = "book.aspectalchemy.alchemists_guide.guide.fluid_flasks.uses.lava.name";
    private static final String KEY_LAVA_NOTE = "book.aspectalchemy.alchemists_guide.guide.fluid_flasks.uses.lava.note";

    // Matching AbstractFurnaceBlockEntityMixin.ASPECTALCHEMY$LAVA_SIP_BURN_TICKS (5000 / 200 = 25 items per draught)
    private static final int LAVA_ITEMS_PER_DRAUGHT = 25;

    private static final int CARD_X = 4;
    private static final int CARD_W = 116;
    private static final int CARD_H = 28;
    private static final int CARD_GAP = 3;
    private static final int START_Y = 16;

    public FluidUsesPageRenderer(FluidUsesPage page) {
        super(page);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTicks) {
        if (this.page.hasTitle()) {
            renderTitle(graphics, this.page.getTitle(), true, BookEntryScreen.PAGE_WIDTH / 2, 0);
        }
        GuidePageRenderUtils.drawDivider(graphics, 12, 12, BookEntryScreen.PAGE_WIDTH - 24);

        int ticks = this.parentScreen != null ? this.parentScreen.getTicksInBook() : 0;
        int cycleIdx = (ticks / 30) % 3;

        ItemStack waterStack = List.of(
                new ItemStack(ModItems.WATER_BOTTLE_SMALL.get()),
                new ItemStack(ModItems.WATER_BOTTLE_MEDIUM.get()),
                new ItemStack(ModItems.WATER_BOTTLE_LARGE.get())
        ).get(cycleIdx);

        ItemStack honeyStack = List.of(
                new ItemStack(ModItems.HONEY_BOTTLE_SMALL.get()),
                new ItemStack(ModItems.HONEY_BOTTLE_MEDIUM.get()),
                new ItemStack(ModItems.HONEY_BOTTLE_LARGE.get())
        ).get(cycleIdx);

        ItemStack milkStack = List.of(
                new ItemStack(ModItems.MILK_BOTTLE_SMALL.get()),
                new ItemStack(ModItems.MILK_BOTTLE_MEDIUM.get()),
                new ItemStack(ModItems.MILK_BOTTLE_LARGE.get())
        ).get(cycleIdx);

        ItemStack lavaStack = new ItemStack(ModItems.LAVA_BOTTLE_LARGE.get());
        int maxSips = lavaStack.getItem() instanceof MultiUseFluidBottleItem bottle ? bottle.getMaxSips() : 4;
        int totalItems = LAVA_ITEMS_PER_DRAUGHT * maxSips;

        renderFluidCard(graphics, START_Y + 0 * (CARD_H + CARD_GAP), waterStack,
                Component.translatable(KEY_WATER_NAME), Component.translatable(KEY_WATER_NOTE), mouseX, mouseY);
        renderFluidCard(graphics, START_Y + 1 * (CARD_H + CARD_GAP), honeyStack,
                Component.translatable(KEY_HONEY_NAME), Component.translatable(KEY_HONEY_NOTE), mouseX, mouseY);
        renderFluidCard(graphics, START_Y + 2 * (CARD_H + CARD_GAP), milkStack,
                Component.translatable(KEY_MILK_NAME), Component.translatable(KEY_MILK_NOTE), mouseX, mouseY);
        renderFluidCard(graphics, START_Y + 3 * (CARD_H + CARD_GAP), lavaStack,
                Component.translatable(KEY_LAVA_NAME), Component.translatable(KEY_LAVA_NOTE, totalItems, LAVA_ITEMS_PER_DRAUGHT), mouseX, mouseY);
    }

    private void renderFluidCard(
            GuiGraphics graphics,
            int cardY,
            ItemStack icon,
            Component title,
            Component note,
            int mouseX,
            int mouseY
    ) {
        GuidePageRenderUtils.drawCard(graphics, CARD_X, cardY, CARD_W, CARD_H);

        int slot = 18;
        int slotX = CARD_X + 5;
        int slotY = cardY + (CARD_H - slot) / 2;
        boolean hov = GuidePageRenderUtils.isHovered(mouseX, mouseY, slotX, slotY, slot, slot);
        GuidePageRenderUtils.drawSlot(graphics, slotX, slotY, slot, hov, false);
        GuidePageRenderUtils.drawScaledItem(graphics, icon, slotX, slotY, slot, 0.90f);
        if (hov) {
            this.parentScreen.setTooltipStack(icon);
        }

        int textX = slotX + slot + 5;
        GuidePageRenderUtils.drawScaledText(
                graphics, this.font, title,
                textX, cardY + 5, 0.80f, GuidePageRenderUtils.GOLD_LABEL_COLOR
        );
        GuidePageRenderUtils.drawScaledText(
                graphics, this.font, note,
                textX, cardY + 16, 0.63f, GuidePageRenderUtils.INK_COLOR
        );
    }
}
