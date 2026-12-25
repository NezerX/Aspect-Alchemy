package nezerx.aspectalchemy.item;

import net.minecraft.world.item.Item;
import nezerx.aspectalchemy.alchemy.BottleEnchantmentHelper;

/**
 * Empty multi-use glass flask that remains stackable while allowing enchanting
 * via {@code DataComponents.ENCHANTABLE} and preserving enchantments when filled
 * into potion/fluid bottles.
 */
public class MultiUseEmptyBottleItem extends Item {
    public MultiUseEmptyBottleItem(Properties properties) {
        super(properties.enchantable(BottleEnchantmentHelper.BOTTLE_ENCHANTMENT_VALUE));
    }
}
