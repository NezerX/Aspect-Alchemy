package nezerx.aspectalchemy.recipe;

import net.minecraft.core.NonNullList;
import net.minecraft.core.RegistryAccess;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;
import nezerx.aspectalchemy.alchemy.BottleEnchantmentHelper;
import nezerx.aspectalchemy.init.ModRecipes;
import nezerx.aspectalchemy.item.MultiUseFluidBottleItem;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public class HoneyBlockBottleRecipe extends CustomRecipe {
    private static final int REQUIRED_SIPS = 4;

    public HoneyBlockBottleRecipe(ResourceLocation id, CraftingBookCategory category) {
        super(id, category);
    }

    private static int getHoneySips(ItemStack stack) {
        if (stack.isEmpty()) {
            return 0;
        }
        if (stack.is(Items.HONEY_BOTTLE)) {
            return 1;
        }
        if (stack.getItem() instanceof MultiUseFluidBottleItem bottle
                && bottle.getFluidKind() == MultiUseFluidBottleItem.FluidKind.HONEY) {
            return bottle.getSipsLeft(stack);
        }
        return -1;
    }

    @Override
    public boolean matches(CraftingContainer container, Level level) {
        int totalSips = 0;
        int minSips = Integer.MAX_VALUE;
        boolean hasMultiUseHoney = false;

        for (int i = 0; i < container.getContainerSize(); i++) {
            ItemStack stack = container.getItem(i);
            if (stack.isEmpty()) {
                continue;
            }
            int sips = getHoneySips(stack);
            if (sips <= 0) {
                return false;
            }
            if (stack.getItem() instanceof MultiUseFluidBottleItem) {
                hasMultiUseHoney = true;
            }
            totalSips += sips;
            if (sips < minSips) {
                minSips = sips;
            }
        }

        if (!hasMultiUseHoney || totalSips < REQUIRED_SIPS) {
            return false;
        }
        // Reject redundant bottles: removing even the smallest bottle must drop total below 4 sips
        return totalSips - minSips < REQUIRED_SIPS;
    }

    @Override
    public ItemStack assemble(CraftingContainer container, RegistryAccess registries) {
        return new ItemStack(Items.HONEY_BLOCK);
    }

    @Override
    public NonNullList<ItemStack> getRemainingItems(CraftingContainer container) {
        NonNullList<ItemStack> remainders = NonNullList.withSize(container.getContainerSize(), ItemStack.EMPTY);
        List<int[]> slotsBySips = new ArrayList<>();

        for (int i = 0; i < container.getContainerSize(); i++) {
            ItemStack stack = container.getItem(i);
            if (stack.isEmpty()) {
                continue;
            }
            int sips = getHoneySips(stack);
            if (sips > 0) {
                slotsBySips.add(new int[]{i, sips});
            }
        }

        // Drain lowest-sip bottles first, tie-breaking by slot order
        slotsBySips.sort(Comparator.comparingInt((int[] a) -> a[1]).thenComparingInt(a -> a[0]));

        int sipsToConsume = REQUIRED_SIPS;
        for (int[] entry : slotsBySips) {
            int slotIndex = entry[0];
            int currentSips = entry[1];
            ItemStack stack = container.getItem(slotIndex);

            int consume = Math.min(sipsToConsume, currentSips);
            sipsToConsume -= consume;
            int remaining = currentSips - consume;

            if (stack.getItem() instanceof MultiUseFluidBottleItem bottle) {
                if (remaining > 0) {
                    ItemStack copy = stack.copyWithCount(1);
                    bottle.setSipsLeft(copy, remaining);
                    remainders.set(slotIndex, copy);
                } else {
                    remainders.set(slotIndex, BottleEnchantmentHelper.copyPreservedNbt(stack, new ItemStack(bottle.getEmptyBottle())));
                }
            } else if (stack.is(Items.HONEY_BOTTLE)) {
                remainders.set(slotIndex, new ItemStack(Items.GLASS_BOTTLE));
            }
        }

        return remainders;
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) {
        return width * height >= 1;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return ModRecipes.HONEY_BLOCK_BOTTLE_SERIALIZER.get();
    }
}
