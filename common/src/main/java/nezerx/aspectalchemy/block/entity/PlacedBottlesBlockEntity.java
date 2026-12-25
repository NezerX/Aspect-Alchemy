package nezerx.aspectalchemy.block.entity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderGetter;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.Containers;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import nezerx.aspectalchemy.alchemy.PlacedBottlesBreakContext;
import nezerx.aspectalchemy.block.PlacedBottlesBlock;
import nezerx.aspectalchemy.init.ModBlockEntities;
import nezerx.aspectalchemy.init.ModItems;
import nezerx.aspectalchemy.item.MultiUseFluidBottleItem;
import org.jetbrains.annotations.Nullable;

import java.util.Arrays;

public class PlacedBottlesBlockEntity extends BlockEntity {
    public static final int MAX_SLOTS = 4;

    private final ItemStack[] slots = new ItemStack[MAX_SLOTS];
    private final float[] yaws = new float[MAX_SLOTS];

    public PlacedBottlesBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.PLACED_BOTTLES.get(), pos, state);
        Arrays.fill(slots, ItemStack.EMPTY);
    }

    public ItemStack getSlot(int index) {
        return (index >= 0 && index < MAX_SLOTS) ? slots[index] : ItemStack.EMPTY;
    }

    public float getYaw(int index) {
        return (index >= 0 && index < MAX_SLOTS) ? yaws[index] : 0.0f;
    }

    public int countOccupied() {
        int count = 0;
        for (ItemStack stack : slots) {
            if (!stack.isEmpty()) {
                count++;
            }
        }
        return count;
    }

    public int[] getOccupiedSlotIndices() {
        int count = countOccupied();
        int[] indices = new int[count];
        int k = 0;
        for (int i = 0; i < MAX_SLOTS; i++) {
            if (!slots[i].isEmpty()) {
                indices[k++] = i;
            }
        }
        return indices;
    }

    public boolean isEmpty() {
        for (ItemStack stack : slots) {
            if (!stack.isEmpty()) {
                return false;
            }
        }
        return true;
    }

    public int findEmptySlot(int preferred, float localX, float localZ) {
        if (preferred >= 0 && preferred < MAX_SLOTS && slots[preferred].isEmpty()) {
            return preferred;
        }
        int best = -1;
        float bestDist = Float.MAX_VALUE;
        for (int i = 0; i < MAX_SLOTS; i++) {
            if (!slots[i].isEmpty()) continue;
            float dx = localX - PlacedBottlesBlock.QUADRANT_OFFSETS[i][0];
            float dz = localZ - PlacedBottlesBlock.QUADRANT_OFFSETS[i][1];
            float d = dx * dx + dz * dz;
            if (d < bestDist) {
                bestDist = d;
                best = i;
            }
        }
        return best;
    }

    public boolean setSlot(int index, ItemStack stack, float yawDeg) {
        if (index < 0 || index >= MAX_SLOTS || stack.isEmpty() || !slots[index].isEmpty()) {
            return false;
        }
        slots[index] = stack.copyWithCount(1);
        yaws[index] = yawDeg;
        sync();
        return true;
    }

    public ItemStack takeSlot(int index) {
        if (index < 0 || index >= MAX_SLOTS || slots[index].isEmpty()) {
            return ItemStack.EMPTY;
        }
        ItemStack out = slots[index];
        slots[index] = ItemStack.EMPTY;
        yaws[index] = 0.0f;
        sync();
        return out;
    }

    public ItemStack takeSlotSilent(int index) {
        if (index < 0 || index >= MAX_SLOTS || slots[index].isEmpty()) {
            return ItemStack.EMPTY;
        }
        ItemStack out = slots[index];
        slots[index] = ItemStack.EMPTY;
        yaws[index] = 0.0f;
        return out;
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        super.preRemoveSideEffects(pos, state);
        if (this.level != null && !this.level.isClientSide()) {
            boolean suppressDrops = PlacedBottlesBreakContext.consumeCreativeBreak(pos);
            if (!suppressDrops) {
                for (int i = 0; i < MAX_SLOTS; i++) {
                    ItemStack stack = takeSlotSilent(i);
                    if (!stack.isEmpty()) {
                        Containers.dropItemStack(this.level, pos.getX() + 0.5, pos.getY() + 0.25, pos.getZ() + 0.5, stack);
                    }
                }
            }
        }
    }

    private void sync() {
        setChanged();
        if (this.level != null && !this.level.isClientSide()) {
            updateLightState();
            BlockState state = this.level.getBlockState(this.worldPosition);
            this.level.sendBlockUpdated(this.worldPosition, state, state, Block.UPDATE_ALL);
        }
    }

    private void updateLightState() {
        if (this.level == null || this.level.isClientSide()) {
            return;
        }
        BlockState state = this.level.getBlockState(this.worldPosition);
        if (!state.hasProperty(PlacedBottlesBlock.LAVA_COUNT)) {
            return;
        }
        int lavaCount = 0;
        for (ItemStack stack : slots) {
            if (!stack.isEmpty()
                    && stack.is(ModItems.LAVA_BOTTLE_LARGE.get())
                    && stack.getItem() instanceof MultiUseFluidBottleItem bottle
                    && bottle.getSipsLeft(stack) > 0) {
                lavaCount++;
            }
        }
        if (state.getValue(PlacedBottlesBlock.LAVA_COUNT) != lavaCount) {
            this.level.setBlock(this.worldPosition, state.setValue(PlacedBottlesBlock.LAVA_COUNT, lavaCount), Block.UPDATE_ALL);
        }
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        ValueOutput.ValueOutputList list = output.childrenList("Slots");
        for (int i = 0; i < MAX_SLOTS; i++) {
            if (!slots[i].isEmpty()) {
                ValueOutput entry = list.addChild();
                entry.putInt("Slot", i);
                entry.putFloat("Yaw", yaws[i]);
                entry.store("Item", ItemStack.CODEC, slots[i]);
            }
        }
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        Arrays.fill(slots, ItemStack.EMPTY);
        Arrays.fill(yaws, 0.0f);
        for (ValueInput entry : input.childrenListOrEmpty("Slots")) {
            int idx = entry.getIntOr("Slot", -1);
            if (idx < 0 || idx >= MAX_SLOTS) continue;
            ItemStack stack = entry.read("Item", ItemStack.CODEC).orElse(ItemStack.EMPTY);
            if (!stack.isEmpty()) {
                slots[idx] = stack;
                yaws[idx] = entry.getFloatOr("Yaw", 0.0f);
            }
        }
    }

    @Override
    public CompoundTag getUpdateTag(HolderGetter.Provider registries) {
        return saveWithoutMetadata(registries);
    }

    @Nullable
    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
