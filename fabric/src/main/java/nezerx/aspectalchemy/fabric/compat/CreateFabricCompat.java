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
import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.alchemy.PotionContents;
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

    private static @Nullable PotionContents getPotionContents(FluidVariant variant) {
        Optional<? extends PotionContents> opt = variant.getComponents().get(DataComponents.POTION_CONTENTS);
        return opt != null ? opt.orElse(null) : null;
    }

    private static FluidVariant createPotionVariant(
            @Nullable PotionContents contents,
            @Nullable Component displayName
    ) {
        Optional<Fluid> createPotion = CreatePotionHelper.getCreatePotionFluid();
        if (createPotion.isEmpty()) {
            return FluidVariant.blank();
        }
        PotionContents safe = CreatePotionHelper.copyContents(contents);
        DataComponentPatch.Builder patch = DataComponentPatch.builder()
                .set(DataComponents.POTION_CONTENTS, safe);
        Component resolvedName = displayName != null
                ? displayName
                : CreatePotionHelper.getPotionDisplayName(null, safe);
        if (resolvedName != null) {
            Component copy = resolvedName.copy();
            patch.set(DataComponents.CUSTOM_NAME, copy);
            patch.set(DataComponents.ITEM_NAME, copy);
        }
        return FluidVariant.of(createPotion.get(), patch.build());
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
                PotionContents incoming = getPotionContents(resource);
                updated = CreatePotionHelper.applyFillToBottle(current, incoming);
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
            if (maxAmount < DROPLETS_PER_LEVEL || !resource.equals(getResource())) {
                return 0;
            }
            ItemStack current = currentStack();
            ItemStack updated = current.getItem() instanceof MultiUseFluidBottleItem
                    ? CreateFluidBottleHelper.applyDrainFromFluidBottle(current)
                    : CreatePotionHelper.applyDrainFromBottle(current);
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
                    PotionContents contents = stack.get(DataComponents.POTION_CONTENTS);
                    Component displayName = CreatePotionHelper.getPotionDisplayName(stack, contents);
                    return createPotionVariant(contents, displayName);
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
                @Nullable PotionContents contents,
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
            if (snap.kind() == CreatePotionHelper.CauldronFluidKind.POTION && snap.potionContents() != null) {
                Optional<Fluid> createPotion = CreatePotionHelper.getCreatePotionFluid();
                if (createPotion.isPresent()) {
                    return new State(snap.level(), createPotion.get(), snap.potionContents(), snap.displayName(), bufVariant, bufDroplets);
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
                CreatePotionHelper.fillCauldronLevels(level, pos, currentState.fluid(), currentState.contents(), delta);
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
            PotionContents incomingContents = getPotionContents(resource);

            int maxLevels;
            if (currentState.level() == initialState.level()) {
                maxLevels = CreatePotionHelper.getFillableCauldronLevels(level, pos, incomingFluid, incomingContents);
            } else {
                // Already modified in this transaction: check compatibility against currentState
                maxLevels = getFillableLevelsInTransaction(incomingFluid, incomingContents);
            }

            if (maxLevels <= 0) {
                return 0;
            }

            if (currentState.bufferedDroplets() > 0 && currentState.bufferVariant() != null) {
                if (currentState.bufferVariant().getFluid() != incomingFluid) {
                    return 0;
                }
                if (CreatePotionHelper.isCreatePotionFluid(incomingFluid)
                        && !CreatePotionHelper.effectsMatch(getPotionContents(currentState.bufferVariant()), incomingContents)) {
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
            PotionContents nextContents = currentState.contents();
            Component nextName = currentState.displayName();
            if (levelsToAdd > 0 && CreatePotionHelper.isCreatePotionFluid(incomingFluid)) {
                nextContents = currentState.contents() != null
                        ? currentState.contents()
                        : CreatePotionHelper.copyContents(incomingContents);
                if (nextName == null) {
                    nextName = CreatePotionHelper.getPotionDisplayName(null, nextContents);
                }
            }

            FluidVariant nextBufferVariant = remainingBuffer > 0
                    ? (currentState.bufferVariant() != null ? currentState.bufferVariant() : resource)
                    : null;

            currentState = new State(
                    currentState.level() + levelsToAdd,
                    nextFluid,
                    nextContents,
                    nextName,
                    nextBufferVariant,
                    remainingBuffer
            );
            return toAccept;
        }

        private int getFillableLevelsInTransaction(Fluid incomingFluid, @Nullable PotionContents incomingContents) {
            if (currentState.level() >= 3) return 0;
            if (currentState.level() == 0) {
                if (incomingFluid == Fluids.WATER) return 3;
                if (CreatePotionHelper.isCreatePotionFluid(incomingFluid)
                        && incomingContents != null
                        && !CreatePotionHelper.extractEffects(incomingContents).isEmpty()) {
                    return 3;
                }
                return 0;
            }
            if (currentState.fluid() == Fluids.WATER && incomingFluid == Fluids.WATER) {
                return 3 - currentState.level();
            }
            if (CreatePotionHelper.isCreatePotionFluid(currentState.fluid())
                    && CreatePotionHelper.isCreatePotionFluid(incomingFluid)
                    && CreatePotionHelper.effectsMatch(currentState.contents(), incomingContents)) {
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
            if (currentResource.isBlank() || !currentResource.equals(resource)) {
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
                            currentState.contents(),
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
            if (CreatePotionHelper.isCreatePotionFluid(currentState.fluid()) && currentState.contents() != null) {
                return createPotionVariant(currentState.contents(), currentState.displayName());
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
