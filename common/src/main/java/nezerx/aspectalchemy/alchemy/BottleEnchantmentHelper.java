package nezerx.aspectalchemy.alchemy;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import nezerx.aspectalchemy.init.ModEnchantments;
import nezerx.aspectalchemy.item.MultiUseEmptyBottleItem;
import nezerx.aspectalchemy.item.MultiUseFluidBottleItem;
import nezerx.aspectalchemy.item.MultiUsePotionItem;

/**
 * Shared helper for the 4 Java bottle enchantments (Capacity, Elongation, Frugality, Quick Sip)
 * and safe 1.20.1 NBT preservation across bottle fill/drain/craft/furnace/brewing transitions.
 */
public final class BottleEnchantmentHelper {
    public static final int BOTTLE_ENCHANTMENT_VALUE = 12;

    private static final String TAG_ENCHANTMENTS = "Enchantments";
    private static final String TAG_REPAIR_COST = "RepairCost";

    private BottleEnchantmentHelper() {}

    public static boolean isBottleItem(Item item) {
        return item instanceof MultiUseEmptyBottleItem
                || item instanceof MultiUsePotionItem
                || item instanceof MultiUseFluidBottleItem;
    }

    public static int getLevel(ItemStack stack, Enchantment enchantment) {
        if (stack.isEmpty() || enchantment == null) {
            return 0;
        }
        return EnchantmentHelper.getItemEnchantmentLevel(enchantment, stack);
    }

    public static int getEffectiveMaxSips(ItemStack stack, int baseMaxSips) {
        int capacity = ModEnchantments.CAPACITY.isPresent()
                ? getLevel(stack, ModEnchantments.CAPACITY.get())
                : 0;
        return Math.max(1, baseMaxSips + capacity);
    }

    /**
     * Returns the duration multiplier for non-instant potion effects (reusable by battle oil).
     * Level 0 -> 1.0x, I -> 1.2x, II -> 1.4x, III -> 1.6x.
     */
    public static float getDurationMultiplier(ItemStack stack) {
        int elongation = ModEnchantments.ELONGATION.isPresent()
                ? getLevel(stack, ModEnchantments.ELONGATION.get())
                : 0;
        return 1.0f + 0.20f * Math.max(0, elongation);
    }

    /**
     * Scales drinking animation duration down for Quick Sip.
     * Water/Potion/Lava/Milk (32): I -> 24, II -> 16.
     * Honey (40): I -> 30, II -> 20.
     */
    public static int getDrinkDuration(ItemStack stack, int baseTicks) {
        int quickSip = ModEnchantments.QUICK_SIP.isPresent()
                ? getLevel(stack, ModEnchantments.QUICK_SIP.get())
                : 0;
        if (quickSip <= 0) {
            return baseTicks;
        }
        float factor = Math.max(0.25f, 1.0f - 0.25f * quickSip);
        return Math.max(8, Math.round(baseTicks * factor));
    }

    /**
     * Drink-only Frugality chance to avoid spending 1 sip.
     * Level 1 -> 15%, Level 2+ -> 25%.
     */
    public static boolean shouldPreserveSipOnDrink(ItemStack stack, RandomSource random) {
        int frugality = ModEnchantments.FRUGALITY.isPresent()
                ? getLevel(stack, ModEnchantments.FRUGALITY.get())
                : 0;
        if (frugality <= 0) {
            return false;
        }
        float chance = frugality == 1 ? 0.15f : 0.25f;
        return random.nextFloat() < chance;
    }

    /**
     * Copies {@code "Enchantments"} and {@code "RepairCost"} NBT from {@code from} to {@code to}
     * without clobbering target {@code AspectSips}, {@code AspectMaxSips},
     * {@code CustomPotionEffects}, {@code CustomPotionColor}, or custom hover name.
     */
    public static ItemStack copyPreservedNbt(ItemStack from, ItemStack to) {
        if (from.isEmpty() || to.isEmpty()) {
            return to;
        }
        CompoundTag fromTag = from.getTag();
        if (fromTag == null) {
            return to;
        }
        if (fromTag.contains(TAG_ENCHANTMENTS, Tag.TAG_LIST)) {
            ListTag enchants = fromTag.getList(TAG_ENCHANTMENTS, Tag.TAG_COMPOUND);
            if (!enchants.isEmpty()) {
                to.getOrCreateTag().put(TAG_ENCHANTMENTS, enchants.copy());
            }
        }
        if (fromTag.contains(TAG_REPAIR_COST, Tag.TAG_INT)) {
            int repairCost = fromTag.getInt(TAG_REPAIR_COST);
            if (repairCost > 0) {
                to.getOrCreateTag().putInt(TAG_REPAIR_COST, repairCost);
            }
        }
        return to;
    }
}
