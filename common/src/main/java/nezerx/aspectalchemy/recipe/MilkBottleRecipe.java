package nezerx.aspectalchemy.recipe;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.ShapelessRecipe;
import nezerx.aspectalchemy.alchemy.BottleEnchantmentHelper;
import nezerx.aspectalchemy.init.ModRecipes;
import nezerx.aspectalchemy.item.MultiUseEmptyBottleItem;
import nezerx.aspectalchemy.item.MultiUseFluidBottleItem;

/**
 * Shapeless recipe subclass for filling empty multi-use flasks with a milk bucket while
 * preserving enchantments and setting {@code SIPS_LEFT} to the bottle's effective max sips.
 */
public class MilkBottleRecipe extends ShapelessRecipe {
    private final String group;
    private final CraftingBookCategory category;
    private final ItemStack result;
    private final NonNullList<Ingredient> ingredients;

    public MilkBottleRecipe(String group, CraftingBookCategory category, ItemStack result, NonNullList<Ingredient> ingredients) {
        super(group, category, result, ingredients);
        this.group = group;
        this.category = category;
        this.result = result;
        this.ingredients = ingredients;
    }

    @Override
    public ItemStack assemble(CraftingInput input, HolderLookup.Provider registries) {
        ItemStack out = super.assemble(input, registries);
        for (int i = 0; i < input.size(); i++) {
            ItemStack candidate = input.getItem(i);
            if (!candidate.isEmpty() && candidate.getItem() instanceof MultiUseEmptyBottleItem) {
                BottleEnchantmentHelper.copyPreservedComponents(candidate, out);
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
        private static final MapCodec<MilkBottleRecipe> CODEC = RecordCodecBuilder.mapCodec(instance ->
                instance.group(
                        Codec.STRING.optionalFieldOf("group", "").forGetter(r -> r.group),
                        CraftingBookCategory.CODEC.fieldOf("category").orElse(CraftingBookCategory.MISC).forGetter(r -> r.category),
                        ItemStack.STRICT_CODEC.fieldOf("result").forGetter(r -> r.result),
                        Ingredient.CODEC_NONEMPTY.listOf().fieldOf("ingredients").forGetter(r -> r.ingredients)
                ).apply(instance, (group, category, result, list) -> {
                    NonNullList<Ingredient> nonNull = NonNullList.create();
                    nonNull.addAll(list);
                    return new MilkBottleRecipe(group, category, result, nonNull);
                })
        );

        public static final StreamCodec<RegistryFriendlyByteBuf, MilkBottleRecipe> STREAM_CODEC =
                StreamCodec.of(Serializer::toNetwork, Serializer::fromNetwork);

        private static MilkBottleRecipe fromNetwork(RegistryFriendlyByteBuf buf) {
            ShapelessRecipe base = RecipeSerializer.SHAPELESS_RECIPE.streamCodec().decode(buf);
            return new MilkBottleRecipe(base.getGroup(), base.category(), base.getResultItem(null).copy(), base.getIngredients());
        }

        private static void toNetwork(RegistryFriendlyByteBuf buf, MilkBottleRecipe recipe) {
            RecipeSerializer.SHAPELESS_RECIPE.streamCodec().encode(buf, recipe);
        }

        @Override
        public MapCodec<MilkBottleRecipe> codec() {
            return CODEC;
        }

        @Override
        public StreamCodec<RegistryFriendlyByteBuf, MilkBottleRecipe> streamCodec() {
            return STREAM_CODEC;
        }
    }
}
