package nezerx.aspectalchemy.recipe;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.NonNullList;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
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

    public static final HoneyBlockBottleRecipe INSTANCE = new HoneyBlockBottleRecipe();
    public static final MapCodec<HoneyBlockBottleRecipe> MAP_CODEC = MapCodec.unit(INSTANCE);
    public static final StreamCodec<RegistryFriendlyByteBuf, HoneyBlockBottleRecipe> STREAM_CODEC = StreamCodec.unit(INSTANCE);
    public static final RecipeSerializer<HoneyBlockBottleRecipe> SERIALIZER = new RecipeSerializer<>(MAP_CODEC, STREAM_CODEC);

    public HoneyBlockBottleRecipe() {
        super();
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
    public boolean matches(CraftingInput input, Level level) {
        int totalSips = 0;
        int minSips = Integer.MAX_VALUE;
        boolean hasMultiUseHoney = false;

        for (int i = 0; i < input.size(); i++) {
            ItemStack stack = input.getItem(i);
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
    public ItemStack assemble(CraftingInput input) {
        return new ItemStack(Items.HONEY_BLOCK);
    }

    @Override
    public NonNullList<ItemStack> getRemainingItems(CraftingInput input) {
        NonNullList<ItemStack> remainders = NonNullList.withSize(input.size(), ItemStack.EMPTY);
        List<int[]> slotsBySips = new ArrayList<>();

        for (int i = 0; i < input.size(); i++) {
            ItemStack stack = input.getItem(i);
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
            ItemStack stack = input.getItem(slotIndex);

            int consume = Math.min(sipsToConsume, currentSips);
            sipsToConsume -= consume;
            int remaining = currentSips - consume;

            if (stack.getItem() instanceof MultiUseFluidBottleItem bottle) {
                if (remaining > 0) {
                    ItemStack copy = stack.copyWithCount(1);
                    bottle.setSipsLeft(copy, remaining);
                    remainders.set(slotIndex, copy);
                } else {
                    remainders.set(slotIndex, BottleEnchantmentHelper.copyPreservedComponents(stack, new ItemStack(bottle.getEmptyBottle())));
                }
            } else if (stack.is(Items.HONEY_BOTTLE)) {
                remainders.set(slotIndex, new ItemStack(Items.GLASS_BOTTLE));
            }
        }

        return remainders;
    }

    @Override
    public RecipeSerializer<HoneyBlockBottleRecipe> getSerializer() {
        return ModRecipes.HONEY_BLOCK_BOTTLE_SERIALIZER.get() != null
                ? (RecipeSerializer<HoneyBlockBottleRecipe>) ModRecipes.HONEY_BLOCK_BOTTLE_SERIALIZER.get()
                : SERIALIZER;
    }
}
