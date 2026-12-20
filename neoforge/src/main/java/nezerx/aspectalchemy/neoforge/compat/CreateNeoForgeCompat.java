package nezerx.aspectalchemy.neoforge.compat;

import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.IFluidHandlerItem;
import nezerx.aspectalchemy.compat.create.CreateFluidBottleHelper;
import nezerx.aspectalchemy.compat.create.CreatePotionHelper;
import nezerx.aspectalchemy.init.ModItems;
import nezerx.aspectalchemy.item.MultiUseFluidBottleItem;
import nezerx.aspectalchemy.item.MultiUsePotionItem;
import nezerx.aspectalchemy.item.PotionStackAdapter;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;

public final class CreateNeoForgeCompat {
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

    public static void registerCapabilities(RegisterCapabilitiesEvent event) {
        event.registerItem(
                Capabilities.FluidHandler.ITEM,
                (stack, ctx) -> new MultiUseBottleFluidHandler(stack),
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
                Capabilities.FluidHandler.BLOCK,
                (level, pos, state, blockEntity, side) -> new CauldronFluidHandler(level, pos),
                Blocks.CAULDRON,
                Blocks.WATER_CAULDRON
        );
    }

    private static final class MultiUseBottleFluidHandler implements IFluidHandlerItem {
        private ItemStack container;

        private MultiUseBottleFluidHandler(ItemStack container) {
            this.container = container;
        }

        @Override
        public ItemStack getContainer() {
            return container;
        }

        @Override
        public int getTanks() {
            return 1;
        }

        @Override
        public FluidStack getFluidInTank(int tank) {
            if (tank != 0) return FluidStack.EMPTY;
            if (container.getItem() instanceof MultiUsePotionItem multi && !PotionStackAdapter.isEmptyPotion(container)) {
                int sips = multi.getSipsLeft(container);
                if (sips > 0) {
                    PotionContents contents = container.get(DataComponents.POTION_CONTENTS);
                    Component displayName = CreatePotionHelper.getPotionDisplayName(container, contents);
                    return createPotionFluidStack(sips * CreatePotionHelper.MB_PER_LEVEL, contents, displayName);
                }
            }
            if (container.getItem() instanceof MultiUseFluidBottleItem fluidBottle) {
                int sips = fluidBottle.getSipsLeft(container);
                if (sips > 0) {
                    Optional<Fluid> fluidOpt = CreateFluidBottleHelper.resolveFluid(fluidBottle.getFluidKind());
                    if (fluidOpt.isPresent()) {
                        return new FluidStack(fluidOpt.get(), sips * CreatePotionHelper.MB_PER_LEVEL);
                    }
                }
            }
            return FluidStack.EMPTY;
        }

        @Override
        public int getTankCapacity(int tank) {
            return tank == 0
                    ? CreateFluidBottleHelper.getMaxSipsForItem(container.getItem()) * CreatePotionHelper.MB_PER_LEVEL
                    : 0;
        }

        @Override
        public boolean isFluidValid(int tank, FluidStack stack) {
            if (tank != 0 || stack.isEmpty()) {
                return false;
            }
            if (container.getItem() instanceof MultiUsePotionItem) {
                return CreatePotionHelper.isCreatePotionFluid(stack.getFluid());
            }
            if (container.getItem() instanceof MultiUseFluidBottleItem fluidBottle) {
                return CreateFluidBottleHelper.getFluidKind(stack.getFluid()) == fluidBottle.getFluidKind();
            }
            if (PotionStackAdapter.isEmptyMultiUseBottle(container)) {
                return CreateFluidBottleHelper.isFluidSupportedForFlask(stack.getFluid(), container.getItem());
            }
            return false;
        }

        @Override
        public int fill(FluidStack resource, FluidAction action) {
            if (resource.isEmpty() || resource.getAmount() < CreatePotionHelper.MB_PER_LEVEL) {
                return 0;
            }
            ItemStack updated;
            if (CreatePotionHelper.isCreatePotionFluid(resource.getFluid())) {
                PotionContents incoming = resource.get(DataComponents.POTION_CONTENTS);
                updated = CreatePotionHelper.applyFillToBottle(container, incoming);
            } else {
                updated = CreateFluidBottleHelper.applyFillToFluidBottle(container, resource.getFluid());
            }
            if (updated.isEmpty()) {
                return 0;
            }
            if (action.execute()) {
                this.container = updated;
            }
            return CreatePotionHelper.MB_PER_LEVEL;
        }

        @Override
        public FluidStack drain(FluidStack resource, FluidAction action) {
            if (resource.isEmpty() || resource.getAmount() < CreatePotionHelper.MB_PER_LEVEL) {
                return FluidStack.EMPTY;
            }
            FluidStack inTank = getFluidInTank(0);
            if (inTank.isEmpty() || !FluidStack.isSameFluidSameComponents(inTank, resource)) {
                return FluidStack.EMPTY;
            }
            return drain(CreatePotionHelper.MB_PER_LEVEL, action);
        }

        @Override
        public FluidStack drain(int maxDrain, FluidAction action) {
            if (maxDrain < CreatePotionHelper.MB_PER_LEVEL) {
                return FluidStack.EMPTY;
            }
            FluidStack inTank = getFluidInTank(0);
            if (inTank.isEmpty()) {
                return FluidStack.EMPTY;
            }
            ItemStack updated = container.getItem() instanceof MultiUseFluidBottleItem
                    ? CreateFluidBottleHelper.applyDrainFromFluidBottle(container)
                    : CreatePotionHelper.applyDrainFromBottle(container);
            if (updated.isEmpty()) {
                return FluidStack.EMPTY;
            }
            if (action.execute()) {
                this.container = updated;
            }
            return inTank.copyWithAmount(CreatePotionHelper.MB_PER_LEVEL);
        }
    }

    private static final class CauldronFluidHandler implements IFluidHandler {
        private final Level level;
        private final BlockPos pos;

        private CauldronFluidHandler(Level level, BlockPos pos) {
            this.level = level;
            this.pos = pos.immutable();
        }

        @Override
        public int getTanks() {
            return 1;
        }

        @Override
        public FluidStack getFluidInTank(int tank) {
            if (tank != 0 || !(level instanceof ServerLevel serverLevel)) {
                return FluidStack.EMPTY;
            }
            CreatePotionHelper.CauldronSnapshot snap = CreatePotionHelper.inspectCauldron(serverLevel, pos);
            if (snap.level() <= 0) {
                return FluidStack.EMPTY;
            }
            if (snap.kind() == CreatePotionHelper.CauldronFluidKind.WATER) {
                return new FluidStack(Fluids.WATER, snap.level() * CreatePotionHelper.MB_PER_LEVEL);
            }
            if (snap.kind() == CreatePotionHelper.CauldronFluidKind.POTION && snap.potionContents() != null) {
                return createPotionFluidStack(
                        snap.level() * CreatePotionHelper.MB_PER_LEVEL,
                        snap.potionContents(),
                        snap.displayName()
                );
            }
            return FluidStack.EMPTY;
        }

        @Override
        public int getTankCapacity(int tank) {
            return tank == 0 ? CreatePotionHelper.CAULDRON_CAPACITY_MB : 0;
        }

        @Override
        public boolean isFluidValid(int tank, FluidStack stack) {
            return tank == 0
                    && (stack.getFluid() == Fluids.WATER || CreatePotionHelper.isCreatePotionFluid(stack.getFluid()));
        }

        @Override
        public int fill(FluidStack resource, FluidAction action) {
            if (!(level instanceof ServerLevel serverLevel)
                    || resource.isEmpty()
                    || resource.getAmount() < CreatePotionHelper.MB_PER_LEVEL) {
                return 0;
            }
            PotionContents incoming = resource.get(DataComponents.POTION_CONTENTS);
            int maxLevels = CreatePotionHelper.getFillableCauldronLevels(
                    serverLevel, pos, resource.getFluid(), incoming
            );
            if (maxLevels <= 0) {
                return 0;
            }
            int levelsToAdd = Math.min(maxLevels, resource.getAmount() / CreatePotionHelper.MB_PER_LEVEL);
            if (levelsToAdd <= 0) {
                return 0;
            }
            if (action.execute()) {
                CreatePotionHelper.fillCauldronLevels(
                        serverLevel, pos, resource.getFluid(), incoming, levelsToAdd
                );
            }
            return levelsToAdd * CreatePotionHelper.MB_PER_LEVEL;
        }

        @Override
        public FluidStack drain(FluidStack resource, FluidAction action) {
            if (!(level instanceof ServerLevel)
                    || resource.isEmpty()
                    || resource.getAmount() < CreatePotionHelper.MB_PER_LEVEL) {
                return FluidStack.EMPTY;
            }
            FluidStack inTank = getFluidInTank(0);
            if (inTank.isEmpty() || !FluidStack.isSameFluidSameComponents(inTank, resource)) {
                return FluidStack.EMPTY;
            }
            return drain(resource.getAmount(), action);
        }

        @Override
        public FluidStack drain(int maxDrain, FluidAction action) {
            if (!(level instanceof ServerLevel serverLevel)
                    || maxDrain < CreatePotionHelper.MB_PER_LEVEL) {
                return FluidStack.EMPTY;
            }
            FluidStack inTank = getFluidInTank(0);
            if (inTank.isEmpty()) {
                return FluidStack.EMPTY;
            }
            int availableLevels = inTank.getAmount() / CreatePotionHelper.MB_PER_LEVEL;
            int levelsToDrain = Math.min(availableLevels, maxDrain / CreatePotionHelper.MB_PER_LEVEL);
            if (levelsToDrain <= 0) {
                return FluidStack.EMPTY;
            }
            if (action.execute()) {
                CreatePotionHelper.drainCauldronLevels(serverLevel, pos, levelsToDrain);
            }
            return inTank.copyWithAmount(levelsToDrain * CreatePotionHelper.MB_PER_LEVEL);
        }
    }
}
