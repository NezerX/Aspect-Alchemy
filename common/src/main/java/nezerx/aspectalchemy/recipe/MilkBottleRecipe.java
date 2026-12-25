package nezerx.aspectalchemy.recipe;

import com.google.gson.JsonObject;
import net.minecraft.core.NonNullList;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.ShapelessRecipe;
import nezerx.aspectalchemy.alchemy.BottleEnchantmentHelper;
import nezerx.aspectalchemy.init.ModRecipes;
import nezerx.aspectalchemy.item.MultiUseEmptyBottleItem;
import nezerx.aspectalchemy.item.MultiUseFluidBottleItem;

/**
 * Shapeless recipe subclass for filling empty multi-use flasks with a milk bucket while
 * preserving {@code "Enchantments"} and {@code "RepairCost"} NBT and setting sips to
 * the bottle's effective max sips.
 */
public class MilkBottleRecipe extends ShapelessRecipe {
    public MilkBottleRecipe(
            ResourceLocation id,
            String group,
            CraftingBookCategory category,
            ItemStack result,
            NonNullList<Ingredient> ingredients
    ) {
        super(id, group, category, result, ingredients);
    }

    @Override
    public ItemStack assemble(CraftingContainer container, RegistryAccess registries) {
        ItemStack out = super.assemble(container, registries);
        for (int i = 0; i < container.getContainerSize(); i++) {
            ItemStack candidate = container.getItem(i);
            if (!candidate.isEmpty() && candidate.getItem() instanceof MultiUseEmptyBottleItem) {
                BottleEnchantmentHelper.copyPreservedNbt(candidate, out);
                break;
            }
        }
        if (out.getItem() instanceof MultiUseFluidBottleItem milkBottle) {
            milkBottle.setSipsLeft(out, milkBottle.getMaxSips(out));
        }
        return out;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return ModRecipes.MILK_BOTTLE_SERIALIZER.get();
    }

    public static final class Serializer implements RecipeSerializer<MilkBottleRecipe> {
        @Override
        public MilkBottleRecipe fromJson(ResourceLocation id, JsonObject json) {
            ShapelessRecipe base = RecipeSerializer.SHAPELESS_RECIPE.fromJson(id, json);
            return new MilkBottleRecipe(
                    id,
                    base.getGroup(),
                    base.category(),
                    base.getResultItem(RegistryAccess.EMPTY).copy(),
                    base.getIngredients()
            );
        }

        @Override
        public MilkBottleRecipe fromNetwork(ResourceLocation id, FriendlyByteBuf buf) {
            ShapelessRecipe base = RecipeSerializer.SHAPELESS_RECIPE.fromNetwork(id, buf);
            return new MilkBottleRecipe(
                    id,
                    base.getGroup(),
                    base.category(),
                    base.getResultItem(RegistryAccess.EMPTY).copy(),
                    base.getIngredients()
            );
        }

        @Override
        public void toNetwork(FriendlyByteBuf buf, MilkBottleRecipe recipe) {
            RecipeSerializer.SHAPELESS_RECIPE.toNetwork(buf, recipe);
        }
    }
}
