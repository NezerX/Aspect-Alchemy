package nezerx.aspectalchemy.neoforge.compat;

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
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.transfer.EmptyResourceHandler;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.TransferPreconditions;
import net.neoforged.neoforge.transfer.access.ItemAccess;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.SnapshotJournal;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;
import nezerx.aspectalchemy.compat.create.CreateFluidBottleHelper;
import nezerx.aspectalchemy.compat.create.CreatePotionHelper;
import nezerx.aspectalchemy.init.ModItems;
import nezerx.aspectalchemy.item.MultiUseFluidBottleItem;
import nezerx.aspectalchemy.item.MultiUsePotionItem;
import nezerx.aspectalchemy.item.PotionStackAdapter;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.WeakHashMap;

public final class CreateNeoForgeCompat {
    private static final Map<ServerLevel, Map<BlockPos, BufferedFluid>> CAULDRON_BUFFERS = new WeakHashMap<>();

    private record BufferedFluid(FluidResource resource, int amount) {}

    private CreateNeoForgeCompat() {}

    public static FluidStack createPotionFluidStack(
            int amount,
            PotionContents contents,
            @Nullable Component displayName
    ) {
        Optional<Fluid> createPotion = CreatePotionHelper.getCreatePotionFluid();
        if (createPotion.isEmpty() || amount <= 0) {
            return FluidStack.EMPTY;
        }
        FluidStack stack = new FluidStack(createPotion.get(), amount);
        stack.set(DataComponents.POTION_CONTENTS, CreatePotionHelper.copyContents(contents));
        if (displayName != null) {
            Component copy = displayName.copy();
            stack.set(DataComponents.CUSTOM_NAME, copy);
            stack.set(DataComponents.ITEM_NAME, copy);
        }
        return stack;
    }

    public static FluidResource createPotionFluidResource(
            @Nullable PotionContents contents,
            @Nullable Component displayName
    ) {
        Optional<Fluid> createPotion = CreatePotionHelper.getCreatePotionFluid();
        if (createPotion.isEmpty()) {
            return FluidResource.EMPTY;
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
        return FluidResource.of(createPotion.get(), patch.build());
    }

    public static int tryFillCauldronFromPipe(
            ServerLevel level,
            BlockPos pos,
            FluidResource resource,
            int amount,
            TransactionContext transaction
    ) {
        return new CauldronFluidHandler(level, pos).insert(0, resource, amount, transaction);
    }

    public static void registerCapabilities(RegisterCapabilitiesEvent event) {
        event.registerItem(
                Capabilities.Fluid.ITEM,
                (stack, access) -> new MultiUseBottleFluidHandler(stack, access),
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

        event.registerBlock(
                Capabilities.Fluid.BLOCK,
                (level, pos, state, blockEntity, side) ->
                        level instanceof ServerLevel serverLevel
                                ? new CauldronFluidHandler(serverLevel, pos)
                                : EmptyResourceHandler.instance(),
                Blocks.CAULDRON,
                Blocks.WATER_CAULDRON
        );
    }

    private static final class MultiUseBottleFluidHandler implements ResourceHandler<FluidResource> {
        private final ItemStack initialStack;
        private final ItemAccess access;

        private MultiUseBottleFluidHandler(ItemStack initialStack, ItemAccess access) {
            this.initialStack = initialStack;
            this.access = access;
        }

        private ItemStack currentStack() {
            ItemResource resource = access.getResource();
            return resource.isEmpty() ? initialStack : resource.toStack();
        }

        @Override
        public int size() {
            return 1;
        }

        @Override
        public FluidResource getResource(int index) {
            Objects.checkIndex(index, 1);
            ItemStack stack = currentStack();
            if (stack.getItem() instanceof MultiUsePotionItem multi && !PotionStackAdapter.isEmptyPotion(stack)) {
                if (multi.getSipsLeft(stack) > 0) {
                    PotionContents contents = stack.get(DataComponents.POTION_CONTENTS);
                    Component displayName = CreatePotionHelper.getPotionDisplayName(stack, contents);
                    return createPotionFluidResource(contents, displayName);
                }
            }
            if (stack.getItem() instanceof MultiUseFluidBottleItem fluidBottle && fluidBottle.getSipsLeft(stack) > 0) {
                Optional<Fluid> fluidOpt = CreateFluidBottleHelper.resolveFluid(fluidBottle.getFluidKind());
                if (fluidOpt.isPresent()) {
                    return FluidResource.of(fluidOpt.get());
                }
            }
            return FluidResource.EMPTY;
        }

        @Override
        public long getAmountAsLong(int index) {
            Objects.checkIndex(index, 1);
            ItemStack stack = currentStack();
            if (stack.getItem() instanceof MultiUsePotionItem multi && !PotionStackAdapter.isEmptyPotion(stack)) {
                return (long) multi.getSipsLeft(stack) * CreatePotionHelper.MB_PER_LEVEL;
            }
            if (stack.getItem() instanceof MultiUseFluidBottleItem fluidBottle) {
                int sips = fluidBottle.getSipsLeft(stack);
                if (sips > 0 && CreateFluidBottleHelper.resolveFluid(fluidBottle.getFluidKind()).isPresent()) {
                    return (long) sips * CreatePotionHelper.MB_PER_LEVEL;
                }
            }
            return 0L;
        }

        @Override
        public long getCapacityAsLong(int index, FluidResource resource) {
            Objects.checkIndex(index, 1);
            if (!resource.isEmpty() && !isValid(index, resource)) {
                return 0L;
            }
            return (long) CreateFluidBottleHelper.getMaxSipsForItem(currentStack().getItem()) * CreatePotionHelper.MB_PER_LEVEL;
        }

        @Override
        public boolean isValid(int index, FluidResource resource) {
            Objects.checkIndex(index, 1);
            if (resource.isEmpty()) {
                return false;
            }
            ItemStack stack = currentStack();
            if (stack.getItem() instanceof MultiUsePotionItem) {
                return CreatePotionHelper.isCreatePotionFluid(resource.getFluid());
            }
            if (stack.getItem() instanceof MultiUseFluidBottleItem fluidBottle) {
                return CreateFluidBottleHelper.getFluidKind(resource.getFluid()) == fluidBottle.getFluidKind();
            }
            if (PotionStackAdapter.isEmptyMultiUseBottle(stack)) {
                return CreateFluidBottleHelper.isFluidSupportedForFlask(resource.getFluid(), stack.getItem());
            }
            return false;
        }

        @Override
        public int insert(int index, FluidResource resource, int amount, TransactionContext transaction) {
            Objects.checkIndex(index, 1);
            TransferPreconditions.checkNonEmptyNonNegative(resource, amount);
            if (amount < CreatePotionHelper.MB_PER_LEVEL) {
                return 0;
            }
            ItemStack current = currentStack();
            ItemStack updated;
            if (CreatePotionHelper.isCreatePotionFluid(resource.getFluid())) {
                PotionContents incoming = resource.getComponents().get(DataComponents.POTION_CONTENTS);
                updated = CreatePotionHelper.applyFillToBottle(current, incoming);
            } else {
                updated = CreateFluidBottleHelper.applyFillToFluidBottle(current, resource.getFluid());
            }
            if (updated.isEmpty()) {
                return 0;
            }
            if (access.exchange(ItemResource.of(updated), 1, transaction) == 1) {
                return CreatePotionHelper.MB_PER_LEVEL;
            }
            return 0;
        }

        @Override
        public int extract(int index, FluidResource resource, int amount, TransactionContext transaction) {
            Objects.checkIndex(index, 1);
            TransferPreconditions.checkNonEmptyNonNegative(resource, amount);
            if (amount < CreatePotionHelper.MB_PER_LEVEL || !resource.equals(getResource(0))) {
                return 0;
            }
            ItemStack current = currentStack();
            ItemStack updated = current.getItem() instanceof MultiUseFluidBottleItem
                    ? CreateFluidBottleHelper.applyDrainFromFluidBottle(current)
                    : CreatePotionHelper.applyDrainFromBottle(current);
            if (updated.isEmpty()) {
                return 0;
            }
            if (access.exchange(ItemResource.of(updated), 1, transaction) == 1) {
                return CreatePotionHelper.MB_PER_LEVEL;
            }
            return 0;
        }
    }

    private static final class CauldronFluidHandler extends SnapshotJournal<CauldronFluidHandler.State>
            implements ResourceHandler<FluidResource> {

        private record State(
                int level,
                Fluid fluid,
                @Nullable PotionContents contents,
                @Nullable Component displayName,
                @Nullable FluidResource bufferResource,
                int bufferedMb
        ) {}

        private final ServerLevel level;
        private final BlockPos pos;
        private final State initialState;
        private State currentState;

        private CauldronFluidHandler(ServerLevel level, BlockPos pos) {
            this.level = level;
            this.pos = pos.immutable();
            this.initialState = readWorldState();
            this.currentState = this.initialState;
        }

        private State readWorldState() {
            Map<BlockPos, BufferedFluid> levelBuffers = CAULDRON_BUFFERS.get(level);
            BufferedFluid buf = levelBuffers != null ? levelBuffers.get(pos) : null;
            FluidResource bufResource = buf != null && buf.amount() > 0 ? buf.resource() : null;
            int bufAmount = bufResource != null ? buf.amount() : 0;

            CreatePotionHelper.CauldronSnapshot snap = CreatePotionHelper.inspectCauldron(level, pos);
            if (snap.level() <= 0) {
                return new State(0, Fluids.EMPTY, null, null, bufResource, bufAmount);
            }
            if (snap.kind() == CreatePotionHelper.CauldronFluidKind.WATER) {
                return new State(snap.level(), Fluids.WATER, null, null, bufResource, bufAmount);
            }
            if (snap.kind() == CreatePotionHelper.CauldronFluidKind.POTION && snap.potionContents() != null) {
                Optional<Fluid> createPotion = CreatePotionHelper.getCreatePotionFluid();
                if (createPotion.isPresent()) {
                    return new State(snap.level(), createPotion.get(), snap.potionContents(), snap.displayName(), bufResource, bufAmount);
                }
            }
            return new State(snap.level(), Fluids.EMPTY, null, null, null, 0);
        }

        @Override
        protected State createSnapshot() {
            return currentState;
        }

        @Override
        protected void revertToSnapshot(State snapshot) {
            this.currentState = snapshot;
        }

        @Override
        protected void onRootCommit(State originalState) {
            int delta = currentState.level() - initialState.level();
            if (delta < 0) {
                CreatePotionHelper.drainCauldronLevels(level, pos, -delta);
            } else if (delta > 0) {
                CreatePotionHelper.fillCauldronLevels(level, pos, currentState.fluid(), currentState.contents(), delta);
            }

            if (currentState.bufferedMb() > 0
                    && currentState.bufferResource() != null
                    && currentState.level() < 3) {
                CAULDRON_BUFFERS
                        .computeIfAbsent(level, ignored -> new HashMap<>())
                        .put(pos, new BufferedFluid(currentState.bufferResource(), currentState.bufferedMb()));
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
        public int size() {
            return 1;
        }

        @Override
        public FluidResource getResource(int index) {
            Objects.checkIndex(index, 1);
            if (currentState.level() <= 0 || currentState.fluid() == Fluids.EMPTY) {
                return FluidResource.EMPTY;
            }
            if (currentState.fluid() == Fluids.WATER) {
                return FluidResource.of(Fluids.WATER);
            }
            if (CreatePotionHelper.isCreatePotionFluid(currentState.fluid()) && currentState.contents() != null) {
                return createPotionFluidResource(currentState.contents(), currentState.displayName());
            }
            return FluidResource.EMPTY;
        }

        @Override
        public long getAmountAsLong(int index) {
            Objects.checkIndex(index, 1);
            return getResource(0).isEmpty() ? 0L : (long) currentState.level() * CreatePotionHelper.MB_PER_LEVEL;
        }

        @Override
        public long getCapacityAsLong(int index, FluidResource resource) {
            Objects.checkIndex(index, 1);
            if (!resource.isEmpty() && !isValid(index, resource)) {
                return 0L;
            }
            if (currentState.level() > 0 && currentState.fluid() == Fluids.EMPTY) {
                return 0L;
            }
            return CreatePotionHelper.CAULDRON_CAPACITY_MB;
        }

        @Override
        public boolean isValid(int index, FluidResource resource) {
            Objects.checkIndex(index, 1);
            return !resource.isEmpty()
                    && (resource.getFluid() == Fluids.WATER || CreatePotionHelper.isCreatePotionFluid(resource.getFluid()));
        }

        @Override
        public int insert(int index, FluidResource resource, int amount, TransactionContext transaction) {
            Objects.checkIndex(index, 1);
            TransferPreconditions.checkNonEmptyNonNegative(resource, amount);
            if (amount <= 0 || currentState.level() >= 3) {
                return 0;
            }

            Fluid incomingFluid = resource.getFluid();
            PotionContents incomingContents = resource.getComponents().get(DataComponents.POTION_CONTENTS);

            int maxLevels = currentState.level() == initialState.level()
                    ? CreatePotionHelper.getFillableCauldronLevels(level, pos, incomingFluid, incomingContents)
                    : getFillableLevelsInTransaction(incomingFluid, incomingContents);

            if (maxLevels <= 0) {
                return 0;
            }

            if (currentState.bufferedMb() > 0 && currentState.bufferResource() != null) {
                if (currentState.bufferResource().getFluid() != incomingFluid) {
                    return 0;
                }
                if (CreatePotionHelper.isCreatePotionFluid(incomingFluid)) {
                    PotionContents bufContents = currentState.bufferResource().getComponents().get(DataComponents.POTION_CONTENTS);
                    if (!CreatePotionHelper.effectsMatch(bufContents, incomingContents)) {
                        return 0;
                    }
                }
            }

            int room = maxLevels * CreatePotionHelper.MB_PER_LEVEL - currentState.bufferedMb();
            int toAccept = Math.min(amount, Math.max(0, room));
            if (toAccept <= 0) {
                return 0;
            }

            updateSnapshots(transaction);
            int totalBuffered = currentState.bufferedMb() + toAccept;
            int levelsToAdd = Math.min(maxLevels, totalBuffered / CreatePotionHelper.MB_PER_LEVEL);
            int remainingBuffer = totalBuffered - (levelsToAdd * CreatePotionHelper.MB_PER_LEVEL);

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

            FluidResource nextBufferResource = remainingBuffer > 0
                    ? (currentState.bufferResource() != null ? currentState.bufferResource() : resource)
                    : null;

            currentState = new State(
                    currentState.level() + levelsToAdd,
                    nextFluid,
                    nextContents,
                    nextName,
                    nextBufferResource,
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
        public int extract(int index, FluidResource resource, int amount, TransactionContext transaction) {
            Objects.checkIndex(index, 1);
            TransferPreconditions.checkNonEmptyNonNegative(resource, amount);
            if (amount < CreatePotionHelper.MB_PER_LEVEL || currentState.level() <= 0) {
                return 0;
            }
            FluidResource currentResource = getResource(0);
            if (currentResource.isEmpty() || !currentResource.equals(resource)) {
                return 0;
            }
            int levelsToDrain = Math.min(currentState.level(), amount / CreatePotionHelper.MB_PER_LEVEL);
            if (levelsToDrain <= 0) {
                return 0;
            }

            updateSnapshots(transaction);
            int nextLevel = currentState.level() - levelsToDrain;
            currentState = nextLevel == 0
                    ? new State(0, Fluids.EMPTY, null, null, null, 0)
                    : new State(
                            nextLevel,
                            currentState.fluid(),
                            currentState.contents(),
                            currentState.displayName(),
                            currentState.bufferResource(),
                            currentState.bufferedMb()
                    );
            return levelsToDrain * CreatePotionHelper.MB_PER_LEVEL;
        }
    }
}
