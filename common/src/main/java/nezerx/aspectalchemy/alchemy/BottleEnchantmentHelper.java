package nezerx.aspectalchemy.alchemy;

import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import nezerx.aspectalchemy.AspectAlchemyMod;

/**
 * Shared helper for the 4 data-driven bottle enchantments (Capacity, Elongation, Frugality, Quick Sip)
 * and safe component preservation across bottle fill/drain/craft/furnace/brewing transitions.
 *
 * <p>Reads directly from {@link DataComponents#ENCHANTMENTS} by {@link ResourceLocation} key so
 * helpers work safely on both client and server (including tooltips, item bars, and fluid handlers)
 * without requiring a {@code RegistryAccess}.
 */
public final class BottleEnchantmentHelper {
    public static final int BOTTLE_ENCHANTMENT_VALUE = 12;

    public static final ResourceLocation CAPACITY_ID =
            ResourceLocation.fromNamespaceAndPath(AspectAlchemyMod.MOD_ID, "capacity");
    public static final ResourceLocation ELONGATION_ID =
            ResourceLocation.fromNamespaceAndPath(AspectAlchemyMod.MOD_ID, "elongation");
    public static final ResourceLocation FRUGALITY_ID =
            ResourceLocation.fromNamespaceAndPath(AspectAlchemyMod.MOD_ID, "frugality");
    public static final ResourceLocation QUICK_SIP_ID =
            ResourceLocation.fromNamespaceAndPath(AspectAlchemyMod.MOD_ID, "quick_sip");

    private BottleEnchantmentHelper() {}

    public static int getLevel(ItemStack stack, ResourceLocation enchantmentId) {
        if (stack.isEmpty()) {
            return 0;
        }
        ItemEnchantments enchantments = stack.get(DataComponents.ENCHANTMENTS);
        if (enchantments == null || enchantments.isEmpty()) {
            return 0;
        }
        for (var entry : enchantments.entrySet()) {
            Holder<Enchantment> holder = entry.getKey();
            if (holder.unwrapKey().map(key -> key.location().equals(enchantmentId)).orElse(false)) {
                return entry.getIntValue();
            }
        }
        return 0;
    }

    public static int getEffectiveMaxSips(ItemStack stack, int baseMaxSips) {
        int capacity = getLevel(stack, CAPACITY_ID);
        return Math.max(1, baseMaxSips + capacity);
    }

    /**
     * Returns the duration multiplier for non-instant potion effects (reusable by battle oil).
     * Level 0 -> 1.0x, I -> 1.2x, II -> 1.4x, III -> 1.6x.
     */
    public static float getDurationMultiplier(ItemStack stack) {
        int elongation = getLevel(stack, ELONGATION_ID);
        return 1.0f + 0.20f * Math.max(0, elongation);
    }

    /**
     * Scales drinking animation duration down for Quick Sip.
     * Water/Potion/Lava/Milk (32): I -> 24, II -> 16.
     * Honey (40): I -> 30, II -> 20.
     */
    public static int getDrinkDuration(ItemStack stack, int baseTicks) {
        int quickSip = getLevel(stack, QUICK_SIP_ID);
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
        int frugality = getLevel(stack, FRUGALITY_ID);
        if (frugality <= 0) {
            return false;
        }
        float chance = frugality == 1 ? 0.15f : 0.25f;
        return random.nextFloat() < chance;
    }

    /**
     * Copies enchantments, repair cost, and glint override from {@code from} to {@code to}
     * without clobbering target {@code SIPS_LEFT}, {@code POTION_CONTENTS}, or {@code CUSTOM_NAME}.
     */
    public static ItemStack copyPreservedComponents(ItemStack from, ItemStack to) {
        if (from.isEmpty() || to.isEmpty()) {
            return to;
        }
        ItemEnchantments enchants = from.get(DataComponents.ENCHANTMENTS);
        if (enchants != null && !enchants.isEmpty()) {
            to.set(DataComponents.ENCHANTMENTS, enchants);
        }
        Integer repairCost = from.get(DataComponents.REPAIR_COST);
        if (repairCost != null && repairCost > 0) {
            to.set(DataComponents.REPAIR_COST, repairCost);
        }
        Boolean glint = from.get(DataComponents.ENCHANTMENT_GLINT_OVERRIDE);
        if (glint != null) {
            to.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, glint);
        }
        return to;
    }
}
