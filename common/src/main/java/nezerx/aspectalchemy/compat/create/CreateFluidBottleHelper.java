package nezerx.aspectalchemy.compat.create;

import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import nezerx.aspectalchemy.alchemy.BottleEnchantmentHelper;
import nezerx.aspectalchemy.item.MultiUseFluidBottleItem;
import nezerx.aspectalchemy.item.MultiUsePotionItem;
import nezerx.aspectalchemy.item.PotionStackAdapter;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;

public final class CreateFluidBottleHelper {
    public static final int MB_PER_LEVEL = CreatePotionHelper.MB_PER_LEVEL; // 250 mB

    public static final ResourceLocation CREATE_HONEY_ID =
            ResourceLocation.fromNamespaceAndPath("create", "honey");
    public static final ResourceLocation MINECRAFT_MILK_ID =
            ResourceLocation.withDefaultNamespace("milk");
    public static final ResourceLocation MILKLIB_STILL_MILK_ID =
            ResourceLocation.fromNamespaceAndPath("milk", "still_milk");
    public static final ResourceLocation CREATE_MILK_ID =
            ResourceLocation.fromNamespaceAndPath("create", "milk");

    // Verified in both NeoForge 21.1.215 Tags.Fluids and Fabric convention-tags-v2 ConventionalFluidTags
    public static final TagKey<Fluid> TAG_HONEY =
            TagKey.create(Registries.FLUID, ResourceLocation.fromNamespaceAndPath("c", "honey"));
    public static final TagKey<Fluid> TAG_MILK =
            TagKey.create(Registries.FLUID, ResourceLocation.fromNamespaceAndPath("c", "milk"));

    private CreateFluidBottleHelper() {}

    public static boolean isStillFluid(@Nullable Fluid fluid) {
        if (fluid == null || fluid == Fluids.EMPTY) {
            return false;
        }
        if (fluid instanceof FlowingFluid flowing) {
            return flowing.isSource(flowing.defaultFluidState());
        }
        return true;
    }

    public static @Nullable MultiUseFluidBottleItem.FluidKind getFluidKind(@Nullable Fluid fluid) {
        if (fluid == null || fluid == Fluids.EMPTY) {
            return null;
        }
        if (fluid == Fluids.WATER) {
            return MultiUseFluidBottleItem.FluidKind.WATER;
        }
        if (fluid == Fluids.LAVA) {
            return MultiUseFluidBottleItem.FluidKind.LAVA;
        }
        if (!isStillFluid(fluid)) {
            return null;
        }
        ResourceLocation id = BuiltInRegistries.FLUID.getKey(fluid);
        if (CREATE_HONEY_ID.equals(id) || fluid.defaultFluidState().is(TAG_HONEY)) {
            return MultiUseFluidBottleItem.FluidKind.HONEY;
        }
        if (MINECRAFT_MILK_ID.equals(id)
                || MILKLIB_STILL_MILK_ID.equals(id)
                || CREATE_MILK_ID.equals(id)
                || fluid.defaultFluidState().is(TAG_MILK)) {
            return MultiUseFluidBottleItem.FluidKind.MILK;
        }
        return null;
    }

    public static Optional<Fluid> resolveFluid(MultiUseFluidBottleItem.FluidKind kind) {
        return switch (kind) {
            case WATER -> Optional.of(Fluids.WATER);
            case LAVA -> Optional.of(Fluids.LAVA);
            case HONEY -> resolveFirstStillFluid(new ResourceLocation[]{CREATE_HONEY_ID}, TAG_HONEY);
            case MILK -> resolveFirstStillFluid(
                    new ResourceLocation[]{MINECRAFT_MILK_ID, MILKLIB_STILL_MILK_ID, CREATE_MILK_ID},
                    TAG_MILK
            );
        };
    }

    private static Optional<Fluid> resolveFirstStillFluid(ResourceLocation[] preferredIds, TagKey<Fluid> fallbackTag) {
        for (ResourceLocation id : preferredIds) {
            Optional<Fluid> opt = BuiltInRegistries.FLUID.getOptional(id);
            if (opt.isPresent() && isStillFluid(opt.get())) {
                return opt;
            }
        }
        Optional<HolderSet.Named<Fluid>> tagOpt = BuiltInRegistries.FLUID.getTag(fallbackTag);
        if (tagOpt.isPresent()) {
            for (Holder<Fluid> holder : tagOpt.get()) {
                Fluid candidate = holder.value();
                if (isStillFluid(candidate)) {
                    return Optional.of(candidate);
                }
            }
        }
        return Optional.empty();
    }

    public static boolean isFluidSupportedForFlask(Fluid fluid, Item emptyFlask) {
        if (CreatePotionHelper.isCreatePotionFluid(fluid)) {
            return CreatePotionHelper.getFilledPotionFor(emptyFlask) != null;
        }
        MultiUseFluidBottleItem.FluidKind kind = getFluidKind(fluid);
        if (kind == null) {
            return false;
        }
        // LAVA is only supported on glass_bottle_large via getFilledBottleFor
        return resolveFilledBottleItem(kind, emptyFlask) != null;
    }

    public static @Nullable Item resolveFilledBottleItem(MultiUseFluidBottleItem.FluidKind kind, Item emptyFlask) {
        return MultiUseFluidBottleItem.getFilledBottleFor(emptyFlask, kind);
    }

    public static @Nullable Item resolveEmptyFlask(Item filledBottle) {
        if (filledBottle instanceof MultiUseFluidBottleItem fluidBottle) {
            return fluidBottle.getEmptyBottle();
        }
        if (filledBottle instanceof MultiUsePotionItem potionItem) {
            return CreatePotionHelper.getEmptyBottleFor(potionItem);
        }
        return null;
    }

    public static int getMaxSipsForItem(Item item) {
        if (item instanceof MultiUseFluidBottleItem fluidBottle) {
            return fluidBottle.getMaxSips();
        }
        return CreatePotionHelper.getMaxSipsForItem(item);
    }

    public static int getMaxSipsForStack(ItemStack stack) {
        if (stack.isEmpty()) return 0;
        Item item = stack.getItem();
        if (item instanceof MultiUseFluidBottleItem fluidBottle) {
            return fluidBottle.getMaxSips(stack);
        }
        if (PotionStackAdapter.isEmptyMultiUseBottle(stack)) {
            int base = CreatePotionHelper.getMaxSipsForItem(item);
            return base > 0 ? BottleEnchantmentHelper.getEffectiveMaxSips(stack, base) : 0;
        }
        return CreatePotionHelper.getMaxSipsForStack(stack);
    }

    public static ItemStack applyFillToFluidBottle(ItemStack container, Fluid incomingFluid) {
        MultiUseFluidBottleItem.FluidKind kind = getFluidKind(incomingFluid);
        if (kind == null) {
            return ItemStack.EMPTY;
        }
        Item item = container.getItem();
        if (item instanceof MultiUseFluidBottleItem held) {
            if (held.getFluidKind() != kind) {
                return ItemStack.EMPTY;
            }
            int sips = held.getSipsLeft(container);
            if (sips >= held.getMaxSips(container)) {
                return ItemStack.EMPTY;
            }
            ItemStack result = container.copyWithCount(1);
            held.setSipsLeft(result, sips + 1);
            return result;
        }
        if (PotionStackAdapter.isEmptyMultiUseBottle(container)) {
            Item filledItem = resolveFilledBottleItem(kind, item);
            if (filledItem instanceof MultiUseFluidBottleItem target) {
                return MultiUseFluidBottleItem.createFilledStack(container, target, 1);
            }
        }
        return ItemStack.EMPTY;
    }

    public static ItemStack applyDrainFromFluidBottle(ItemStack container) {
        if (!(container.getItem() instanceof MultiUseFluidBottleItem held)) {
            return ItemStack.EMPTY;
        }
        int sips = held.getSipsLeft(container);
        if (sips <= 0) {
            return ItemStack.EMPTY;
        }
        if (sips == 1) {
            return BottleEnchantmentHelper.copyPreservedComponents(container, new ItemStack(held.getEmptyBottle()));
        }
        ItemStack result = container.copyWithCount(1);
        held.setSipsLeft(result, sips - 1);
        return result;
    }
}
