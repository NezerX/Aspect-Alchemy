package nezerx.aspectalchemy.compat.supplementaries;

import dev.architectury.platform.Platform;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import nezerx.aspectalchemy.compat.create.CreatePotionHelper;
import nezerx.aspectalchemy.data.CauldronWorldSavedData;
import org.jetbrains.annotations.Nullable;

import java.lang.reflect.Constructor;
import java.lang.reflect.Method;

public final class SupplementariesCompat {
    private static final ResourceLocation SOFT_FLUID_REGISTRY_ID =
            new ResourceLocation("moonlight", "soft_fluid");
    private static final ResourceLocation SOFT_FLUID_WATER_ID =
            new ResourceLocation("moonlight", "water");
    private static final ResourceLocation SOFT_FLUID_POTION_ID =
            new ResourceLocation("moonlight", "potion");

    private static boolean initialized = false;
    private static boolean available = false;
    private static Class<?> softFluidStackClass;
    private static @Nullable Method softFluidStackOfMethod;
    private static @Nullable Constructor<?> softFluidStackConstructor;
    private static Method softFluidStackGetCountMethod;
    private static @Nullable Method softFluidStackFluidKeyMethod;
    private static @Nullable Method softFluidStackGetFluidMethod;
    private static @Nullable Method softFluidStackGetTagMethod;
    private static @Nullable Method fluidOfferOfMethod;
    private static @Nullable Method fluidOfferFluidMethod;
    private static @Nullable Method fluidOfferMinAmountMethod;

    private SupplementariesCompat() {}

    public static boolean isLoaded() {
        return Platform.isModLoaded("supplementaries");
    }

    private static synchronized void ensureInitialized() {
        if (initialized) return;
        initialized = true;
        try {
            softFluidStackClass = Class.forName("net.mehvahdjukaar.moonlight.api.fluids.SoftFluidStack");
            try {
                softFluidStackOfMethod = softFluidStackClass.getMethod("of", Holder.class, int.class, CompoundTag.class);
            } catch (NoSuchMethodException ignored) {
                softFluidStackConstructor = softFluidStackClass.getConstructor(Holder.class, int.class, CompoundTag.class);
            }

            softFluidStackGetCountMethod = softFluidStackClass.getMethod("getCount");
            try {
                softFluidStackFluidKeyMethod = softFluidStackClass.getMethod("fluidKey");
            } catch (NoSuchMethodException ignored) {
                softFluidStackGetFluidMethod = softFluidStackClass.getMethod("getFluid");
            }
            try {
                softFluidStackGetTagMethod = softFluidStackClass.getMethod("getTag");
            } catch (NoSuchMethodException ignored) {
                softFluidStackGetTagMethod = null;
            }

            try {
                Class<?> fluidOfferClass = Class.forName("net.mehvahdjukaar.moonlight.api.fluids.FluidOffer");
                fluidOfferOfMethod = fluidOfferClass.getMethod("of", softFluidStackClass);
                fluidOfferFluidMethod = fluidOfferClass.getMethod("fluid");
                fluidOfferMinAmountMethod = fluidOfferClass.getMethod("minAmount");
            } catch (ClassNotFoundException | NoSuchMethodException ignored) {
                fluidOfferOfMethod = null;
                fluidOfferFluidMethod = null;
                fluidOfferMinAmountMethod = null;
            }
            available = true;
        } catch (Throwable ignored) {
            available = false;
        }
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    public static @Nullable Object createPotionFluidOffer(
            ServerLevel level,
            int amount,
            CompoundTag potionTag,
            @Nullable Component displayName
    ) {
        ensureInitialized();
        if (!available || amount <= 0) return null;
        try {
            ResourceKey<Registry<Object>> registryKey =
                    (ResourceKey) ResourceKey.createRegistryKey(SOFT_FLUID_REGISTRY_ID);
            ResourceKey<Object> potionKey = ResourceKey.create(registryKey, SOFT_FLUID_POTION_ID);
            Holder<?> potionHolder = level.registryAccess()
                    .registryOrThrow(registryKey)
                    .getHolderOrThrow(potionKey);

            CompoundTag safeTag = CreatePotionHelper.copyPotionTag(potionTag, displayName);
            Object sfStack = softFluidStackOfMethod != null
                    ? softFluidStackOfMethod.invoke(null, potionHolder, amount, safeTag)
                    : softFluidStackConstructor.newInstance(potionHolder, amount, safeTag);
            return fluidOfferOfMethod != null ? fluidOfferOfMethod.invoke(null, sfStack) : sfStack;
        } catch (Throwable ignored) {
            return null;
        }
    }

    public static @Nullable Integer tryFillCauldronFromOffer(
            ServerLevel level,
            BlockPos pos,
            BlockState state,
            Object offer
    ) {
        ensureInitialized();
        if (!available || offer == null) return null;
        if (!state.is(Blocks.CAULDRON) && !state.is(Blocks.WATER_CAULDRON)) {
            return null;
        }

        try {
            Object sfStack;
            int minAmount;
            if (fluidOfferFluidMethod != null && !softFluidStackClass.isInstance(offer)) {
                sfStack = fluidOfferFluidMethod.invoke(offer);
                minAmount = (int) fluidOfferMinAmountMethod.invoke(offer);
            } else {
                sfStack = offer;
                minAmount = 1;
            }

            int count = (int) softFluidStackGetCountMethod.invoke(sfStack);
            ResourceLocation fluidId = resolveSoftFluidId(sfStack);
            if (fluidId == null) {
                return null;
            }

            if (SOFT_FLUID_WATER_ID.equals(fluidId)) {
                int space = state.is(Blocks.CAULDRON)
                        ? 3
                        : (3 - state.getValue(LayeredCauldronBlock.LEVEL));
                if (space <= 0) return 0;

                var cauldron = CauldronWorldSavedData.get(level).getValid(level, pos);
                if (cauldron != null && (cauldron.hasLoadedDye() || cauldron.isBrewCompleted() || cauldron.hasPumpedPotion())) {
                    return 0;
                }

                int requested = state.is(Blocks.CAULDRON) ? minAmount : count;
                int levelsToAdd = Math.min(requested, space);
                if (levelsToAdd <= 0 || levelsToAdd < minAmount) {
                    return 0;
                }
                CreatePotionHelper.fillCauldronLevels(level, pos, Fluids.WATER, null, levelsToAdd);
                return Math.max(minAmount, levelsToAdd);
            }

            if (SOFT_FLUID_POTION_ID.equals(fluidId)) {
                CompoundTag potionTag = softFluidStackGetTagMethod != null
                        ? (CompoundTag) softFluidStackGetTagMethod.invoke(sfStack)
                        : null;
                int space = CreatePotionHelper.getFillablePotionCauldronLevels(level, pos, potionTag);
                if (space <= 0 || potionTag == null) {
                    return 0;
                }
                int levelsToAdd = Math.min(count, space);
                if (levelsToAdd <= 0 || levelsToAdd < minAmount) {
                    return 0;
                }
                CreatePotionHelper.fillPotionCauldronLevels(level, pos, potionTag, levelsToAdd);
                return Math.max(minAmount, levelsToAdd);
            }

            return null;
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static @Nullable ResourceLocation resolveSoftFluidId(Object sfStack) throws Exception {
        if (softFluidStackFluidKeyMethod != null) {
            ResourceKey<?> key = (ResourceKey<?>) softFluidStackFluidKeyMethod.invoke(sfStack);
            return key != null ? key.location() : null;
        }
        if (softFluidStackGetFluidMethod != null) {
            Object fluidObj = softFluidStackGetFluidMethod.invoke(sfStack);
            if (fluidObj instanceof Holder<?> holder) {
                return holder.unwrapKey().map(ResourceKey::location).orElse(null);
            }
        }
        return null;
    }
}
