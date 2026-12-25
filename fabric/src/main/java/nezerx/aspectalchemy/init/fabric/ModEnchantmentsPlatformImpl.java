package nezerx.aspectalchemy.init.fabric;

import net.minecraft.world.item.enchantment.EnchantmentCategory;

public final class ModEnchantmentsPlatformImpl {
    private ModEnchantmentsPlatformImpl() {}

    public static EnchantmentCategory getBottleCategory() {
        // Fabric eligibility is enforced cleanly in EnchantmentHelperMixin + BottleEnchantment#canEnchant.
        return EnchantmentCategory.BREAKABLE;
    }
}
