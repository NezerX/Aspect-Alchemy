package nezerx.aspectalchemy.client;

import net.minecraft.core.component.DataComponents;
import net.minecraft.util.Mth;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import nezerx.aspectalchemy.alchemy.AlchemyEngine;
import nezerx.aspectalchemy.init.ModItems;
import nezerx.aspectalchemy.item.MultiUseFluidBottleItem;
import nezerx.aspectalchemy.item.MultiUsePotionItem;
import nezerx.aspectalchemy.item.PotionStackAdapter;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Pure-common UI state for the contextual 4-size Creative potion picker popup.
 * Contains zero loader, viewer, or Modonomicon imports.
 */
public final class CreativePotionPickerState {
    public static final int VARIANT_COUNT = 4;
    public static final int PADDING = 4;
    public static final int CELL_SIZE = 18;
    public static final int CELL_GAP = 2;
    public static final int POPUP_WIDTH = PADDING * 2 + VARIANT_COUNT * CELL_SIZE + (VARIANT_COUNT - 1) * CELL_GAP; // 86
    public static final int POPUP_HEIGHT = PADDING * 2 + CELL_SIZE; // 26
    public static final int[] SIP_BADGES = {1, 2, 3, 4};

    private static boolean open = false;
    private static @Nullable ItemStack basePotion = null;
    private static List<ItemStack> variants = List.of();
    private static int anchorScreenX = 0;
    private static int anchorScreenY = 0;

    private CreativePotionPickerState() {}

    public static boolean isEligiblePotion(ItemStack stack) {
        if (stack.isEmpty() || !stack.is(Items.POTION)) {
            return false;
        }
        if (PotionStackAdapter.isWaterBottle(stack)) {
            return true;
        }
        PotionContents contents = stack.get(DataComponents.POTION_CONTENTS);
        return contents != null && contents.hasEffects();
    }

    public static void open(ItemStack clickedPotion, int slotScreenX, int slotScreenY) {
        if (!isEligiblePotion(clickedPotion)) {
            close();
            return;
        }
        basePotion = clickedPotion.copyWithCount(1);
        variants = buildVariants(basePotion);
        anchorScreenX = slotScreenX;
        anchorScreenY = slotScreenY;
        open = true;
    }

    public static void close() {
        open = false;
        basePotion = null;
        variants = List.of();
    }

    public static boolean isOpen() {
        return open && basePotion != null && variants.size() == VARIANT_COUNT;
    }

    public static List<ItemStack> getVariants() {
        return variants;
    }

    public static ItemStack getVariant(int index) {
        if (index < 0 || index >= variants.size()) {
            return ItemStack.EMPTY;
        }
        return variants.get(index);
    }

    public static int getPopupX(int screenWidth) {
        int desired = anchorScreenX + 8 - POPUP_WIDTH / 2;
        return Mth.clamp(desired, 4, Math.max(4, screenWidth - POPUP_WIDTH - 4));
    }

    public static int getPopupY(int screenHeight) {
        int above = anchorScreenY - POPUP_HEIGHT - 4;
        int desired = above >= 4 ? above : anchorScreenY + 20;
        return Mth.clamp(desired, 4, Math.max(4, screenHeight - POPUP_HEIGHT - 4));
    }

    public static int getCellX(int popupX, int index) {
        return popupX + PADDING + index * (CELL_SIZE + CELL_GAP);
    }

    public static int getCellY(int popupY) {
        return popupY + PADDING;
    }

    public static boolean isInsidePopup(double mouseX, double mouseY, int screenWidth, int screenHeight) {
        if (!isOpen()) {
            return false;
        }
        int px = getPopupX(screenWidth);
        int py = getPopupY(screenHeight);
        return mouseX >= px && mouseX < px + POPUP_WIDTH && mouseY >= py && mouseY < py + POPUP_HEIGHT;
    }

    public static int getHoveredCellIndex(double mouseX, double mouseY, int screenWidth, int screenHeight) {
        if (!isOpen()) {
            return -1;
        }
        int px = getPopupX(screenWidth);
        int py = getPopupY(screenHeight);
        int cy = getCellY(py);
        if (mouseY < cy || mouseY >= cy + CELL_SIZE) {
            return -1;
        }
        for (int i = 0; i < VARIANT_COUNT; i++) {
            int cx = getCellX(px, i);
            if (mouseX >= cx && mouseX < cx + CELL_SIZE) {
                return i;
            }
        }
        return -1;
    }

    private static List<ItemStack> buildVariants(ItemStack base) {
        ItemStack one = base.copyWithCount(1);
        if (PotionStackAdapter.isWaterBottle(base)) {
            return List.of(
                    one,
                    createFullFluid(ModItems.WATER_BOTTLE_SMALL.get()),
                    createFullFluid(ModItems.WATER_BOTTLE_MEDIUM.get()),
                    createFullFluid(ModItems.WATER_BOTTLE_LARGE.get())
            );
        }

        PotionContents contents = base.getOrDefault(DataComponents.POTION_CONTENTS, PotionContents.EMPTY);
        AlchemyEngine.BrewResult brew = AlchemyEngine.fromPotionContents(contents);
        return List.of(
                one,
                createFullPotion(ModItems.POTION_SMALL.get(), base, brew),
                createFullPotion(ModItems.POTION_MEDIUM.get(), base, brew),
                createFullPotion(ModItems.POTION_LARGE.get(), base, brew)
        );
    }

    private static ItemStack createFullFluid(Item item) {
        ItemStack stack = new ItemStack(item);
        if (item instanceof MultiUseFluidBottleItem fluid) {
            int max = fluid.getMaxSips(stack);
            PotionStackAdapter.setSipsLeft(stack, max, max);
        }
        return stack;
    }

    private static ItemStack createFullPotion(Item item, ItemStack source, AlchemyEngine.BrewResult brew) {
        ItemStack stack = PotionStackAdapter.createPotionStack(item, brew);
        if (item instanceof MultiUsePotionItem multi) {
            int max = multi.getMaxSips(stack);
            PotionStackAdapter.setSipsLeft(stack, max, max);
        }
        if (source.has(DataComponents.CUSTOM_NAME)) {
            stack.set(DataComponents.CUSTOM_NAME, source.get(DataComponents.CUSTOM_NAME));
        }
        return stack;
    }
}
