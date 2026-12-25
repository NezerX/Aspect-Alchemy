package nezerx.aspectalchemy.recipe;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;
import nezerx.aspectalchemy.alchemy.BattleOilHelper;
import nezerx.aspectalchemy.alchemy.BottleEnchantmentHelper;
import nezerx.aspectalchemy.init.ModRecipes;
import nezerx.aspectalchemy.item.MultiUsePotionItem;
import nezerx.aspectalchemy.item.PotionStackAdapter;

import java.util.ArrayList;
import java.util.List;

/**
 * Shapeless crafting recipe applying {@code +1} sip of a vanilla {@link Items#POTION} or
 * {@link MultiUsePotionItem} onto a {@code #aspectalchemy:coatable_weapons} item as battle oil.
 */
public class WeaponOilRecipe extends CustomRecipe {
    public static final WeaponOilRecipe INSTANCE = new WeaponOilRecipe();
    public static final MapCodec<WeaponOilRecipe> MAP_CODEC = MapCodec.unit(INSTANCE);
    public static final StreamCodec<RegistryFriendlyByteBuf, WeaponOilRecipe> STREAM_CODEC = StreamCodec.unit(INSTANCE);
    public static final RecipeSerializer<WeaponOilRecipe> SERIALIZER = new RecipeSerializer<>(MAP_CODEC, STREAM_CODEC);

    public WeaponOilRecipe() {
        super();
    }

    @Override
    public CraftingBookCategory category() {
        return CraftingBookCategory.EQUIPMENT;
    }

    private static List<MobEffectInstance> extractPotionEffects(ItemStack bottle) {
        PotionContents contents = bottle.get(DataComponents.POTION_CONTENTS);
        if (contents == null) {
            return List.of();
        }
        List<MobEffectInstance> list = new ArrayList<>();
        for (MobEffectInstance eff : contents.getAllEffects()) {
            list.add(new MobEffectInstance(eff));
        }
        return list;
    }

    private static boolean isValidPotionBottle(ItemStack stack) {
        if (stack.isEmpty()) {
            return false;
        }
        if (stack.is(Items.POTION)) {
            return !extractPotionEffects(stack).isEmpty();
        }
        if (stack.getItem() instanceof MultiUsePotionItem multi) {
            return multi.getSipsLeft(stack) > 0 && !PotionStackAdapter.isEmptyPotion(stack) && !extractPotionEffects(stack).isEmpty();
        }
        return false;
    }

    private record MatchedInputs(int weaponSlot, int bottleSlot, ItemStack weapon, ItemStack bottle) {}

    private static MatchedInputs findInputs(CraftingInput input) {
        int weaponSlot = -1;
        int bottleSlot = -1;
        ItemStack weapon = ItemStack.EMPTY;
        ItemStack bottle = ItemStack.EMPTY;

        for (int i = 0; i < input.size(); i++) {
            ItemStack stack = input.getItem(i);
            if (stack.isEmpty()) {
                continue;
            }
            if (BattleOilHelper.isCoatable(stack)) {
                if (weaponSlot >= 0) return null;
                weaponSlot = i;
                weapon = stack;
            } else if (isValidPotionBottle(stack)) {
                if (bottleSlot >= 0) return null;
                bottleSlot = i;
                bottle = stack;
            } else {
                return null;
            }
        }
        if (weaponSlot < 0 || bottleSlot < 0) {
            return null;
        }
        return new MatchedInputs(weaponSlot, bottleSlot, weapon, bottle);
    }

    @Override
    public boolean matches(CraftingInput input, Level level) {
        MatchedInputs matched = findInputs(input);
        if (matched == null) {
            return false;
        }
        List<MobEffectInstance> effects = extractPotionEffects(matched.bottle());
        return BattleOilHelper.canApplyOil(matched.weapon(), effects);
    }

    @Override
    public ItemStack assemble(CraftingInput input) {
        MatchedInputs matched = findInputs(input);
        if (matched == null) {
            return ItemStack.EMPTY;
        }
        ItemStack result = matched.weapon().copyWithCount(1);
        List<MobEffectInstance> effects = extractPotionEffects(matched.bottle());
        int color = PotionStackAdapter.getPotionColor(matched.bottle());
        float elongation = BottleEnchantmentHelper.getDurationMultiplier(matched.bottle());
        if (!BattleOilHelper.applyOilSip(result, effects, color, elongation)) {
            return ItemStack.EMPTY;
        }
        return result;
    }

    @Override
    public NonNullList<ItemStack> getRemainingItems(CraftingInput input) {
        NonNullList<ItemStack> remainders = NonNullList.withSize(input.size(), ItemStack.EMPTY);
        MatchedInputs matched = findInputs(input);
        if (matched == null) {
            return remainders;
        }
        ItemStack bottle = matched.bottle();
        if (bottle.getItem() instanceof MultiUsePotionItem multi) {
            int remaining = multi.getSipsLeft(bottle) - 1;
            if (remaining > 0) {
                ItemStack copy = bottle.copyWithCount(1);
                multi.setSipsLeft(copy, remaining);
                remainders.set(matched.bottleSlot(), copy);
            } else {
                ItemStack empty = BottleEnchantmentHelper.copyPreservedComponents(bottle, new ItemStack(multi.getEmptyBottle()));
                remainders.set(matched.bottleSlot(), empty);
            }
        } else if (bottle.is(Items.POTION)) {
            remainders.set(matched.bottleSlot(), new ItemStack(Items.GLASS_BOTTLE));
        }
        return remainders;
    }

    @Override
    @SuppressWarnings("unchecked")
    public RecipeSerializer<WeaponOilRecipe> getSerializer() {
        return ModRecipes.WEAPON_OIL_SERIALIZER.get() != null
                ? (RecipeSerializer<WeaponOilRecipe>) ModRecipes.WEAPON_OIL_SERIALIZER.get()
                : SERIALIZER;
    }
}
