package nezerx.aspectalchemy.recipe;

import net.minecraft.core.NonNullList;
import net.minecraft.core.RegistryAccess;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionUtils;
import net.minecraft.world.item.crafting.CraftingBookCategory;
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
    public WeaponOilRecipe(ResourceLocation id, CraftingBookCategory category) {
        super(id, category);
    }

    private record MatchedInputs(int weaponSlot, int bottleSlot, ItemStack weapon, ItemStack bottle) {}

    private static List<MobEffectInstance> extractPotionEffects(ItemStack bottle) {
        List<MobEffectInstance> raw = PotionUtils.getMobEffects(bottle);
        if (raw.isEmpty()) {
            return List.of();
        }
        List<MobEffectInstance> copy = new ArrayList<>(raw.size());
        for (MobEffectInstance eff : raw) {
            copy.add(new MobEffectInstance(eff));
        }
        return copy;
    }

    private static boolean isValidPotionBottle(ItemStack stack) {
        if (stack.isEmpty()) {
            return false;
        }
        if (stack.is(Items.POTION)) {
            return !extractPotionEffects(stack).isEmpty();
        }
        if (stack.getItem() instanceof MultiUsePotionItem multi) {
            return multi.getSipsLeft(stack) > 0
                    && !PotionStackAdapter.isEmptyPotion(stack)
                    && !extractPotionEffects(stack).isEmpty();
        }
        return false;
    }

    private static MatchedInputs findInputs(CraftingContainer container) {
        int weaponSlot = -1;
        int bottleSlot = -1;
        ItemStack weapon = ItemStack.EMPTY;
        ItemStack bottle = ItemStack.EMPTY;

        for (int i = 0; i < container.getContainerSize(); i++) {
            ItemStack stack = container.getItem(i);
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
    public boolean matches(CraftingContainer container, Level level) {
        MatchedInputs inputs = findInputs(container);
        if (inputs == null) {
            return false;
        }
        List<MobEffectInstance> effects = extractPotionEffects(inputs.bottle());
        return BattleOilHelper.canApplyOil(inputs.weapon(), effects);
    }

    @Override
    public ItemStack assemble(CraftingContainer container, RegistryAccess registries) {
        MatchedInputs inputs = findInputs(container);
        if (inputs == null) {
            return ItemStack.EMPTY;
        }
        List<MobEffectInstance> effects = extractPotionEffects(inputs.bottle());
        if (effects.isEmpty()) {
            return ItemStack.EMPTY;
        }
        ItemStack result = inputs.weapon().copyWithCount(1);
        int color = PotionStackAdapter.getPotionColor(inputs.bottle()) & 0x00FFFFFF;
        float elongation = BottleEnchantmentHelper.getDurationMultiplier(inputs.bottle());
        if (!BattleOilHelper.applyOilSip(result, effects, color, elongation)) {
            return ItemStack.EMPTY;
        }
        return result;
    }

    @Override
    public NonNullList<ItemStack> getRemainingItems(CraftingContainer container) {
        NonNullList<ItemStack> remainders = NonNullList.withSize(container.getContainerSize(), ItemStack.EMPTY);
        MatchedInputs inputs = findInputs(container);
        if (inputs == null) {
            return remainders;
        }
        ItemStack bottle = inputs.bottle();
        if (bottle.getItem() instanceof MultiUsePotionItem multi) {
            int remaining = multi.getSipsLeft(bottle) - 1;
            if (remaining > 0) {
                ItemStack copy = bottle.copyWithCount(1);
                multi.setSipsLeft(copy, remaining);
                remainders.set(inputs.bottleSlot(), copy);
            } else {
                remainders.set(
                        inputs.bottleSlot(),
                        BottleEnchantmentHelper.copyPreservedNbt(bottle, new ItemStack(multi.getEmptyBottle()))
                );
            }
        } else if (bottle.is(Items.POTION)) {
            remainders.set(inputs.bottleSlot(), new ItemStack(Items.GLASS_BOTTLE));
        }
        return remainders;
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) {
        return width * height >= 2;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return ModRecipes.WEAPON_OIL_SERIALIZER.get();
    }
}
