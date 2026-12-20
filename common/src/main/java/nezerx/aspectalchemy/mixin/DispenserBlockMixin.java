package nezerx.aspectalchemy.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Containers;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.DyeItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DispenserBlock;
import net.minecraft.world.level.block.entity.BlockEntityTypes;
import net.minecraft.world.level.block.entity.DispenserBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gameevent.GameEvent;
import nezerx.aspectalchemy.alchemy.CauldronManager;
import nezerx.aspectalchemy.alchemy.CauldronState;
import nezerx.aspectalchemy.config.AlchemyConfig;
import nezerx.aspectalchemy.data.AspectAlchemyData;
import nezerx.aspectalchemy.data.CauldronWorldSavedData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(DispenserBlock.class)
public abstract class DispenserBlockMixin {

    @Inject(method = "dispenseFrom", at = @At("HEAD"), cancellable = true)
    private void aspectalchemy$handleCauldronDispense(
            ServerLevel level,
            BlockState state,
            BlockPos pos,
            CallbackInfo ci
    ) {
        Direction facing = state.getValue(DispenserBlock.FACING);
        BlockPos targetPos = pos.relative(facing);
        BlockState targetState = level.getBlockState(targetPos);
        if (!targetState.is(Blocks.WATER_CAULDRON) && !targetState.is(Blocks.CAULDRON)) {
            return;
        }

        DispenserBlockEntity dispenser = level.getBlockEntity(pos, BlockEntityTypes.DISPENSER).orElse(null);
        if (dispenser == null) {
            return;
        }

        int slot = dispenser.getRandomSlot(level.getRandom());
        if (slot < 0) {
            return;
        }

        ItemStack stack = dispenser.getItem(slot);
        if (stack.isEmpty()) {
            return;
        }

        // 1. Water bucket -> fill cauldron to LEVEL 3 (with cooling), never place loose water
        if (stack.is(Items.WATER_BUCKET)) {
            if (CauldronManager.tryFillCauldronFromDispenserWaterBucket(level, targetPos)) {
                ItemStack emptyBucket = new ItemStack(Items.BUCKET);
                stack.shrink(1);
                if (stack.isEmpty()) {
                    dispenser.setItem(slot, emptyBucket);
                } else {
                    int emptySlot = aspectalchemy$findEmptySlot(dispenser);
                    if (emptySlot >= 0) {
                        dispenser.setItem(emptySlot, emptyBucket);
                    } else {
                        Containers.dropItemStack(level, pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5, emptyBucket);
                    }
                }
                dispenser.setChanged();
                level.levelEvent(1000, pos, 0);
                level.gameEvent(GameEvent.BLOCK_ACTIVATE, pos, GameEvent.Context.of(state));
            } else {
                aspectalchemy$dryClick(level, state, pos, ci);
                return;
            }
            ci.cancel();
            return;
        }

        // 2. Empty bucket -> scoop full clean water cauldron (LEVEL 3, no brew/dye/ingredients)
        if (stack.is(Items.BUCKET)) {
            if (!CauldronManager.canScoopWaterBucketFromDispenser(level, targetPos)) {
                aspectalchemy$dryClick(level, state, pos, ci);
                return;
            }
            int destSlot = stack.getCount() == 1 ? slot : aspectalchemy$findEmptySlot(dispenser);
            if (destSlot < 0) {
                aspectalchemy$dryClick(level, state, pos, ci);
                return;
            }
            CauldronManager.emptyCauldron(level, targetPos, CauldronWorldSavedData.get(level));
            ItemStack filledBucket = new ItemStack(Items.WATER_BUCKET);
            if (destSlot == slot) {
                dispenser.setItem(slot, filledBucket);
            } else {
                stack.shrink(1);
                dispenser.setItem(destSlot, filledBucket);
            }
            level.playSound(null, targetPos, SoundEvents.BUCKET_FILL, SoundSource.BLOCKS, 1.0F, 1.0F);
            level.gameEvent(GameEvent.FLUID_PICKUP, targetPos, GameEvent.Context.of(targetState));
            dispenser.setChanged();
            level.levelEvent(1000, pos, 0);
            level.gameEvent(GameEvent.BLOCK_ACTIVATE, pos, GameEvent.Context.of(state));
            ci.cancel();
            return;
        }

        // 3. Plain glass bottle -> scoop completed brewed potion into dispenser (comparator 1 -> 2)
        if (stack.is(Items.GLASS_BOTTLE)) {
            CauldronState cauldron = CauldronManager.getCompletedBrewCauldronForBottle(level, targetPos);
            if (cauldron == null) {
                aspectalchemy$dryClick(level, state, pos, ci);
                return;
            }
            int destSlot = stack.getCount() == 1 ? slot : aspectalchemy$findEmptySlot(dispenser);
            if (destSlot < 0) {
                aspectalchemy$dryClick(level, state, pos, ci);
                return;
            }
            ItemStack potion = CauldronManager.createPotionStack(cauldron, Items.POTION, null);
            CauldronManager.lowerCauldronLevel(level, targetPos, CauldronWorldSavedData.get(level));
            if (destSlot == slot) {
                dispenser.setItem(slot, potion);
            } else {
                stack.shrink(1);
                dispenser.setItem(destSlot, potion);
            }
            level.playSound(null, targetPos, SoundEvents.BOTTLE_FILL, SoundSource.BLOCKS, 1.0F, 1.0F);
            level.gameEvent(GameEvent.FLUID_PICKUP, targetPos, GameEvent.Context.of(targetState));
            dispenser.setChanged();
            level.levelEvent(1000, pos, 0);
            level.gameEvent(GameEvent.BLOCK_ACTIVATE, pos, GameEvent.Context.of(state));
            ci.cancel();
            return;
        }

        // 4. Dyeing water cauldrons from any of the 6 sides (no heat required)
        if (stack.getItem() instanceof DyeItem) {
            if (!AlchemyConfig.isCauldronDyeingEnabled()) {
                return;
            }
            DyeColor dyeColor = stack.get(DataComponents.DYE);
            if (dyeColor == null || !CauldronManager.tryDyeCauldronFromDispenser(level, targetPos, dyeColor)) {
                aspectalchemy$dryClick(level, state, pos, ci);
                return;
            }
            stack.shrink(1);
            if (stack.isEmpty()) {
                dispenser.setItem(slot, ItemStack.EMPTY);
            }
            dispenser.setChanged();
            level.levelEvent(1000, pos, 0);
            level.levelEvent(2000, pos, facing.get3DDataValue());
            level.gameEvent(GameEvent.BLOCK_ACTIVATE, pos, GameEvent.Context.of(state));
            ci.cancel();
            return;
        }

        // 5. 6-sided aspect ingredient insertion (water cauldron only)
        if (!targetState.is(Blocks.WATER_CAULDRON) || !AspectAlchemyData.hasAspects(stack.getItem())) {
            return;
        }

        ItemStack remainder = CauldronManager.getIngredientReturnContainer(stack);
        int remainderSlot = -1;
        if (!remainder.isEmpty()) {
            remainderSlot = stack.getCount() == 1
                    ? slot
                    : aspectalchemy$findSlotForStack(dispenser, remainder);
            if (remainderSlot < 0) {
                aspectalchemy$dryClick(level, state, pos, ci);
                return;
            }
        }

        if (!CauldronManager.tryInsertIngredientFromDispenser(level, targetPos, stack)) {
            return;
        }

        if (!remainder.isEmpty()) {
            if (remainderSlot == slot) {
                dispenser.setItem(slot, remainder);
            } else {
                stack.shrink(1);
                ItemStack existing = dispenser.getItem(remainderSlot);
                if (existing.isEmpty()) {
                    dispenser.setItem(remainderSlot, remainder);
                } else {
                    existing.grow(remainder.getCount());
                }
            }
        } else {
            stack.shrink(1);
            if (stack.isEmpty()) {
                dispenser.setItem(slot, ItemStack.EMPTY);
            }
        }

        dispenser.setChanged();
        level.levelEvent(1000, pos, 0);
        level.levelEvent(2000, pos, facing.get3DDataValue());
        level.gameEvent(GameEvent.BLOCK_ACTIVATE, pos, GameEvent.Context.of(state));
        ci.cancel();
    }

    @Unique
    private static int aspectalchemy$findSlotForStack(DispenserBlockEntity dispenser, ItemStack toInsert) {
        for (int i = 0; i < dispenser.getContainerSize(); i++) {
            ItemStack existing = dispenser.getItem(i);
            if (!existing.isEmpty()
                    && ItemStack.isSameItemSameComponents(existing, toInsert)
                    && existing.getCount() + toInsert.getCount() <= existing.getMaxStackSize()) {
                return i;
            }
        }
        return aspectalchemy$findEmptySlot(dispenser);
    }

    @Unique
    private static int aspectalchemy$findEmptySlot(DispenserBlockEntity dispenser) {
        for (int i = 0; i < dispenser.getContainerSize(); i++) {
            if (dispenser.getItem(i).isEmpty()) {
                return i;
            }
        }
        return -1;
    }

    @Unique
    private static void aspectalchemy$dryClick(ServerLevel level, BlockState state, BlockPos pos, CallbackInfo ci) {
        level.levelEvent(1001, pos, 0);
        level.gameEvent(GameEvent.BLOCK_ACTIVATE, pos, GameEvent.Context.of(state));
        ci.cancel();
    }
}
