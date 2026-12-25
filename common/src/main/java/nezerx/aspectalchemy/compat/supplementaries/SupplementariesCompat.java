package nezerx.aspectalchemy.compat.supplementaries;

import dev.architectury.event.EventResult;
import dev.architectury.platform.Platform;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentHolder;
import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import nezerx.aspectalchemy.compat.create.CreatePotionHelper;
import nezerx.aspectalchemy.data.CauldronWorldSavedData;
import nezerx.aspectalchemy.item.MultiUseFluidBottleItem;
import nezerx.aspectalchemy.item.MultiUsePotionItem;
import nezerx.aspectalchemy.item.PotionStackAdapter;
import org.jetbrains.annotations.Nullable;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Optional;
import java.util.function.Supplier;

public final class SupplementariesCompat {
    private static final ResourceLocation SOFT_FLUID_REGISTRY_ID =
            ResourceLocation.fromNamespaceAndPath("moonlight", "soft_fluid");
    private static final ResourceLocation SOFT_FLUID_REGISTRY_PLURAL_ID =
            ResourceLocation.fromNamespaceAndPath("moonlight", "soft_fluids");
    private static final ResourceLocation SOFT_FLUID_WATER_ID =
            ResourceLocation.fromNamespaceAndPath("moonlight", "water");
    private static final ResourceLocation SOFT_FLUID_HONEY_ID =
            ResourceLocation.fromNamespaceAndPath("moonlight", "honey");
    private static final ResourceLocation SOFT_FLUID_MILK_ID =
            ResourceLocation.fromNamespaceAndPath("moonlight", "milk");
    private static final ResourceLocation SOFT_FLUID_LAVA_ID =
            ResourceLocation.fromNamespaceAndPath("moonlight", "lava");
    private static final ResourceLocation SOFT_FLUID_POTION_ID =
            ResourceLocation.fromNamespaceAndPath("moonlight", "potion");
    private static final ResourceLocation SUPPLEMENTARIES_JAR_ID =
            ResourceLocation.fromNamespaceAndPath("supplementaries", "jar");

    private static boolean initialized = false;
    private static boolean available = false;
    private static Class<?> softFluidStackClass;
    private static @Nullable Class<?> builtinSoftFluidsClass;
    private static Method softFluidStackOfMethod;
    private static @Nullable Method softFluidStackOfSimpleMethod;
    private static Method softFluidStackGetCountMethod;
    private static Method softFluidStackFluidKeyMethod;
    private static @Nullable Method softFluidStackIsEmptyMethod;
    private static @Nullable Method softFluidStackShrinkMethod;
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
            softFluidStackClass = Class.forName("net.mehvahdjukaar.moonlight.api.fluids.SoftFluidStack");
            Class<?> fluidOfferClass = Class.forName("net.mehvahdjukaar.moonlight.api.fluids.FluidOffer");
            softFluidStackOfMethod = softFluidStackClass.getMethod(
                    "of", Holder.class, int.class, DataComponentPatch.class
            );
            softFluidStackOfSimpleMethod = findOptionalMethod(
                    softFluidStackClass, "of", Holder.class, int.class
            );
            softFluidStackGetCountMethod = softFluidStackClass.getMethod("getCount");
            softFluidStackFluidKeyMethod = softFluidStackClass.getMethod("fluidKey");
            softFluidStackIsEmptyMethod = findOptionalMethod(softFluidStackClass, "isEmpty");
            softFluidStackShrinkMethod = findOptionalMethod(softFluidStackClass, "shrink", int.class);
            fluidOfferOfMethod = fluidOfferClass.getMethod("of", softFluidStackClass);
            fluidOfferFluidMethod = fluidOfferClass.getMethod("fluid");
            fluidOfferMinAmountMethod = fluidOfferClass.getMethod("minAmount");
            try {
                builtinSoftFluidsClass = Class.forName("net.mehvahdjukaar.moonlight.api.fluids.MLBuiltinSoftFluids");
            } catch (Throwable ignored) {
                builtinSoftFluidsClass = null;
            }
            available = true;
        } catch (Throwable ignored) {
            available = false;
        }
    }

    private static @Nullable Method findOptionalMethod(Class<?> type, String name, Class<?>... params) {
        try {
            return type.getMethod(name, params);
        } catch (NoSuchMethodException ignored) {
            return null;
        }
    }

    private static @Nullable Object getJarTank(BlockEntity be) {
        for (String methodName : new String[]{"getSoftFluidTank", "getFluidHolder"}) {
            Method m = findOptionalMethod(be.getClass(), methodName);
            if (m != null) {
                try {
                    Object tank = m.invoke(be);
                    if (tank != null) return tank;
                } catch (Throwable ignored) {
                    // try next candidate
                }
            }
        }
        return null;
    }

    private static @Nullable Object getTankFluid(Object tank) throws Exception {
        Method m = findOptionalMethod(tank.getClass(), "getFluid");
        return m != null ? m.invoke(tank) : null;
    }

    private static int getTankCount(Object tank, @Nullable Object currentFluid) throws Exception {
        for (String name : new String[]{"getFluidCount", "getCount"}) {
            Method m = findOptionalMethod(tank.getClass(), name);
            if (m != null) {
                return (int) m.invoke(tank);
            }
        }
        if (currentFluid != null && softFluidStackGetCountMethod != null) {
            return (int) softFluidStackGetCountMethod.invoke(currentFluid);
        }
        return 0;
    }

    private static int getTankCapacity(Object tank) throws Exception {
        Method m = findOptionalMethod(tank.getClass(), "getCapacity");
        return m != null ? (int) m.invoke(tank) : 0;
    }

    private static boolean isFluidEmpty(@Nullable Object sfStack) throws Exception {
        if (sfStack == null) return true;
        if (softFluidStackIsEmptyMethod != null) {
            return (boolean) softFluidStackIsEmptyMethod.invoke(sfStack);
        }
        return (int) softFluidStackGetCountMethod.invoke(sfStack) <= 0;
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static @Nullable Holder<?> resolveSoftFluidHolder(
            Level level,
            ResourceLocation fluidId,
            String builtinFieldName
    ) {
        for (ResourceLocation regId : new ResourceLocation[]{SOFT_FLUID_REGISTRY_ID, SOFT_FLUID_REGISTRY_PLURAL_ID}) {
            try {
                ResourceKey<Registry<Object>> registryKey = (ResourceKey) ResourceKey.createRegistryKey(regId);
                Optional<Registry<Object>> regOpt = level.registryAccess().registry(registryKey);
                if (regOpt.isPresent()) {
                    ResourceKey<Object> key = ResourceKey.create(registryKey, fluidId);
                    Optional<Holder.Reference<Object>> holderOpt = regOpt.get().getHolder(key);
                    if (holderOpt.isPresent()) {
                        return holderOpt.get();
                    }
                }
            } catch (Throwable ignored) {
                // try next registry ID or builtin field fallback
            }
        }

        if (builtinSoftFluidsClass != null) {
            try {
                Field field = builtinSoftFluidsClass.getField(builtinFieldName);
                Object value = field.get(null);
                if (value instanceof Supplier<?> supplier) {
                    value = supplier.get();
                }
                if (value instanceof Optional<?> opt) {
                    value = opt.orElse(null);
                }
                if (value instanceof Holder<?> holder) {
                    return holder;
                }
            } catch (Throwable ignored) {
                // field missing or inaccessible
            }
        }
        return null;
    }

    private static ResourceLocation getSoftFluidId(MultiUseFluidBottleItem.FluidKind kind) {
        return switch (kind) {
            case WATER -> SOFT_FLUID_WATER_ID;
            case HONEY -> SOFT_FLUID_HONEY_ID;
            case MILK -> SOFT_FLUID_MILK_ID;
            case LAVA -> SOFT_FLUID_LAVA_ID;
        };
    }

    private static String getBuiltinFieldName(MultiUseFluidBottleItem.FluidKind kind) {
        return switch (kind) {
            case WATER -> "WATER";
            case HONEY -> "HONEY";
            case MILK -> "MILK";
            case LAVA -> "LAVA";
        };
    }

    private static @Nullable MultiUseFluidBottleItem.FluidKind getFluidKindForSoftFluidId(@Nullable ResourceLocation id) {
        if (SOFT_FLUID_WATER_ID.equals(id)) return MultiUseFluidBottleItem.FluidKind.WATER;
        if (SOFT_FLUID_HONEY_ID.equals(id)) return MultiUseFluidBottleItem.FluidKind.HONEY;
        if (SOFT_FLUID_MILK_ID.equals(id)) return MultiUseFluidBottleItem.FluidKind.MILK;
        if (SOFT_FLUID_LAVA_ID.equals(id)) return MultiUseFluidBottleItem.FluidKind.LAVA;
        return null;
    }

    private static @Nullable Object createPotionSoftFluidStack(
            Level level,
            int amount,
            PotionContents contents,
            @Nullable Component displayName
    ) throws Exception {
        if (softFluidStackOfMethod == null || amount <= 0) return null;
        Holder<?> potionHolder = resolveSoftFluidHolder(level, SOFT_FLUID_POTION_ID, "POTION");
        if (potionHolder == null) return null;

        PotionContents safeContents = CreatePotionHelper.copyContents(contents);
        DataComponentPatch.Builder patch = DataComponentPatch.builder()
                .set(DataComponents.POTION_CONTENTS, safeContents);
        Component resolvedName = displayName != null
                ? displayName
                : CreatePotionHelper.getPotionDisplayName(null, safeContents);
        if (resolvedName != null) {
            Component copy = resolvedName.copy();
            patch.set(DataComponents.CUSTOM_NAME, copy);
            patch.set(DataComponents.ITEM_NAME, copy);
        }
        return softFluidStackOfMethod.invoke(null, potionHolder, amount, patch.build());
    }

    private static @Nullable Object createFluidSoftFluidStack(
            Level level,
            MultiUseFluidBottleItem.FluidKind kind,
            int amount
    ) throws Exception {
        if (amount <= 0) return null;
        Holder<?> holder = resolveSoftFluidHolder(level, getSoftFluidId(kind), getBuiltinFieldName(kind));
        if (holder == null) return null;
        if (softFluidStackOfMethod != null) {
            return softFluidStackOfMethod.invoke(null, holder, amount, DataComponentPatch.EMPTY);
        }
        if (softFluidStackOfSimpleMethod != null) {
            return softFluidStackOfSimpleMethod.invoke(null, holder, amount);
        }
        return null;
    }

    /**
     * Checks whether the jar's tank accepts the given {@code SoftFluidStack} without mutating it.
     * Returns {@code null} when no non-mutating check method exists on the tank class.
     */
    private static @Nullable Boolean canTankAcceptFluid(Object tank, Object sfStack) {
        try {
            Method addSim = findOptionalMethod(tank.getClass(), "addFluid", softFluidStackClass, boolean.class);
            if (addSim != null) {
                Object res = addSim.invoke(tank, sfStack, true);
                if (res instanceof Number n) return n.intValue() > 0;
                if (res instanceof Boolean b) return b;
            }
            for (String name : new String[]{"canAddFluid", "canAdd", "isFluidAllowed", "isFluidValid"}) {
                Method m = findOptionalMethod(tank.getClass(), name, softFluidStackClass);
                if (m != null) {
                    Object res = m.invoke(tank, sfStack);
                    if (res instanceof Boolean b) return b;
                    if (res instanceof Number n) return n.intValue() > 0;
                }
            }
            Method canAddWithAmt = findOptionalMethod(tank.getClass(), "canAddFluid", softFluidStackClass, int.class);
            if (canAddWithAmt != null) {
                Object res = canAddWithAmt.invoke(tank, sfStack, 1);
                if (res instanceof Boolean b) return b;
                if (res instanceof Number n) return n.intValue() > 0;
            }
        } catch (Throwable ignored) {
            return null;
        }
        return null;
    }

    private static int tryAddOneToTank(Object tank, Object sfStack, int beforeCount) throws Exception {
        Method addSim = findOptionalMethod(tank.getClass(), "addFluid", softFluidStackClass, boolean.class);
        if (addSim != null) {
            Object res = addSim.invoke(tank, sfStack, false);
            if (res instanceof Number n) return n.intValue();
            if (res instanceof Boolean b) return b ? 1 : 0;
        }
        Method add = findOptionalMethod(tank.getClass(), "addFluid", softFluidStackClass);
        if (add != null) {
            Object res = add.invoke(tank, sfStack);
            if (res instanceof Number n) return n.intValue();
            if (res instanceof Boolean b) return b ? 1 : 0;
        }
        if (beforeCount <= 0) {
            Method setFluid = findOptionalMethod(tank.getClass(), "setFluid", softFluidStackClass);
            if (setFluid != null) {
                setFluid.invoke(tank, sfStack);
                return getTankCount(tank, getTankFluid(tank)) - beforeCount;
            }
        }
        return 0;
    }

    private static boolean tryRemoveOneFromTank(Object tank, @Nullable Object currentFluid, int beforeCount) throws Exception {
        Method removeSim = findOptionalMethod(tank.getClass(), "removeFluid", int.class, boolean.class);
        if (removeSim != null) {
            Object res = removeSim.invoke(tank, 1, false);
            if (res instanceof Boolean b) return b;
            if (res != null && !isFluidEmpty(res)) return true;
        }
        Method remove = findOptionalMethod(tank.getClass(), "removeFluid", int.class);
        if (remove != null) {
            Object res = remove.invoke(tank, 1);
            if (res instanceof Boolean b) return b;
            if (res != null && !isFluidEmpty(res)) return true;
        }
        Method shrink = findOptionalMethod(tank.getClass(), "shrink", int.class);
        if (shrink != null) {
            shrink.invoke(tank, 1);
            return getTankCount(tank, getTankFluid(tank)) < beforeCount;
        }
        if (currentFluid != null && softFluidStackShrinkMethod != null) {
            softFluidStackShrinkMethod.invoke(currentFluid, 1);
            return getTankCount(tank, getTankFluid(tank)) < beforeCount;
        }
        return false;
    }

    public static EventResult onRightClickBlock(Player player, InteractionHand hand, BlockPos pos, Direction face) {
        if (!isLoaded()) {
            return EventResult.pass();
        }
        ItemStack stack = player.getItemInHand(hand);
        if (stack.isEmpty()) {
            return EventResult.pass();
        }
        boolean isMultiUsePotion = stack.getItem() instanceof MultiUsePotionItem;
        boolean isMultiUseFluid = stack.getItem() instanceof MultiUseFluidBottleItem;
        boolean isEmptyBottle = PotionStackAdapter.isEmptyMultiUseBottle(stack);
        if (!isMultiUsePotion && !isMultiUseFluid && !isEmptyBottle) {
            return EventResult.pass();
        }

        Level level = player.level();
        if (!level.mayInteract(player, pos)) {
            return EventResult.pass();
        }
        BlockState state = level.getBlockState(pos);
        if (!SUPPLEMENTARIES_JAR_ID.equals(BuiltInRegistries.BLOCK.getKey(state.getBlock()))) {
            return EventResult.pass();
        }

        ensureInitialized();
        if (!available) {
            return EventResult.pass();
        }

        BlockEntity be = level.getBlockEntity(pos);
        if (be == null) {
            return EventResult.pass();
        }

        try {
            Object tank = getJarTank(be);
            if (tank == null) {
                return EventResult.pass();
            }

            Object currentFluid = getTankFluid(tank);
            boolean tankEmpty = isFluidEmpty(currentFluid);
            int count = tankEmpty ? 0 : getTankCount(tank, currentFluid);
            int capacity = getTankCapacity(tank);
            ResourceLocation existingFluidId = null;
            if (!tankEmpty) {
                ResourceKey<?> existingKey = (ResourceKey<?>) softFluidStackFluidKeyMethod.invoke(currentFluid);
                existingFluidId = existingKey != null ? existingKey.location() : null;
            }

            // ── Shift + RMB -> pour 1 sip into jar (never drink / never dump beside jar) ──
            if (player.isShiftKeyDown()) {
                if (isMultiUsePotion) {
                    return handlePourPotionIntoJar(
                            level, pos, state, be, player, hand, stack,
                            (MultiUsePotionItem) stack.getItem(),
                            tank, currentFluid, tankEmpty, existingFluidId, count, capacity
                    );
                }
                if (isMultiUseFluid) {
                    return handlePourFluidIntoJar(
                            level, pos, state, be, player, hand, stack,
                            (MultiUseFluidBottleItem) stack.getItem(),
                            tank, tankEmpty, existingFluidId, count, capacity
                    );
                }
                return EventResult.pass();
            }

            // ── Plain RMB -> scoop 1 sip from jar ─────────────────────────────────
            if (tankEmpty || count <= 0 || existingFluidId == null) {
                return EventResult.pass();
            }

            // 1. Potion jar -> empty flask or matching non-full MultiUsePotionItem
            if (SOFT_FLUID_POTION_ID.equals(existingFluidId)) {
                if (!isMultiUsePotion && !isEmptyBottle) {
                    return EventResult.pass();
                }
                PotionContents jarContents = currentFluid instanceof DataComponentHolder holder
                        ? holder.get(DataComponents.POTION_CONTENTS)
                        : null;
                ItemStack filled = CreatePotionHelper.applyFillToBottle(stack, jarContents);
                if (filled.isEmpty()) {
                    return EventResult.pass();
                }

                if (level.isClientSide) {
                    return EventResult.interruptTrue();
                }

                if (!tryRemoveOneFromTank(tank, currentFluid, count)) {
                    return EventResult.pass();
                }

                applyScoopedStack(player, hand, stack, filled);
                level.playSound(null, pos, SoundEvents.BOTTLE_FILL, SoundSource.BLOCKS, 1.0F, 1.0F);
                be.setChanged();
                level.sendBlockUpdated(pos, state, state, Block.UPDATE_ALL);
                return EventResult.interruptTrue();
            }

            // 2. Water / honey / milk / lava jar -> empty flask or partial matching MultiUseFluidBottleItem
            MultiUseFluidBottleItem.FluidKind jarKind = getFluidKindForSoftFluidId(existingFluidId);
            if (jarKind == null) {
                return EventResult.pass();
            }
            return handleScoopFluidFromJar(
                    level, pos, state, be, player, hand, stack,
                    jarKind, tank, currentFluid, count
            );
        } catch (Throwable ignored) {
            return EventResult.pass();
        }
    }

    private static EventResult handlePourPotionIntoJar(
            Level level,
            BlockPos pos,
            BlockState state,
            BlockEntity be,
            Player player,
            InteractionHand hand,
            ItemStack stack,
            MultiUsePotionItem multi,
            Object tank,
            @Nullable Object currentFluid,
            boolean tankEmpty,
            @Nullable ResourceLocation existingFluidId,
            int count,
            int capacity
    ) throws Exception {
        if (PotionStackAdapter.isEmptyPotion(stack) || multi.getSipsLeft(stack) <= 0) {
            return EventResult.pass();
        }

        PotionContents incomingContents = stack.get(DataComponents.POTION_CONTENTS);
        if (incomingContents == null || CreatePotionHelper.extractEffects(incomingContents).isEmpty()) {
            return EventResult.interruptFalse();
        }

        if (!tankEmpty) {
            if (!SOFT_FLUID_POTION_ID.equals(existingFluidId)) {
                return EventResult.interruptFalse();
            }
            PotionContents existingContents = currentFluid instanceof DataComponentHolder holder
                    ? holder.get(DataComponents.POTION_CONTENTS)
                    : null;
            if (!CreatePotionHelper.effectsMatch(existingContents, incomingContents)) {
                return EventResult.interruptFalse();
            }
            if (capacity > 0 && count >= capacity) {
                return EventResult.interruptFalse();
            }
        }

        if (level.isClientSide) {
            return EventResult.interruptTrue();
        }

        Component displayName = CreatePotionHelper.getPotionDisplayName(stack, incomingContents);
        Object sfStack = createPotionSoftFluidStack(level, 1, incomingContents, displayName);
        if (sfStack == null) {
            return EventResult.pass();
        }

        int added = tryAddOneToTank(tank, sfStack, count);
        if (added <= 0) {
            return EventResult.interruptFalse();
        }

        if (!player.getAbilities().instabuild) {
            ItemStack updated = CreatePotionHelper.applyDrainFromBottle(stack);
            if (!updated.isEmpty()) {
                player.setItemInHand(hand, updated);
            }
        }
        level.playSound(null, pos, SoundEvents.BOTTLE_EMPTY, SoundSource.BLOCKS, 1.0F, 1.0F);
        be.setChanged();
        level.sendBlockUpdated(pos, state, state, Block.UPDATE_ALL);
        return EventResult.interruptTrue();
    }

    private static EventResult handlePourFluidIntoJar(
            Level level,
            BlockPos pos,
            BlockState state,
            BlockEntity be,
            Player player,
            InteractionHand hand,
            ItemStack stack,
            MultiUseFluidBottleItem fluidBottle,
            Object tank,
            boolean tankEmpty,
            @Nullable ResourceLocation existingFluidId,
            int count,
            int capacity
    ) throws Exception {
        int sips = fluidBottle.getSipsLeft(stack);
        if (sips <= 0) {
            return EventResult.interruptFalse();
        }

        MultiUseFluidBottleItem.FluidKind kind = fluidBottle.getFluidKind();
        ResourceLocation targetFluidId = getSoftFluidId(kind);

        if (!tankEmpty) {
            if (!targetFluidId.equals(existingFluidId)) {
                return EventResult.interruptFalse();
            }
            if (capacity > 0 && count >= capacity) {
                return EventResult.interruptFalse();
            }
        }

        Object sfStack = createFluidSoftFluidStack(level, kind, 1);
        if (sfStack == null) {
            return EventResult.pass();
        }

        Boolean canAccept = canTankAcceptFluid(tank, sfStack);
        if (Boolean.FALSE.equals(canAccept)) {
            // If the installed Supplementaries jar refuses this fluid (e.g., lava), pass cleanly without consuming
            return EventResult.pass();
        }

        if (level.isClientSide) {
            return EventResult.interruptTrue();
        }

        int added = tryAddOneToTank(tank, sfStack, count);
        if (added <= 0) {
            return kind == MultiUseFluidBottleItem.FluidKind.LAVA
                    ? EventResult.pass()
                    : EventResult.interruptFalse();
        }

        fluidBottle.consumeOneSip(player, hand, stack);
        level.playSound(
                null,
                pos,
                kind == MultiUseFluidBottleItem.FluidKind.LAVA ? SoundEvents.BUCKET_EMPTY_LAVA : SoundEvents.BOTTLE_EMPTY,
                SoundSource.BLOCKS,
                1.0F,
                1.0F
        );
        be.setChanged();
        level.sendBlockUpdated(pos, state, state, Block.UPDATE_ALL);
        return EventResult.interruptTrue();
    }

    private static EventResult handleScoopFluidFromJar(
            Level level,
            BlockPos pos,
            BlockState state,
            BlockEntity be,
            Player player,
            InteractionHand hand,
            ItemStack stack,
            MultiUseFluidBottleItem.FluidKind jarKind,
            Object tank,
            Object currentFluid,
            int count
    ) throws Exception {
        if (PotionStackAdapter.isEmptyMultiUseBottle(stack)) {
            // getFilledBottleFor returns null for small/medium flasks on LAVA
            Item filledItem = MultiUseFluidBottleItem.getFilledBottleFor(stack.getItem(), jarKind);
            if (!(filledItem instanceof MultiUseFluidBottleItem targetBottle)) {
                return EventResult.pass();
            }
            if (level.isClientSide) {
                return EventResult.interruptTrue();
            }
            if (!tryRemoveOneFromTank(tank, currentFluid, count)) {
                return EventResult.pass();
            }
            ItemStack filled = MultiUseFluidBottleItem.createFilledStack(stack, targetBottle, 1);
            applyScoopedStack(player, hand, stack, filled);
            level.playSound(
                    null,
                    pos,
                    jarKind == MultiUseFluidBottleItem.FluidKind.LAVA ? SoundEvents.BUCKET_FILL_LAVA : SoundEvents.BOTTLE_FILL,
                    SoundSource.BLOCKS,
                    1.0F,
                    1.0F
            );
            be.setChanged();
            level.sendBlockUpdated(pos, state, state, Block.UPDATE_ALL);
            return EventResult.interruptTrue();
        }

        if (stack.getItem() instanceof MultiUseFluidBottleItem heldBottle
                && heldBottle.getFluidKind() == jarKind) {
            int sips = heldBottle.getSipsLeft(stack);
            if (sips >= heldBottle.getMaxSips(stack)) {
                return EventResult.pass();
            }
            if (level.isClientSide) {
                return EventResult.interruptTrue();
            }
            if (!tryRemoveOneFromTank(tank, currentFluid, count)) {
                return EventResult.pass();
            }
            heldBottle.setSipsLeft(stack, sips + 1);
            level.playSound(
                    null,
                    pos,
                    jarKind == MultiUseFluidBottleItem.FluidKind.LAVA ? SoundEvents.BUCKET_FILL_LAVA : SoundEvents.BOTTLE_FILL,
                    SoundSource.BLOCKS,
                    1.0F,
                    1.0F
            );
            be.setChanged();
            level.sendBlockUpdated(pos, state, state, Block.UPDATE_ALL);
            return EventResult.interruptTrue();
        }

        return EventResult.pass();
    }

    private static void applyScoopedStack(Player player, InteractionHand hand, ItemStack input, ItemStack filled) {
        if (input.getCount() <= 1 && !player.getAbilities().instabuild) {
            player.setItemInHand(hand, filled);
        } else {
            if (!player.getAbilities().instabuild) {
                input.consume(1, player);
            }
            if (!player.getInventory().add(filled)) {
                player.drop(filled, false);
            }
        }
    }

    public static @Nullable Object createPotionFluidOffer(
            ServerLevel level,
            int amount,
            PotionContents contents,
            @Nullable Component displayName
    ) {
        ensureInitialized();
        if (!available || amount <= 0) return null;
        try {
            Object sfStack = createPotionSoftFluidStack(level, amount, contents, displayName);
            if (sfStack == null) return null;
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
