package nezerx.aspectalchemy.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.NonNullList;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import net.minecraft.world.level.block.entity.BlastFurnaceBlockEntity;
import net.minecraft.world.level.block.entity.SmokerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import nezerx.aspectalchemy.alchemy.BottleEnchantmentHelper;
import nezerx.aspectalchemy.init.ModItems;
import nezerx.aspectalchemy.item.MultiUseFluidBottleItem;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(AbstractFurnaceBlockEntity.class)
public abstract class AbstractFurnaceBlockEntityMixin {
    @Unique
    private static final int ASPECTALCHEMY$LAVA_SIP_BURN_TICKS = 5000;
    @Unique
    private static final int ASPECTALCHEMY$FAST_LAVA_SIP_BURN_TICKS = 2500;

    @Unique
    private static final ThreadLocal<ItemStack> ASPECTALCHEMY$PENDING_LAVA_BOTTLE = new ThreadLocal<>();

    @Unique
    private static final ThreadLocal<Integer> ASPECTALCHEMY$PREV_LIT_TIME = new ThreadLocal<>();

    @Shadow
    protected NonNullList<ItemStack> items;

    @Shadow
    int litTime;

    @Unique
    private static boolean aspectalchemy$isLavaBottleWithSips(ItemStack stack) {
        return stack.is(ModItems.LAVA_BOTTLE_LARGE.get())
                && stack.getItem() instanceof MultiUseFluidBottleItem bottle
                && bottle.getSipsLeft(stack) > 0;
    }

    @Inject(method = "getBurnDuration", at = @At("HEAD"), cancellable = true)
    private void aspectalchemy$lavaBottleBurnDuration(ItemStack fuel, CallbackInfoReturnable<Integer> cir) {
        if (fuel.is(ModItems.LAVA_BOTTLE_LARGE.get())) {
            if (!aspectalchemy$isLavaBottleWithSips(fuel)) {
                cir.setReturnValue(0);
                return;
            }
            Object self = this;
            boolean fast = self instanceof BlastFurnaceBlockEntity || self instanceof SmokerBlockEntity;
            cir.setReturnValue(fast ? ASPECTALCHEMY$FAST_LAVA_SIP_BURN_TICKS : ASPECTALCHEMY$LAVA_SIP_BURN_TICKS);
        }
    }

    @Inject(method = "isFuel", at = @At("HEAD"), cancellable = true)
    private static void aspectalchemy$isLavaBottleFuel(ItemStack stack, CallbackInfoReturnable<Boolean> cir) {
        if (aspectalchemy$isLavaBottleWithSips(stack)) {
            cir.setReturnValue(true);
        }
    }

    @Inject(method = "canPlaceItem", at = @At("HEAD"), cancellable = true)
    private void aspectalchemy$allowLavaBottleInFuelSlot(int index, ItemStack stack, CallbackInfoReturnable<Boolean> cir) {
        if (index == 1 && stack.is(ModItems.LAVA_BOTTLE_LARGE.get())) {
            cir.setReturnValue(aspectalchemy$isLavaBottleWithSips(stack));
        }
    }

    @Inject(method = "canTakeItemThroughFace", at = @At("HEAD"), cancellable = true)
    private void aspectalchemy$allowEmptyLargeFlaskExtraction(
            int index,
            ItemStack stack,
            Direction direction,
            CallbackInfoReturnable<Boolean> cir
    ) {
        if (direction == Direction.DOWN && index == 1 && stack.is(ModItems.GLASS_BOTTLE_LARGE.get())) {
            cir.setReturnValue(true);
        }
    }

    @Inject(method = "serverTick", at = @At("HEAD"))
    private static void aspectalchemy$snapshotLavaBottleFuel(
            Level level,
            BlockPos pos,
            BlockState state,
            AbstractFurnaceBlockEntity blockEntity,
            CallbackInfo ci
    ) {
        AbstractFurnaceBlockEntityMixin self = (AbstractFurnaceBlockEntityMixin) (Object) blockEntity;
        ASPECTALCHEMY$PREV_LIT_TIME.set(self.litTime);
        ItemStack fuelStack = self.items.get(1);
        if (self.litTime <= 1 && aspectalchemy$isLavaBottleWithSips(fuelStack)) {
            ASPECTALCHEMY$PENDING_LAVA_BOTTLE.set(fuelStack.copy());
        } else {
            ASPECTALCHEMY$PENDING_LAVA_BOTTLE.remove();
        }
    }

    @Inject(method = "serverTick", at = @At("RETURN"))
    private static void aspectalchemy$restoreDecrementedLavaBottle(
            Level level,
            BlockPos pos,
            BlockState state,
            AbstractFurnaceBlockEntity blockEntity,
            CallbackInfo ci
    ) {
        ItemStack pending = ASPECTALCHEMY$PENDING_LAVA_BOTTLE.get();
        Integer prevLit = ASPECTALCHEMY$PREV_LIT_TIME.get();
        ASPECTALCHEMY$PENDING_LAVA_BOTTLE.remove();
        ASPECTALCHEMY$PREV_LIT_TIME.remove();

        if (pending == null || prevLit == null || prevLit > 1) {
            return;
        }
        AbstractFurnaceBlockEntityMixin self = (AbstractFurnaceBlockEntityMixin) (Object) blockEntity;
        // Only consume 1 sip if vanilla actually ignited using slot 1 (litTime jumped above 1).
        if (self.litTime <= 1) {
            return;
        }
        if (pending.getItem() instanceof MultiUseFluidBottleItem bottle) {
            int remaining = bottle.getSipsLeft(pending) - 1;
            if (remaining > 0) {
                bottle.setSipsLeft(pending, remaining);
                self.items.set(1, pending);
            } else {
                self.items.set(1, BottleEnchantmentHelper.copyPreservedNbt(pending, new ItemStack(ModItems.GLASS_BOTTLE_LARGE.get())));
            }
            blockEntity.setChanged();
        }
    }
}
