package nezerx.aspectalchemy.alchemy;

import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/**
 * Replaces unused Brewing Stand slots in Neutralizer mode (lives outside
 * {@code nezerx.aspectalchemy.mixin} to satisfy SpongePowered Mixin classloading rules).
 */
public final class DisabledBrewingSlot extends Slot {
    public DisabledBrewingSlot(Slot original) {
        super(original.container, original.getContainerSlot(), original.x, original.y);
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
