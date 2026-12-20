package nezerx.aspectalchemy.forge.compat;

import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.material.Fluid;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.capabilities.ICapabilityProvider;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.event.AttachCapabilitiesEvent;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandlerItem;
import nezerx.aspectalchemy.AspectAlchemyMod;
import nezerx.aspectalchemy.compat.create.CreateFluidBottleHelper;
import nezerx.aspectalchemy.compat.create.CreatePotionHelper;
import nezerx.aspectalchemy.item.MultiUseFluidBottleItem;
import nezerx.aspectalchemy.item.MultiUsePotionItem;
import nezerx.aspectalchemy.item.PotionStackAdapter;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;

public final class CreateForgeCompat {
    private static final ResourceLocation CAPABILITY_ID =
            new ResourceLocation(AspectAlchemyMod.MOD_ID, "multi_use_bottle_fluid");

    private CreateForgeCompat() {}

    public static FluidStack createPotionFluidStack(
            int amount,
            @Nullable CompoundTag potionTag,
            @Nullable Component displayName
    ) {
        Optional<Fluid> createPotion = CreatePotionHelper.getCreatePotionFluid();
        if (createPotion.isEmpty() || amount <= 0) {
            return FluidStack.EMPTY;
        }
        CompoundTag safeTag = CreatePotionHelper.copyPotionTag(potionTag, displayName);
        return new FluidStack(createPotion.get(), amount, safeTag);
    }

    public static void onAttachItemCapabilities(AttachCapabilitiesEvent<ItemStack> event) {
        ItemStack stack = event.getObject();
        if (stack.isEmpty()) return;
        if (!(stack.getItem() instanceof MultiUsePotionItem)
                && !(stack.getItem() instanceof MultiUseFluidBottleItem)
                && CreatePotionHelper.getFilledPotionFor(stack.getItem()) == null) {
            return;
        }
        event.addCapability(CAPABILITY_ID, new MultiUseBottleCapabilityProvider(stack));
    }

    private static final class MultiUseBottleCapabilityProvider implements ICapabilityProvider {
        private final ItemStack container;
        private final LazyOptional<IFluidHandlerItem> holder;

        private MultiUseBottleCapabilityProvider(ItemStack container) {
            this.container = container;
            this.holder = LazyOptional.of(() -> new MultiUseBottleFluidHandler(this.container));
        }

        @Override
        public @NotNull <T> LazyOptional<T> getCapability(@NotNull Capability<T> cap, @Nullable Direction side) {
            return cap == ForgeCapabilities.FLUID_HANDLER_ITEM || cap == ForgeCapabilities.FLUID_HANDLER
                    ? holder.cast()
                    : LazyOptional.empty();
        }
    }

    private static final class MultiUseBottleFluidHandler implements IFluidHandlerItem {
        private ItemStack container;

        private MultiUseBottleFluidHandler(ItemStack container) {
            this.container = container;
        }

        @Override
        public @NotNull ItemStack getContainer() {
            return container;
        }

        @Override
        public int getTanks() {
            return 1;
        }

        @Override
        public @NotNull FluidStack getFluidInTank(int tank) {
            if (tank != 0) return FluidStack.EMPTY;
            if (container.getItem() instanceof MultiUsePotionItem multi && !PotionStackAdapter.isEmptyPotion(container)) {
                int sips = multi.getSipsLeft(container);
                if (sips > 0) {
                    CompoundTag tag = container.getTag();
                    Component displayName = CreatePotionHelper.getPotionDisplayName(container, tag);
                    return createPotionFluidStack(sips * CreatePotionHelper.MB_PER_LEVEL, tag, displayName);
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
        public boolean isFluidValid(int tank, @NotNull FluidStack stack) {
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
                updated = CreatePotionHelper.applyFillToBottle(container, resource.getTag());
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
        public @NotNull FluidStack drain(FluidStack resource, FluidAction action) {
            if (resource.isEmpty() || resource.getAmount() < CreatePotionHelper.MB_PER_LEVEL) {
                return FluidStack.EMPTY;
            }
            FluidStack inTank = getFluidInTank(0);
            if (inTank.isEmpty() || inTank.getFluid() != resource.getFluid()) {
                return FluidStack.EMPTY;
            }
            if (CreatePotionHelper.isCreatePotionFluid(inTank.getFluid())
                    && !CreatePotionHelper.effectsMatch(inTank.getTag(), resource.getTag())) {
                return FluidStack.EMPTY;
            }
            return drain(CreatePotionHelper.MB_PER_LEVEL, action);
        }

        @Override
        public @NotNull FluidStack drain(int maxDrain, FluidAction action) {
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
            return new FluidStack(inTank, CreatePotionHelper.MB_PER_LEVEL);
        }
    }
}
