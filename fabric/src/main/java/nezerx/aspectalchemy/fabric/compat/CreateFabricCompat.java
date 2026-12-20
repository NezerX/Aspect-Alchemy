package nezerx.aspectalchemy.fabric.compat;

import net.fabricmc.fabric.api.transfer.v1.context.ContainerItemContext;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidConstants;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidStorage;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariant;
import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant;
import net.fabricmc.fabric.api.transfer.v1.storage.Storage;
import net.fabricmc.fabric.api.transfer.v1.storage.StoragePreconditions;
import net.fabricmc.fabric.api.transfer.v1.storage.base.SingleSlotStorage;
import net.fabricmc.fabric.api.transfer.v1.transaction.TransactionContext;
import net.fabricmc.fabric.api.transfer.v1.transaction.base.SnapshotParticipant;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import nezerx.aspectalchemy.compat.create.CreateFluidBottleHelper;
import nezerx.aspectalchemy.compat.create.CreatePotionHelper;
import nezerx.aspectalchemy.init.ModItems;
import nezerx.aspectalchemy.item.MultiUseFluidBottleItem;
import nezerx.aspectalchemy.item.MultiUsePotionItem;
import nezerx.aspectalchemy.item.PotionStackAdapter;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.WeakHashMap;

public final class CreateFabricCompat {
    private static final long DROPLETS_PER_LEVEL = FluidConstants.BUCKET / 4; // 20250 droplets = 250 mB
    private static final Map<ServerLevel, Map<BlockPos, BufferedFluid>> CAULDRON_BUFFERS = new WeakHashMap<>();

    private record BufferedFluid(FluidVariant variant, long droplets) {}

    private CreateFabricCompat() {}

    public static void register() {
        FluidStorage.ITEM.registerForItems(
                (stack, context) -> new MultiUseBottleFluidStorage(stack, context),
                ModItems.GLASS_BOTTLE_SMALL.get(),
                ModItems.GLASS_BOTTLE_MEDIUM.get(),
                ModItems.GLASS_BOTTLE_LARGE.get(),
                ModItems.POTION_SMALL.get(),
                ModItems.POTION_MEDIUM.get(),
                ModItems.POTION_LARGE.get(),
                ModItems.WATER_BOTTLE_SMALL.get(),
                ModItems.WATER_BOTTLE_MEDIUM.get(),
                ModItems.WATER_BOTTLE_LARGE.get(),
                ModItems.HONEY_BOTTLE_SMALL.get(),
                ModItems.HONEY_BOTTLE_MEDIUM.get(),
                ModItems.HONEY_BOTTLE_LARGE.get(),
                ModItems.MILK_BOTTLE_SMALL.get(),
                ModItems.MILK_BOTTLE_MEDIUM.get(),
                ModItems.MILK_BOTTLE_LARGE.get(),
                ModItems.LAVA_BOTTLE_LARGE.get()
        );

        FluidStorage.SIDED.registerForBlocks(
                (world, pos, state, blockEntity, direction) ->
                        world instanceof ServerLevel serverLevel
                                ? new CauldronFluidStorage(serverLevel, pos)
                                : Storage.empty(),
                Blocks.CAULDRON,
                Blocks.WATER_CAULDRON
        );
    }

    private static FluidVariant createPotionVariant(
            @Nullable CompoundTag potionTag,
            @Nullable Component displayName
    ) {
        Optional<Fluid> createPotion = CreatePotionHelper.getCreatePotionFluid();
        if (createPotion.isEmpty()) {
            return FluidVariant.blank();
        }
        Component resolvedName = displayName != null
                ? displayName
                : CreatePotionHelper.getPotionDisplayName(null, potionTag);
        CompoundTag safeTag = CreatePotionHelper.copyPotionTag(potionTag, resolvedName);
        return FluidVariant.of(createPotion.get(), safeTag);
    }

    private static final class MultiUseBottleFluidStorage implements SingleSlotStorage<FluidVariant> {
        private final ItemStack initialStack;
        private final ContainerItemContext context;

        private MultiUseBottleFluidStorage(ItemStack initialStack, ContainerItemContext context) {
            this.initialStack = initialStack;
            this.context = context;
        }

        private ItemStack currentStack() {
            ItemVariant variant = context.getItemVariant();
            return variant.isBlank() ? initialStack : variant.toStack();
        }

        @Override
        public long insert(FluidVariant resource, long maxAmount, TransactionContext transaction) {
            StoragePreconditions.notBlankNotNegative(resource, maxAmount);
            if (maxAmount < DROPLETS_PER_LEVEL) {
                return 0;
            }
            ItemStack current = currentStack();
            ItemStack updated;
            if (CreatePotionHelper.isCreatePotionFluid(resource.getFluid())) {
                updated = CreatePotionHelper.applyFillToBottle(current, resource.getNbt());
            } else {
                updated = CreateFluidBottleHelper.applyFillToFluidBottle(current, resource.getFluid());
            }
            if (updated.isEmpty()) {
                return 0;
            }
            if (context.exchange(ItemVariant.of(updated), 1, transaction) == 1) {
                return DROPLETS_PER_LEVEL;
            }
            return 0;
        }

        @Override
        public long extract(FluidVariant resource, long maxAmount, TransactionContext transaction) {
            StoragePreconditions.notBlankNotNegative(resource, maxAmount);
            FluidVariant current = getResource();
            if (maxAmount < DROPLETS_PER_LEVEL || current.isBlank() || resource.getFluid() != current.getFluid()) {
                return 0;
            }
            if (CreatePotionHelper.isCreatePotionFluid(current.getFluid())
                    && !CreatePotionHelper.effectsMatch(current.getNbt(), resource.getNbt())) {
                return 0;
            }
            ItemStack currentStack = currentStack();
            ItemStack updated = currentStack.getItem() instanceof MultiUseFluidBottleItem
                    ? CreateFluidBottleHelper.applyDrainFromFluidBottle(currentStack)
                    : CreatePotionHelper.applyDrainFromBottle(currentStack);
            if (updated.isEmpty()) {
                return 0;
            }
            if (context.exchange(ItemVariant.of(updated), 1, transaction) == 1) {
                return DROPLETS_PER_LEVEL;
            }
            return 0;
        }

        @Override
        public boolean isResourceBlank() {
            return getResource().isBlank();
        }

        @Override
        public FluidVariant getResource() {
            ItemStack stack = currentStack();
            if (stack.getItem() instanceof MultiUsePotionItem multi && !PotionStackAdapter.isEmptyPotion(stack)) {
                if (multi.getSipsLeft(stack) > 0) {
                    CompoundTag tag = stack.getTag();
                    Component displayName = CreatePotionHelper.getPotionDisplayName(stack, tag);
                    return createPotionVariant(tag, displayName);
                }
            }
            if (stack.getItem() instanceof MultiUseFluidBottleItem fluidBottle && fluidBottle.getSipsLeft(stack) > 0) {
                Optional<Fluid> fluidOpt = CreateFluidBottleHelper.resolveFluid(fluidBottle.getFluidKind());
                if (fluidOpt.isPresent()) {
                    return FluidVariant.of(fluidOpt.get());
                }
            }
            return FluidVariant.blank();
        }

        @Override
        public long getAmount() {
            ItemStack stack = currentStack();
            if (stack.getItem() instanceof MultiUsePotionItem multi && !PotionStackAdapter.isEmptyPotion(stack)) {
                return multi.getSipsLeft(stack) * DROPLETS_PER_LEVEL;
            }
            if (stack.getItem() instanceof MultiUseFluidBottleItem fluidBottle) {
                int sips = fluidBottle.getSipsLeft(stack);
                if (sips > 0 && CreateFluidBottleHelper.resolveFluid(fluidBottle.getFluidKind()).isPresent()) {
                    return sips * DROPLETS_PER_LEVEL;
                }
            }
            return 0;
        }

        @Override
        public long getCapacity() {
            return CreateFluidBottleHelper.getMaxSipsForItem(currentStack().getItem()) * DROPLETS_PER_LEVEL;
        }
    }

    private static final class CauldronFluidStorage extends SnapshotParticipant<CauldronFluidStorage.State>
            implements SingleSlotStorage<FluidVariant> {

        private record State(
                int level,
                Fluid fluid,
                @Nullable CompoundTag potionTag,
                @Nullable Component displayName,
                @Nullable FluidVariant bufferVariant,
                long bufferedDroplets
        ) {}

        private final ServerLevel level;
        private final BlockPos pos;
        private final State initialState;
        private State currentState;

        private CauldronFluidStorage(ServerLevel level, BlockPos pos) {
            this.level = level;
            this.pos = pos.immutable();
            this.initialState = readWorldState();
            this.currentState = this.initialState;
        }

        private State readWorldState() {
            Map<BlockPos, BufferedFluid> levelBuffers = CAULDRON_BUFFERS.get(level);
            BufferedFluid buf = levelBuffers != null ? levelBuffers.get(pos) : null;
            FluidVariant bufVariant = buf != null && buf.droplets() > 0 ? buf.variant() : null;
            long bufDroplets = bufVariant != null ? buf.droplets() : 0L;

            CreatePotionHelper.CauldronSnapshot snap = CreatePotionHelper.inspectCauldron(level, pos);
            if (snap.level() <= 0) {
                return new State(0, Fluids.EMPTY, null, null, bufVariant, bufDroplets);
            }
            if (snap.kind() == CreatePotionHelper.CauldronFluidKind.WATER) {
                return new State(snap.level(), Fluids.WATER, null, null, bufVariant, bufDroplets);
            }
            if (snap.kind() == CreatePotionHelper.CauldronFluidKind.POTION && snap.potionTag() != null) {
                Optional<Fluid> createPotion = CreatePotionHelper.getCreatePotionFluid();
                if (createPotion.isPresent()) {
                    return new State(snap.level(), createPotion.get(), snap.potionTag(), snap.displayName(), bufVariant, bufDroplets);
                }
            }
            return new State(snap.level(), Fluids.EMPTY, null, null, null, 0L);
        }

        @Override
        protected State createSnapshot() {
            return currentState;
        }

        @Override
        protected void readSnapshot(State snapshot) {
            this.currentState = snapshot;
        }

        @Override
        protected void onFinalCommit() {
            int delta = currentState.level() - initialState.level();
            if (delta < 0) {
                CreatePotionHelper.drainCauldronLevels(level, pos, -delta);
            } else if (delta > 0) {
                CreatePotionHelper.fillCauldronLevels(level, pos, currentState.fluid(), currentState.potionTag(), delta);
            }

            if (currentState.bufferedDroplets() > 0
                    && currentState.bufferVariant() != null
                    && currentState.level() < 3) {
                CAULDRON_BUFFERS
                        .computeIfAbsent(level, ignored -> new HashMap<>())
                        .put(pos, new BufferedFluid(currentState.bufferVariant(), currentState.bufferedDroplets()));
            } else {
                Map<BlockPos, BufferedFluid> levelBuffers = CAULDRON_BUFFERS.get(level);
                if (levelBuffers != null) {
                    levelBuffers.remove(pos);
                    if (levelBuffers.isEmpty()) {
                        CAULDRON_BUFFERS.remove(level);
                    }
                }
            }
        }

        @Override
        public long insert(FluidVariant resource, long maxAmount, TransactionContext transaction) {
            StoragePreconditions.notBlankNotNegative(resource, maxAmount);
            if (maxAmount <= 0 || currentState.level() >= 3) {
                return 0;
            }

            Fluid incomingFluid = resource.getFluid();
            CompoundTag incomingTag = resource.getNbt();

            int maxLevels;
            if (currentState.level() == initialState.level()) {
                maxLevels = CreatePotionHelper.getFillableCauldronLevels(level, pos, incomingFluid, incomingTag);
            } else {
                maxLevels = getFillableLevelsInTransaction(incomingFluid, incomingTag);
            }

            if (maxLevels <= 0) {
                return 0;
            }

            if (currentState.bufferedDroplets() > 0 && currentState.bufferVariant() != null) {
                if (currentState.bufferVariant().getFluid() != incomingFluid) {
                    return 0;
                }
                if (CreatePotionHelper.isCreatePotionFluid(incomingFluid)
                        && !CreatePotionHelper.effectsMatch(currentState.bufferVariant().getNbt(), incomingTag)) {
                    return 0;
                }
            }

            long room = (long) maxLevels * DROPLETS_PER_LEVEL - currentState.bufferedDroplets();
            long toAccept = Math.min(maxAmount, Math.max(0L, room));
            if (toAccept <= 0) {
                return 0;
            }

            updateSnapshots(transaction);
            long totalBuffered = currentState.bufferedDroplets() + toAccept;
            int levelsToAdd = (int) Math.min(maxLevels, totalBuffered / DROPLETS_PER_LEVEL);
            long remainingBuffer = totalBuffered - (levelsToAdd * DROPLETS_PER_LEVEL);

            Fluid nextFluid = levelsToAdd > 0 ? incomingFluid : currentState.fluid();
            CompoundTag nextTag = currentState.potionTag();
            Component nextName = currentState.displayName();
            if (levelsToAdd > 0 && CreatePotionHelper.isCreatePotionFluid(incomingFluid)) {
                nextTag = currentState.potionTag() != null
                        ? currentState.potionTag()
                        : CreatePotionHelper.copyPotionTag(incomingTag, null);
                if (nextName == null) {
                    nextName = CreatePotionHelper.getPotionDisplayName(null, nextTag);
                }
            }

            FluidVariant nextBufferVariant = remainingBuffer > 0
                    ? (currentState.bufferVariant() != null ? currentState.bufferVariant() : resource)
                    : null;

            currentState = new State(
                    currentState.level() + levelsToAdd,
                    nextFluid,
                    nextTag,
                    nextName,
                    nextBufferVariant,
                    remainingBuffer
            );
            return toAccept;
        }

        private int getFillableLevelsInTransaction(Fluid incomingFluid, @Nullable CompoundTag incomingTag) {
            if (currentState.level() >= 3) return 0;
            if (currentState.level() == 0) {
                if (incomingFluid == Fluids.WATER) return 3;
                if (CreatePotionHelper.isCreatePotionFluid(incomingFluid)
                        && incomingTag != null
                        && !CreatePotionHelper.extractEffects(incomingTag).isEmpty()) {
                    return 3;
                }
                return 0;
            }
            if (currentState.fluid() == Fluids.WATER && incomingFluid == Fluids.WATER) {
                return 3 - currentState.level();
            }
            if (CreatePotionHelper.isCreatePotionFluid(currentState.fluid())
                    && CreatePotionHelper.isCreatePotionFluid(incomingFluid)
                    && CreatePotionHelper.effectsMatch(currentState.potionTag(), incomingTag)) {
                return 3 - currentState.level();
            }
            return 0;
        }

        @Override
        public long extract(FluidVariant resource, long maxAmount, TransactionContext transaction) {
            StoragePreconditions.notBlankNotNegative(resource, maxAmount);
            if (maxAmount < DROPLETS_PER_LEVEL || currentState.level() <= 0) {
                return 0;
            }
            FluidVariant currentResource = getResource();
            if (currentResource.isBlank() || resource.getFluid() != currentResource.getFluid()) {
                return 0;
            }
            if (CreatePotionHelper.isCreatePotionFluid(currentResource.getFluid())
                    && !CreatePotionHelper.effectsMatch(currentResource.getNbt(), resource.getNbt())) {
                return 0;
            }
            int levelsToDrain = (int) Math.min(currentState.level(), maxAmount / DROPLETS_PER_LEVEL);
            if (levelsToDrain <= 0) {
                return 0;
            }

            updateSnapshots(transaction);
            int nextLevel = currentState.level() - levelsToDrain;
            currentState = nextLevel == 0
                    ? new State(0, Fluids.EMPTY, null, null, null, 0L)
                    : new State(
                            nextLevel,
                            currentState.fluid(),
                            currentState.potionTag(),
                            currentState.displayName(),
                            currentState.bufferVariant(),
                            currentState.bufferedDroplets()
                    );
            return levelsToDrain * DROPLETS_PER_LEVEL;
        }

        @Override
        public boolean isResourceBlank() {
            return getResource().isBlank();
        }

        @Override
        public FluidVariant getResource() {
            if (currentState.level() <= 0 || currentState.fluid() == Fluids.EMPTY) {
                return FluidVariant.blank();
            }
            if (currentState.fluid() == Fluids.WATER) {
                return FluidVariant.of(Fluids.WATER);
            }
            if (CreatePotionHelper.isCreatePotionFluid(currentState.fluid()) && currentState.potionTag() != null) {
                return createPotionVariant(currentState.potionTag(), currentState.displayName());
            }
            return FluidVariant.blank();
        }

        @Override
        public long getAmount() {
            return getResource().isBlank() ? 0 : currentState.level() * DROPLETS_PER_LEVEL;
        }

        @Override
        public long getCapacity() {
            if (currentState.level() > 0 && currentState.fluid() == Fluids.EMPTY) {
                return 0L;
            }
            return DROPLETS_PER_LEVEL * 3;
        }
    }
}
