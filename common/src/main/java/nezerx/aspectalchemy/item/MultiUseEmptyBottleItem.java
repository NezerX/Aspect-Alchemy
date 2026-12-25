package nezerx.aspectalchemy.item;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import nezerx.aspectalchemy.alchemy.BottleEnchantmentHelper;

/**
 * Empty multi-use glass flask that remains stackable while allowing single-item enchanting
 * and preserving enchantments when filled into potion/fluid bottles.
 */
public class MultiUseEmptyBottleItem extends Item {
    public MultiUseEmptyBottleItem(Properties properties) {
        super(properties);
    }

    @Override
    public int getEnchantmentValue() {
        return BottleEnchantmentHelper.BOTTLE_ENCHANTMENT_VALUE;
    }

    @Override
    public boolean isEnchantable(ItemStack stack) {
        return stack.getCount() == 1;
    }
}
