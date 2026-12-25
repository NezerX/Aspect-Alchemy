package nezerx.aspectalchemy.init;

import dev.architectury.registry.registries.DeferredRegister;
import dev.architectury.registry.registries.RegistrySupplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.SimpleCraftingRecipeSerializer;
import nezerx.aspectalchemy.AspectAlchemyMod;
import nezerx.aspectalchemy.recipe.HoneyBlockBottleRecipe;
import nezerx.aspectalchemy.recipe.MilkBottleRecipe;
import nezerx.aspectalchemy.recipe.WeaponOilRecipe;

public final class ModRecipes {
    public static final DeferredRegister<RecipeSerializer<?>> RECIPE_SERIALIZERS =
            DeferredRegister.create(AspectAlchemyMod.MOD_ID, Registries.RECIPE_SERIALIZER);

    public static final RegistrySupplier<RecipeSerializer<HoneyBlockBottleRecipe>> HONEY_BLOCK_BOTTLE_SERIALIZER =
            RECIPE_SERIALIZERS.register("crafting_special_honey_block",
                    () -> new SimpleCraftingRecipeSerializer<>(HoneyBlockBottleRecipe::new));

    public static final RegistrySupplier<RecipeSerializer<MilkBottleRecipe>> MILK_BOTTLE_SERIALIZER =
            RECIPE_SERIALIZERS.register("milk_bottle_shapeless",
                    MilkBottleRecipe.Serializer::new);

    public static final RegistrySupplier<RecipeSerializer<WeaponOilRecipe>> WEAPON_OIL_SERIALIZER =
            RECIPE_SERIALIZERS.register("crafting_special_weapon_oil",
                    () -> new SimpleCraftingRecipeSerializer<>(WeaponOilRecipe::new));

    private ModRecipes() {}

    public static void register() {
        RECIPE_SERIALIZERS.register();
    }
}
