package nezerx.aspectalchemy.alchemy;

import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/**
 * Disabled slot wrapper for unused Brewing Stand slots (center potion & top ingredient),
 * extracted outside the mixin package to keep SpongePowered Mixin classloading clean.
 */
public final class DisabledBrewingSlot extends Slot {
    public DisabledBrewingSlot(Slot original) {
        super(original.container, original.getContainerSlot(), original.x, original.y, original.getSection());
        this.index = original.index;
    }

    @Override
    public boolean mayPlace(ItemStack stack) {
        return false;
    }

    @Override
    public boolean isActive() {
        // Remain visible and extractable only if a legacy world still has an item in this slot.
        return this.hasItem();
    }

    @Override
    public int getMaxStackSize() {
        return 0;
    }
}
