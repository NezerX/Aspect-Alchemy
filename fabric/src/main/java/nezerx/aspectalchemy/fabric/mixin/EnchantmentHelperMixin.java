package nezerx.aspectalchemy.fabric.mixin;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.EnchantmentInstance;
import nezerx.aspectalchemy.alchemy.BottleEnchantmentHelper;
import nezerx.aspectalchemy.init.ModEnchantments;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Iterator;
import java.util.List;

@Mixin(EnchantmentHelper.class)
public abstract class EnchantmentHelperMixin {
    @Inject(method = "getAvailableEnchantmentResults", at = @At("RETURN"))
    private static void aspectalchemy$filterAndAddBottleEnchantments(
            int level,
            ItemStack stack,
            boolean allowTreasure,
            CallbackInfoReturnable<List<EnchantmentInstance>> cir
    ) {
        List<EnchantmentInstance> results = cir.getReturnValue();
        if (results == null) {
            return;
        }
        boolean isBottle = BottleEnchantmentHelper.isBottleItem(stack.getItem());
        boolean isBook = stack.is(Items.BOOK);

        if (isBook) {
            return;
        }

        if (!isBottle) {
            Iterator<EnchantmentInstance> iterator = results.iterator();
            while (iterator.hasNext()) {
                if (iterator.next().enchantment instanceof ModEnchantments.BottleEnchantment) {
                    iterator.remove();
                }
            }
            return;
        }

        for (Enchantment enchantment : ModEnchantments.getAllBottleEnchantments()) {
            boolean alreadyPresent = false;
            for (EnchantmentInstance existing : results) {
                if (existing.enchantment == enchantment) {
                    alreadyPresent = true;
                    break;
                }
            }
            if (alreadyPresent) {
                continue;
            }
            if (enchantment.isTreasureOnly() && !allowTreasure) {
                continue;
            }
            if (!enchantment.isDiscoverable()) {
                continue;
            }
            for (int lvl = enchantment.getMaxLevel(); lvl >= enchantment.getMinLevel(); lvl--) {
                if (level >= enchantment.getMinCost(lvl) && level <= enchantment.getMaxCost(lvl)) {
                    results.add(new EnchantmentInstance(enchantment, lvl));
                    break;
                }
            }
        }
    }
}
