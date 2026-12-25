package nezerx.aspectalchemy.init.forge;

import net.minecraft.world.item.enchantment.EnchantmentCategory;
import nezerx.aspectalchemy.alchemy.BottleEnchantmentHelper;

public final class ModEnchantmentsPlatformImpl {
    private static final EnchantmentCategory BOTTLE_CATEGORY =
            EnchantmentCategory.create("aspectalchemy_bottles", BottleEnchantmentHelper::isBottleItem);

    private ModEnchantmentsPlatformImpl() {}

    public static EnchantmentCategory getBottleCategory() {
        return BOTTLE_CATEGORY;
    }
}
