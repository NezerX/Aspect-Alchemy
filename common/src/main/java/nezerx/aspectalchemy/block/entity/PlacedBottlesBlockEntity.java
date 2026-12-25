package nezerx.aspectalchemy.block.entity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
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

    public int findOccupiedSlot(int preferred, float localX, float localZ) {
        if (preferred >= 0 && preferred < MAX_SLOTS && !slots[preferred].isEmpty()) {
            return preferred;
        }
        int best = -1;
        float bestDist = Float.MAX_VALUE;
        for (int i = 0; i < MAX_SLOTS; i++) {
            if (slots[i].isEmpty()) continue;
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

    private void sync() {
        setChanged();
        if (level != null && !level.isClientSide) {
            updateLightState();
            BlockState state = level.getBlockState(worldPosition);
            level.sendBlockUpdated(worldPosition, state, state, Block.UPDATE_ALL);
        }
    }

    public int countFilledLavaBottles() {
        int count = 0;
        for (ItemStack stack : slots) {
            if (stack.is(ModItems.LAVA_BOTTLE_LARGE.get())
                    && stack.getItem() instanceof MultiUseFluidBottleItem fluid
                    && fluid.getSipsLeft(stack) > 0) {
                count++;
            }
        }
        return count;
    }

    private void updateLightState() {
        if (level == null || level.isClientSide) {
            return;
        }
        BlockState state = level.getBlockState(worldPosition);
        if (!state.hasProperty(PlacedBottlesBlock.LAVA_COUNT)) {
            return;
        }
        int target = Math.clamp(countFilledLavaBottles(), 0, 4);
        if (state.getValue(PlacedBottlesBlock.LAVA_COUNT) != target) {
            level.setBlock(worldPosition, state.setValue(PlacedBottlesBlock.LAVA_COUNT, target), Block.UPDATE_ALL);
        }
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveWithoutMetadata(registries);
    }

    @Nullable
    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        ListTag list = new ListTag();
        for (int i = 0; i < MAX_SLOTS; i++) {
            if (!slots[i].isEmpty()) {
                CompoundTag entry = new CompoundTag();
                entry.putByte("Slot", (byte) i);
                entry.putFloat("Yaw", yaws[i]);
                entry.put("Item", slots[i].saveOptional(registries));
                list.add(entry);
            }
        }
        tag.put("Bottles", list);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        Arrays.fill(slots, ItemStack.EMPTY);
        Arrays.fill(yaws, 0.0f);
        ListTag list = tag.getList("Bottles", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag entry = list.getCompound(i);
            int idx = entry.getByte("Slot");
            if (idx >= 0 && idx < MAX_SLOTS) {
                slots[idx] = ItemStack.parseOptional(registries, entry.getCompound("Item"));
                yaws[idx] = entry.getFloat("Yaw");
            }
        }
    }
}
