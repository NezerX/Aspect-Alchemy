package nezerx.aspectalchemy.init;

import dev.architectury.injectables.annotations.ExpectPlatform;
import net.minecraft.world.item.enchantment.EnchantmentCategory;

public final class ModEnchantmentsPlatform {
    private ModEnchantmentsPlatform() {}

    @ExpectPlatform
    public static EnchantmentCategory getBottleCategory() {
        throw new AssertionError();
    }
}
