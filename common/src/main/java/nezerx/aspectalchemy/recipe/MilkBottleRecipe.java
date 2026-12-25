package nezerx.aspectalchemy.recipe;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.ShapelessRecipe;
import nezerx.aspectalchemy.alchemy.BottleEnchantmentHelper;
import nezerx.aspectalchemy.init.ModRecipes;
import nezerx.aspectalchemy.item.MultiUseEmptyBottleItem;
import nezerx.aspectalchemy.item.MultiUseFluidBottleItem;

import java.util.List;

/**
 * Shapeless recipe subclass for filling empty multi-use flasks with a milk bucket while
 * preserving enchantments and setting {@code SIPS_LEFT} to the bottle's effective max sips.
 */
public class MilkBottleRecipe extends ShapelessRecipe {
    private final ItemStackTemplate milkResult;
    private final List<Ingredient> milkIngredients;

    public static final MapCodec<MilkBottleRecipe> MAP_CODEC = RecordCodecBuilder.mapCodec(instance ->
            instance.group(
                    Recipe.CommonInfo.MAP_CODEC.forGetter(r -> r.commonInfo),
                    CraftingRecipe.CraftingBookInfo.MAP_CODEC.forGetter(r -> r.bookInfo),
                    ItemStackTemplate.CODEC.fieldOf("result").forGetter(r -> r.milkResult),
                    Ingredient.CODEC.listOf(1, 9).fieldOf("ingredients").forGetter(r -> r.milkIngredients)
            ).apply(instance, MilkBottleRecipe::new)
    );

    public static final StreamCodec<RegistryFriendlyByteBuf, MilkBottleRecipe> STREAM_CODEC = StreamCodec.composite(
            Recipe.CommonInfo.STREAM_CODEC, r -> r.commonInfo,
            CraftingRecipe.CraftingBookInfo.STREAM_CODEC, r -> r.bookInfo,
            ItemStackTemplate.STREAM_CODEC, r -> r.milkResult,
            Ingredient.CONTENTS_STREAM_CODEC.apply(ByteBufCodecs.list()), r -> r.milkIngredients,
            MilkBottleRecipe::new
    );

    public static final RecipeSerializer<MilkBottleRecipe> SERIALIZER = new RecipeSerializer<>(MAP_CODEC, STREAM_CODEC);

    public MilkBottleRecipe(
            Recipe.CommonInfo commonInfo,
            CraftingRecipe.CraftingBookInfo bookInfo,
            ItemStackTemplate result,
            List<Ingredient> ingredients
    ) {
        super(commonInfo, bookInfo, result, ingredients);
        this.milkResult = result;
        this.milkIngredients = ingredients;
    }

    @Override
    public ItemStack assemble(CraftingInput input) {
        ItemStack out = super.assemble(input);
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
    @SuppressWarnings("unchecked")
    public RecipeSerializer<ShapelessRecipe> getSerializer() {
        return ModRecipes.MILK_BOTTLE_SERIALIZER.get() != null
                ? (RecipeSerializer<ShapelessRecipe>) (RecipeSerializer<?>) ModRecipes.MILK_BOTTLE_SERIALIZER.get()
                : (RecipeSerializer<ShapelessRecipe>) (RecipeSerializer<?>) SERIALIZER;
    }
}
