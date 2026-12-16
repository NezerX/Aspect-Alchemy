package nezerx.aspectalchemy.compat.supplementaries;

import dev.architectury.platform.Platform;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentHolder;
import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import nezerx.aspectalchemy.compat.create.CreatePotionHelper;
import nezerx.aspectalchemy.data.CauldronWorldSavedData;
import org.jetbrains.annotations.Nullable;

import java.lang.reflect.Method;

public final class SupplementariesCompat {
    private static final ResourceLocation SOFT_FLUID_REGISTRY_ID =
            ResourceLocation.fromNamespaceAndPath("moonlight", "soft_fluid");
    private static final ResourceLocation SOFT_FLUID_WATER_ID =
            ResourceLocation.fromNamespaceAndPath("moonlight", "water");
    private static final ResourceLocation SOFT_FLUID_POTION_ID =
            ResourceLocation.fromNamespaceAndPath("moonlight", "potion");

    private static boolean initialized = false;
    private static boolean available = false;
    private static Method softFluidStackOfMethod;
    private static Method softFluidStackGetCountMethod;
    private static Method softFluidStackFluidKeyMethod;
    private static Method fluidOfferOfMethod;
    private static Method fluidOfferFluidMethod;
    private static Method fluidOfferMinAmountMethod;

    private SupplementariesCompat() {}

    public static boolean isLoaded() {
        return Platform.isModLoaded("supplementaries");
    }

    private static synchronized void ensureInitialized() {
        if (initialized) return;
        initialized = true;
        try {
            Class<?> softFluidStackClass = Class.forName("net.mehvahdjukaar.moonlight.api.fluids.SoftFluidStack");
            Class<?> fluidOfferClass = Class.forName("net.mehvahdjukaar.moonlight.api.fluids.FluidOffer");
            softFluidStackOfMethod = softFluidStackClass.getMethod(
                    "of", Holder.class, int.class, DataComponentPatch.class
            );
            softFluidStackGetCountMethod = softFluidStackClass.getMethod("getCount");
            softFluidStackFluidKeyMethod = softFluidStackClass.getMethod("fluidKey");
            fluidOfferOfMethod = fluidOfferClass.getMethod("of", softFluidStackClass);
            fluidOfferFluidMethod = fluidOfferClass.getMethod("fluid");
            fluidOfferMinAmountMethod = fluidOfferClass.getMethod("minAmount");
            available = true;
        } catch (Throwable ignored) {
            available = false;
        }
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    public static @Nullable Object createPotionFluidOffer(
            ServerLevel level,
            int amount,
            PotionContents contents,
            @Nullable Component displayName
    ) {
        ensureInitialized();
        if (!available || amount <= 0) return null;
        try {
            ResourceKey<Registry<Object>> registryKey =
                    (ResourceKey) ResourceKey.createRegistryKey(SOFT_FLUID_REGISTRY_ID);
            ResourceKey<Object> potionKey = ResourceKey.create(registryKey, SOFT_FLUID_POTION_ID);
            Holder<?> potionHolder = level.registryAccess()
                    .lookupOrThrow(registryKey)
                    .getOrThrow(potionKey);

            DataComponentPatch.Builder patch = DataComponentPatch.builder()
                    .set(DataComponents.POTION_CONTENTS, CreatePotionHelper.copyContents(contents));
            if (displayName != null) {
                Component copy = displayName.copy();
                patch.set(DataComponents.CUSTOM_NAME, copy);
                patch.set(DataComponents.ITEM_NAME, copy);
            }

            Object sfStack = softFluidStackOfMethod.invoke(null, potionHolder, amount, patch.build());
            return fluidOfferOfMethod.invoke(null, sfStack);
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
            Object sfStack = fluidOfferFluidMethod.invoke(offer);
            int minAmount = (int) fluidOfferMinAmountMethod.invoke(offer);
            int count = (int) softFluidStackGetCountMethod.invoke(sfStack);
            ResourceKey<?> key = (ResourceKey<?>) softFluidStackFluidKeyMethod.invoke(sfStack);
            ResourceLocation fluidId = key.location();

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
                PotionContents contents = sfStack instanceof DataComponentHolder holder
                        ? holder.get(DataComponents.POTION_CONTENTS)
                        : null;
                int space = CreatePotionHelper.getFillablePotionCauldronLevels(level, pos, contents);
                if (space <= 0 || contents == null) {
                    return 0;
                }
                int levelsToAdd = Math.min(count, space);
                if (levelsToAdd <= 0 || levelsToAdd < minAmount) {
                    return 0;
                }
                CreatePotionHelper.fillPotionCauldronLevels(level, pos, contents, levelsToAdd);
                return Math.max(minAmount, levelsToAdd);
            }

            return null;
        } catch (Throwable ignored) {
            return null;
        }
    }
}
