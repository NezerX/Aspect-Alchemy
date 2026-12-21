package nezerx.aspectalchemy.mixin;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.BrewingStandMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import nezerx.aspectalchemy.item.PotionStackAdapter;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(BrewingStandMenu.class)
public abstract class BrewingStandMenuMixin extends AbstractContainerMenu {

    @Shadow
    @Final
    @Mutable
    private Slot ingredientSlot;

    protected BrewingStandMenuMixin(@Nullable MenuType<?> menuType, int containerId) {
        super(menuType, containerId);
    }

    @Inject(
            method = "<init>(ILnet/minecraft/world/entity/player/Inventory;Lnet/minecraft/world/Container;Lnet/minecraft/world/inventory/ContainerData;)V",
            at = @At("TAIL")
    )
    private void aspectalchemy$disableUnusedSlots(
            int containerId,
            Inventory playerInventory,
            Container container,
            ContainerData data,
            CallbackInfo ci
    ) {
        DisabledBrewingSlot centerSlot = new DisabledBrewingSlot(this.slots.get(1));
        this.slots.set(1, centerSlot);

        DisabledBrewingSlot topSlot = new DisabledBrewingSlot(this.slots.get(3));
        this.slots.set(3, topSlot);
        this.ingredientSlot = topSlot;

        if (playerInventory.player instanceof ServerPlayer serverPlayer) {
            nezerx.aspectalchemy.data.GuideAdvancements.grantFoundNeutralizer(serverPlayer);
        }
    }

    @Inject(method = "quickMoveStack", at = @At("HEAD"), cancellable = true)
    private void aspectalchemy$routeShiftClickedPotionsToActiveSlots(
            Player player,
            int index,
            CallbackInfoReturnable<ItemStack> cir
    ) {
        if (index < 5 || index >= this.slots.size()) {
            return;
        }
        Slot slot = this.slots.get(index);
        if (slot == null || !slot.hasItem()) {
            return;
        }
        ItemStack stack = slot.getItem();
        if (!PotionStackAdapter.isFilledNeutralizationPotion(stack)) {
            return;
        }

        ItemStack original = stack.copy();
        boolean moved = false;

        // Route filled potions directly to slot 0 (recipient) then slot 2 (neutralizer), skipping disabled slot 1.
        if (this.slots.get(0).mayPlace(stack) && this.moveItemStackTo(stack, 0, 1, false)) {
            moved = true;
        }
        if (!stack.isEmpty() && this.slots.get(2).mayPlace(stack) && this.moveItemStackTo(stack, 2, 3, false)) {
            moved = true;
        }
        if (!moved) {
            if (index < 32) {
                moved = this.moveItemStackTo(stack, 32, 41, false);
            } else {
                moved = this.moveItemStackTo(stack, 5, 32, false);
            }
        }

        if (!moved) {
            cir.setReturnValue(ItemStack.EMPTY);
            return;
        }

        if (stack.isEmpty()) {
            slot.setByPlayer(ItemStack.EMPTY);
        } else {
            slot.setChanged();
        }
        if (stack.getCount() == original.getCount()) {
            cir.setReturnValue(ItemStack.EMPTY);
            return;
        }
        slot.onTake(player, stack);
        cir.setReturnValue(original);
    }

    @Unique
    private static final class DisabledBrewingSlot extends Slot {
        private DisabledBrewingSlot(Slot original) {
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
}
