package nezerx.aspectalchemy.alchemy;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.DyeItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.AABB;
import nezerx.aspectalchemy.AspectAlchemyMod;
import nezerx.aspectalchemy.block.SpilledPotionBlock;
import nezerx.aspectalchemy.block.entity.SpilledPotionBlockEntity;
import nezerx.aspectalchemy.client.ClientCauldronCache;
import nezerx.aspectalchemy.config.AlchemyConfig;
import nezerx.aspectalchemy.alchemy.BattleOilHelper;
import nezerx.aspectalchemy.alchemy.BottleEnchantmentHelper;
import nezerx.aspectalchemy.data.AspectAlchemyData;
import nezerx.aspectalchemy.data.CauldronWorldSavedData;
import nezerx.aspectalchemy.data.DiscoverySavedData;
import nezerx.aspectalchemy.data.GuideAdvancements;
import nezerx.aspectalchemy.init.ModBlocks;
import nezerx.aspectalchemy.init.ModItems;
import nezerx.aspectalchemy.item.MultiUsePotionItem;
import nezerx.aspectalchemy.item.PotionStackAdapter;
import nezerx.aspectalchemy.network.AspectAlchemyNetworking;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

public final class CauldronManager {
    private static final Component MSG_NOT_BOILING = Component.translatable("block.aspectalchemy.cauldron.not_boiling");
    private static final Component MSG_EMPTY = Component.translatable("block.aspectalchemy.cauldron.empty");
    private static final Component MSG_FULL = Component.translatable("block.aspectalchemy.cauldron.full");
    private static final Component MSG_HAS_DYE = Component.translatable("block.aspectalchemy.cauldron.has_dye");
    private static final Component MSG_HAS_INGREDIENTS = Component.translatable("block.aspectalchemy.cauldron.has_ingredients");
    private static final Component MSG_POTION_MISMATCH = Component.translatable("block.aspectalchemy.cauldron.potion_mismatch");
    private static final Component MSG_BOTTLE_FULL = Component.translatable("block.aspectalchemy.cauldron.bottle_full");
    private static final Component MSG_ARMOR_TOO_WEAK = Component.translatable("block.aspectalchemy.cauldron.armor_too_weak");
    private static final Component MSG_NEEDS_FULL_FOR_INFUSION = Component.translatable("block.aspectalchemy.cauldron.needs_full_for_infusion");

    private CauldronManager() {}

    private static final ResourceLocation CREATE_BLAZE_BURNER = new ResourceLocation("create", "blaze_burner");
    private static final ResourceLocation CREATE_LIT_BLAZE_BURNER = new ResourceLocation("create", "lit_blaze_burner");
    private static final ResourceLocation SUPPLEMENTARIES_SOAP = new ResourceLocation("supplementaries", "soap");
    private static final ResourceLocation SUPPLEMENTARIES_SOAP_WASH_SOUND = new ResourceLocation("supplementaries", "item.soap.wash");

    private record PendingSpill(
            BlockPos pos,
            int initialLevel,
            int spreadDepth,
            int color,
            List<MobEffectInstance> effects,
            boolean dyeSpill
    ) {}
    private record PendingSourceDrop(BlockPos pos, boolean lava) {}
    private static final Map<ServerLevel, List<PendingSpill>> PENDING_SPILLS = new WeakHashMap<>();
    private static final Map<ServerLevel, List<PendingSourceDrop>> PENDING_SOURCE_DROPS = new WeakHashMap<>();

    public static void spawnColoredParticles(
            ServerLevel level,
            double x,
            double y,
            double z,
            int rgb,
            int count,
            double dx,
            double dy,
            double dz
    ) {
        float r = ((rgb >> 16) & 0xFF) / 255.0F;
        float g = ((rgb >> 8) & 0xFF) / 255.0F;
        float b = (rgb & 0xFF) / 255.0F;
        for (int i = 0; i < count; i++) {
            double px = x + (level.random.nextDouble() - 0.5) * 2.0 * dx;
            double py = y + (level.random.nextDouble() - 0.5) * 2.0 * dy;
            double pz = z + (level.random.nextDouble() - 0.5) * 2.0 * dz;
            level.sendParticles(ParticleTypes.ENTITY_EFFECT, px, py, pz, 0, r, g, b, 1.0);
        }
    }

    public static @Nullable InteractionResult tryRightClickDye(
            Level level,
            BlockPos pos,
            BlockState state,
            Player player,
            InteractionHand hand,
            ItemStack stack
    ) {
        if (!state.is(Blocks.WATER_CAULDRON)
                || !(stack.getItem() instanceof DyeItem dyeItem)
                || player.isSpectator()
                || !level.mayInteract(player, pos)
                || !AlchemyConfig.isCauldronDyeingEnabled()) {
            return null;
        }

        if (level.isClientSide) {
            CauldronVisualState visual = ClientCauldronCache.get(level.dimension().location(), pos);
            if (visual != null && (visual.ingredientCount() > 0 || visual.hasBrewedEffects())) {
                return InteractionResult.FAIL;
            }
            return InteractionResult.sidedSuccess(true);
        }

        if (!(level instanceof ServerLevel serverLevel)) {
            return null;
        }
        CauldronWorldSavedData data = CauldronWorldSavedData.get(serverLevel);
        CauldronState cauldron = data.getValid(serverLevel, pos);
        if (cauldron != null && (cauldron.getIngredientCount() > 0
                || cauldron.hasPumpedPotion()
                || !cauldron.getActiveEffects().isEmpty())) {
            player.displayClientMessage(MSG_HAS_INGREDIENTS, true);
            return InteractionResult.FAIL;
        }
        CauldronState active = cauldron != null ? cauldron : data.getOrCreate(serverLevel, pos);
        if (tryLoadDye(serverLevel, pos, data, active, dyeItem.getDyeColor())) {
            consumeItem(stack, 1, player);
            return InteractionResult.sidedSuccess(false);
        }
        return InteractionResult.FAIL;
    }

    public static int getHeatMultiplier(BlockState below) {
        if (below.is(Blocks.LAVA) || below.is(Blocks.LAVA_CAULDRON)) {
            return 3;
        }
        if (below.is(Blocks.SOUL_CAMPFIRE)) {
            return below.getOptionalValue(CampfireBlock.LIT).orElse(false) ? 2 : 0;
        }
        if (below.is(Blocks.SOUL_FIRE)) {
            return 2;
        }
        if (below.is(Blocks.CAMPFIRE)) {
            return below.getOptionalValue(CampfireBlock.LIT).orElse(false) ? 1 : 0;
        }
        if (below.is(Blocks.FIRE) || below.is(Blocks.MAGMA_BLOCK)) {
            return 1;
        }
        return isActiveBlazeBurner(below) ? 1 : 0;
    }

    public static int getHeatMultiplier(Level level, BlockPos pos) {
        int belowHeat = getHeatMultiplier(level.getBlockState(pos.below()));
        int realmHeat = level.dimensionType().ultraWarm() ? 1 : 0;
        return Math.max(belowHeat, realmHeat);
    }

    public static boolean hasHeatSourceBelow(Level level, BlockPos pos) {
        return getHeatMultiplier(level, pos) > 0;
    }

    private static boolean isActiveBlazeBurner(BlockState state) {
        ResourceLocation id = BuiltInRegistries.BLOCK.getKey(state.getBlock());
        if (CREATE_LIT_BLAZE_BURNER.equals(id)) {
            return true;
        }
        if (!CREATE_BLAZE_BURNER.equals(id)) {
            return false;
        }
        for (Property<?> property : state.getProperties()) {
            if ("blaze".equals(property.getName())) {
                String serialized = getPropertyValueName(state, property).toUpperCase(Locale.ROOT);
                String str = state.getValue(property).toString().toUpperCase(Locale.ROOT);
                return isHeatedBlazeState(serialized) || isHeatedBlazeState(str);
            }
        }
        return false;
    }

    private static <T extends Comparable<T>> String getPropertyValueName(BlockState state, Property<T> property) {
        return property.getName(state.getValue(property));
    }

    private static boolean isHeatedBlazeState(String value) {
        return "KINDLED".equals(value) || "FADING".equals(value) || "SEETHING".equals(value);
    }

    public static boolean isEntityInsideContent(BlockState state, BlockPos pos, Entity entity) {
        if (!state.is(Blocks.WATER_CAULDRON)) return false;
        int fillLevel = state.getValue(LayeredCauldronBlock.LEVEL);
        double contentHeight = (6.0 + fillLevel * 3.0) / 16.0;
        return entity.getY() < pos.getY() + contentHeight && entity.getBoundingBox().maxY > pos.getY() + 0.25;
    }

    public static @Nullable InteractionResult onUse(
            BlockState state,
            Level level,
            BlockPos pos,
            Player player,
            InteractionHand hand
    ) {
        if (!state.is(Blocks.WATER_CAULDRON)) return null;

        ItemStack stack = player.getItemInHand(hand);
        if (level.isClientSide) {
            return handleClientUse(stack, state, level, pos, player, hand);
        }
        if (!(level instanceof ServerLevel serverLevel)) {
            return null;
        }
        return handleServerUse(stack, state, serverLevel, pos, player, hand);
    }

    private static @Nullable InteractionResult handleClientUse(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand) {
        CauldronVisualState visual = ClientCauldronCache.get(level.dimension().location(), pos);
        Item item = stack.getItem();

        if (item instanceof MultiUsePotionItem) {
            if (visual == null) return null;
            return visual.hasBrewedEffects()
                    ? InteractionResult.sidedSuccess(true)
                    : InteractionResult.SUCCESS;
        }

        Item bottleResult = getBottleResult(item);
        if (bottleResult != null) {
            if (item == Items.GLASS_BOTTLE && visual == null) {
                return null;
            }
            if (visual == null || !visual.hasBrewedEffects()) {
                return InteractionResult.SUCCESS;
            }
            return InteractionResult.sidedSuccess(true);
        }

        if (AspectAlchemyData.hasAspects(item)) {
            boolean heated = hasHeatSourceBelow(level, pos);
            if (visual == null) {
                return heated ? InteractionResult.sidedSuccess(true) : null;
            }
            if (visual.hasLoadedDye() || !heated || visual.ingredientCount() >= AlchemyConstants.MAX_INGREDIENTS) {
                return InteractionResult.SUCCESS;
            }
            return InteractionResult.sidedSuccess(true);
        }

        if (item == Items.ARROW) {
            if (visual == null) return null;
            return visual.hasBrewedEffects()
                    ? InteractionResult.sidedSuccess(true)
                    : InteractionResult.SUCCESS;
        }

        if (item instanceof DyeItem) {
            InteractionResult dyeRes = tryRightClickDye(level, pos, state, player, hand, stack);
            return dyeRes == null || dyeRes == InteractionResult.PASS ? null : dyeRes;
        }

        if (AlchemyConfig.get().enableArmorInfusion
                && PotionStackAdapter.isInfusibleArmor(stack)
                && visual != null
                && !visual.hasLoadedDye()
                && visual.hasBrewedEffects()) {
            return state.getValue(LayeredCauldronBlock.LEVEL) == 3
                    ? InteractionResult.sidedSuccess(true)
                    : InteractionResult.SUCCESS;
        }

        if (visual != null && visual.hasLoadedDye()
                && (PotionStackAdapter.isDyeableArmor(stack) || AspectAlchemyMod.DYEABLE_ITEMS.contains(item))) {
            return InteractionResult.sidedSuccess(true);
        }

        if (SUPPLEMENTARIES_SOAP.equals(BuiltInRegistries.ITEM.getKey(item))) {
            if (visual != null && (visual.hasLoadedDye() || visual.hasBrewedEffects() || visual.ingredientCount() > 0)) {
                return InteractionResult.sidedSuccess(true);
            }
            return null;
        }

        return null;
    }

    private static @Nullable InteractionResult handleServerUse(
            ItemStack stack,
            BlockState state,
            ServerLevel level,
            BlockPos pos,
            Player player,
            InteractionHand hand
    ) {
        CauldronWorldSavedData data = CauldronWorldSavedData.get(level);
        CauldronState cauldron = data.getValid(level, pos);
        Item item = stack.getItem();
        int currentLevel = state.getValue(LayeredCauldronBlock.LEVEL);

        // 0. Cold water cooling when adding water via bucket or water bottle
        if (stack.is(Items.WATER_BUCKET)) {
            if (cauldron != null) {
                if (cauldron.isBrewCompleted() || cauldron.hasPumpedPotion() || cauldron.hasLoadedDye()) {
                    return InteractionResult.SUCCESS;
                }
                if (currentLevel < 3) {
                    cauldron.coolHeat(3 - currentLevel);
                    data.markUpdated(level, pos);
                }
            }
            return null;
        }
        if (stack.is(Items.POTION) && PotionStackAdapter.isWaterBottle(stack)) {
            if (cauldron != null && currentLevel < 3 && !cauldron.isBrewCompleted() && !cauldron.hasPumpedPotion() && !cauldron.hasLoadedDye()) {
                cauldron.coolHeat(1);
                data.markUpdated(level, pos);
            }
            return null;
        }

        if (SUPPLEMENTARIES_SOAP.equals(BuiltInRegistries.ITEM.getKey(item))) {
            if (cauldron != null && (cauldron.hasLoadedDye()
                    || cauldron.isBrewCompleted()
                    || cauldron.hasPumpedPotion()
                    || cauldron.getIngredientCount() > 0)) {
                cauldron.clearAll();
                data.remove(level, pos);
                consumeItem(stack, 1, player);
                SoundEvent washSound = BuiltInRegistries.SOUND_EVENT.getOptional(SUPPLEMENTARIES_SOAP_WASH_SOUND)
                        .orElse(SoundEvents.GENERIC_SPLASH);
                level.playSound(null, pos, washSound, SoundSource.BLOCKS, 1.0f, 1.0f);
                double surfaceY = pos.getY() + (6.0 + currentLevel * 3.0) / 16.0;
                level.sendParticles(ParticleTypes.BUBBLE_POP, pos.getX() + 0.5, surfaceY, pos.getZ() + 0.5, 10, 0.25, 0.08, 0.25, 0.03);
                return InteractionResult.sidedSuccess(false);
            }
            return null;
        }

        // 1. Multi-use bottles
        if (item instanceof MultiUsePotionItem multiItem) {
            if (cauldron == null) return null;
            if (cauldron.getActiveEffects().isEmpty()) {
                player.displayClientMessage(MSG_EMPTY, true);
                return InteractionResult.SUCCESS;
            }

            if (PotionStackAdapter.isEmptyPotion(stack)) {
                ItemStack result = createPotionStack(cauldron, item, player);
                BottleEnchantmentHelper.copyPreservedNbt(stack, result);
                multiItem.setSipsLeft(result, 1);
                consumeItem(stack, 1, player);
                giveItem(player, hand, result);
                lowerCauldronLevel(level, pos, data);
                return InteractionResult.sidedSuccess(false);
            } else {
                if (!PotionStackAdapter.isPotionMatching(stack, cauldron.getActiveEffects())) {
                    player.displayClientMessage(MSG_POTION_MISMATCH, true);
                    return InteractionResult.SUCCESS;
                }
                if (multiItem.getSipsLeft(stack) >= multiItem.getMaxSips(stack)) {
                    player.displayClientMessage(MSG_BOTTLE_FULL, true);
                    return InteractionResult.SUCCESS;
                }
                multiItem.setSipsLeft(stack, multiItem.getSipsLeft(stack) + 1);
                lowerCauldronLevel(level, pos, data);
                return InteractionResult.sidedSuccess(false);
            }
        }

        // 2. Vanilla & single-fill glass bottles
        Item resultItem = getBottleResult(item);
        if (resultItem != null) {
            if (item == Items.GLASS_BOTTLE && cauldron == null) {
                return null;
            }
            if (cauldron == null || cauldron.getActiveEffects().isEmpty()) {
                player.displayClientMessage(MSG_EMPTY, true);
                return InteractionResult.SUCCESS;
            }
            ItemStack potion = createPotionStack(cauldron, resultItem, player);
            BottleEnchantmentHelper.copyPreservedNbt(stack, potion);
            if (potion.getItem() instanceof MultiUsePotionItem multiPotion) {
                multiPotion.setSipsLeft(potion, 1);
            }
            consumeItem(stack, 1, player);
            giveItem(player, hand, potion);
            lowerCauldronLevel(level, pos, data);
            return InteractionResult.sidedSuccess(false);
        }

        // 3. Ingredients with aspects
        if (AspectAlchemyData.hasAspects(item)) {
            if (!hasHeatSourceBelow(level, pos)) {
                if (cauldron == null) {
                    return null;
                }
                player.displayClientMessage(MSG_NOT_BOILING, true);
                return InteractionResult.SUCCESS;
            }
            if (cauldron == null) {
                cauldron = data.getOrCreate(level, pos);
            }
            if (cauldron.hasLoadedDye()) {
                player.displayClientMessage(MSG_HAS_DYE, true);
                return InteractionResult.SUCCESS;
            }
            if (!cauldron.canAddIngredient()) {
                player.displayClientMessage(MSG_FULL, true);
                return InteractionResult.SUCCESS;
            }
            if (cauldron.addIngredient(stack)) {
                data.markUpdated(level, pos);
                ItemStack remainder = getIngredientReturnContainer(stack);
                if (!remainder.isEmpty()) {
                    ItemStack result = ItemUtils.createFilledResult(stack, player, remainder);
                    player.setItemInHand(hand, result);
                } else {
                    consumeItem(stack, 1, player);
                }
                level.playSound(null, pos, SoundEvents.GENERIC_SPLASH, SoundSource.BLOCKS, 0.5f, 1.0f);
            }
            return InteractionResult.sidedSuccess(false);
        }

        // 4. Tipped arrows
        if (item == Items.ARROW) {
            if (cauldron == null) return null;
            if (cauldron.getActiveEffects().isEmpty()) {
                player.displayClientMessage(MSG_EMPTY, true);
                return InteractionResult.SUCCESS;
            }
            int tippedCount = cauldron.tipArrows(stack.getCount());
            if (tippedCount > 0) {
                ItemStack tippedArrows = createTippedArrowStack(cauldron, tippedCount, player);
                consumeItem(stack, tippedCount, player);
                giveItem(player, hand, tippedArrows);
                if (cauldron.consumePendingLevelDecrease()) {
                    lowerCauldronLevel(level, pos, data);
                } else {
                    data.markUpdated(level, pos);
                }
                level.playSound(null, pos, SoundEvents.GENERIC_SPLASH, SoundSource.BLOCKS, 0.4f, 1.2f);
            }
            return InteractionResult.sidedSuccess(false);
        }

        // 4b. Battle oil coating (#aspectalchemy:coatable_weapons) on completed brewed cauldron
        if (BattleOilHelper.isCoatable(stack)
                && cauldron != null
                && !cauldron.hasLoadedDye()
                && !cauldron.getActiveEffects().isEmpty()) {
            AlchemyEngine.BrewResult brew = cauldron.getBrewResult();
            List<MobEffectInstance> bottleEffects = brew.getBottleEffects();
            if (!bottleEffects.isEmpty() && BattleOilHelper.applyOilSip(stack, bottleEffects, brew.waterColor(), 1.0F)) {
                unlockBrewDiscoveries(player, cauldron, bottleEffects);
                lowerCauldronLevel(level, pos, data);
                level.playSound(null, pos, SoundEvents.GENERIC_SPLASH, SoundSource.BLOCKS, 0.55F, 1.15F);
                spawnColoredParticles(level, pos.getX() + 0.5, pos.getY() + 0.85, pos.getZ() + 0.5, brew.waterColor(), 8, 0.25, 0.08, 0.25);
                return InteractionResult.sidedSuccess(false);
            }
            return InteractionResult.SUCCESS;
        }

        // 5. Loading dyes (delegates to shared early-phase helper)
        if (item instanceof DyeItem) {
            InteractionResult dyeRes = tryRightClickDye(level, pos, state, player, hand, stack);
            return dyeRes == null || dyeRes == InteractionResult.PASS ? null : dyeRes;
        }

        // 6. Leather & animal armor potion infusion (-1 amplifier, requires full cauldron and consumes all 3 levels)
        if (AlchemyConfig.get().enableArmorInfusion
                && PotionStackAdapter.isInfusibleArmor(stack)
                && cauldron != null
                && !cauldron.hasLoadedDye()
                && !cauldron.getActiveEffects().isEmpty()) {
            if (currentLevel < 3) {
                player.displayClientMessage(MSG_NEEDS_FULL_FOR_INFUSION, true);
                level.playSound(null, pos, SoundEvents.DISPENSER_FAIL, SoundSource.BLOCKS, 0.5f, 1.0f);
                return InteractionResult.SUCCESS;
            }
            List<MobEffectInstance> infused = AlchemyEngine.computeArmorInfusionEffects(cauldron.getActiveEffects());
            if (infused.isEmpty()) {
                player.displayClientMessage(MSG_ARMOR_TOO_WEAK, true);
                return InteractionResult.SUCCESS;
            }
            int cauldronColor = cauldron.getWaterColor();
            if (!PotionStackAdapter.hasMatchingInfusion(stack, infused, cauldronColor)) {
                ItemStack infusedArmor = PotionStackAdapter.infuseArmor(stack, infused, cauldronColor);
                unlockBrewDiscoveries(player, cauldron, cauldron.getActiveEffects());
                consumeItem(stack, 1, player);
                giveItem(player, hand, infusedArmor);
                emptyCauldron(level, pos, data);
                level.playSound(null, pos, SoundEvents.BREWING_STAND_BREW, SoundSource.BLOCKS, 0.8f, 1.0f);
                return InteractionResult.sidedSuccess(false);
            }
            return InteractionResult.SUCCESS;
        }

        // 7. Dyeing dyeable armor (leather/horse armor)
        if (cauldron != null && cauldron.hasLoadedDye() && PotionStackAdapter.isDyeableArmor(stack)) {
            int cauldronColor = cauldron.getWaterColor();
            Integer existingColor = PotionStackAdapter.getDyedArmorColor(stack);
            if (existingColor == null || existingColor != (cauldronColor & 0x00FFFFFF)) {
                ItemStack dyedStack = PotionStackAdapter.applyArmorDye(stack, cauldronColor);
                consumeItem(stack, 1, player);
                giveItem(player, hand, dyedStack);
                lowerCauldronLevel(level, pos, data);
                level.playSound(null, pos, SoundEvents.DYE_USE, SoundSource.BLOCKS, 1.0f, 1.0f);
                return InteractionResult.sidedSuccess(false);
            }
            return InteractionResult.SUCCESS;
        }

        // 8. Dyeing wool/terracotta/carpet/banner/candle/shulker
        if (cauldron != null && cauldron.hasLoadedDye() && AspectAlchemyMod.DYEABLE_ITEMS.contains(item)) {
            DyeColor color = cauldron.getLoadedDyeColor();
            Item dyedItem = color != null ? getDyedItem(item, color) : Items.AIR;
            if (dyedItem != Items.AIR && dyedItem != item) {
                int toDye = Math.min(stack.getCount(), getMaxDyeCount(item));
                ItemStack dyedStack = PotionStackAdapter.createDyedBlockStack(stack, dyedItem, toDye);
                consumeItem(stack, toDye, player);
                giveItem(player, hand, dyedStack);
                lowerCauldronLevel(level, pos, data);
                level.playSound(null, pos, SoundEvents.DYE_USE, SoundSource.BLOCKS, 1.0f, 1.0f);
                return InteractionResult.sidedSuccess(false);
            }
        }

        return null;
    }

    public static boolean shouldCancelVanillaEntityInside(BlockState state, Level level, BlockPos pos, Entity entity) {
        if (level.isClientSide || !(level instanceof ServerLevel serverLevel)) return false;
        if (!state.is(Blocks.WATER_CAULDRON) || state.getValue(LayeredCauldronBlock.LEVEL) != 1) return false;
        if (!entity.isOnFire() || !isEntityInsideContent(state, pos, entity)) return false;

        CauldronState cauldron = CauldronWorldSavedData.get(serverLevel).getValid(serverLevel, pos);
        return cauldron != null && (!cauldron.getActiveEffects().isEmpty()
                || cauldron.hasLoadedDye()
                || cauldron.getIngredientCount() > 0);
    }

    public static void onEntityInside(BlockState state, Level level, BlockPos pos, Entity entity) {
        if (!state.is(Blocks.WATER_CAULDRON)) return;

        if (level.isClientSide) {
            if (entity instanceof ItemEntity && (ClientCauldronCache.get(level.dimension().location(), pos) != null || hasHeatSourceBelow(level, pos))) {
                entity.setDeltaMovement(entity.getDeltaMovement().multiply(0.5, 0.8, 0.5));
            }
            return;
        }

        if (!(level instanceof ServerLevel serverLevel)) return;
        BlockState currentState = serverLevel.getBlockState(pos);
        if (!currentState.is(Blocks.WATER_CAULDRON)) return;

        CauldronWorldSavedData data = CauldronWorldSavedData.get(serverLevel);
        CauldronState cauldron = data.getValid(serverLevel, pos);

        if (entity instanceof ItemEntity itemEntity) {
            ItemStack itemStack = itemEntity.getItem();
            if (cauldron == null) {
                if (!itemStack.isEmpty()) {
                    if (AlchemyConfig.isCauldronDyeingEnabled() && itemStack.getItem() instanceof DyeItem dyeItem) {
                        CauldronState created = data.getOrCreate(serverLevel, pos);
                        tryLoadThrownDye(serverLevel, pos, data, created, itemEntity, itemStack, dyeItem.getDyeColor());
                        return;
                    }
                    if (AspectAlchemyData.hasAspects(itemStack.getItem()) && hasHeatSourceBelow(serverLevel, pos)) {
                        data.getOrCreate(serverLevel, pos);
                        data.markUpdated(serverLevel, pos);
                        itemEntity.setDeltaMovement(itemEntity.getDeltaMovement().multiply(0.5, 0.8, 0.5));
                    }
                }
                return;
            }
            if (!itemStack.isEmpty()
                    && AlchemyConfig.isCauldronDyeingEnabled()
                    && itemStack.getItem() instanceof DyeItem dyeItem) {
                tryLoadThrownDye(serverLevel, pos, data, cauldron, itemEntity, itemStack, dyeItem.getDyeColor());
            }
            itemEntity.setDeltaMovement(itemEntity.getDeltaMovement().multiply(0.5, 0.8, 0.5));
            return;
        }

        if (!(entity instanceof LivingEntity living) || !isEntityInsideContent(currentState, pos, living)) {
            return;
        }

        AlchemyConfig config = AlchemyConfig.get();
        List<MobEffectInstance> activeEffects = cauldron != null ? cauldron.getActiveEffects() : List.of();
        if (activeEffects.isEmpty()) {
            boolean isHeated = hasHeatSourceBelow(serverLevel, pos);
            if (isHeated && config.boilDamage > 0.0F && living.tickCount % config.instantEffectCooldown == 0) {
                living.hurt(serverLevel.damageSources().hotFloor(), config.boilDamage);
            }
            return;
        }

        boolean isPlayer = living instanceof Player;
        boolean instantReady = living.tickCount % config.instantEffectCooldown == 0;
        boolean regularReady = living.tickCount % 20 == 0;
        if (!instantReady && !regularReady) {
            return;
        }

        boolean rolledRegularDrain = false;
        for (MobEffectInstance effect : activeEffects) {
            if (!serverLevel.getBlockState(pos).is(Blocks.WATER_CAULDRON)) {
                break;
            }
            if (effect.getEffect().isInstantenous()) {
                if (!instantReady) continue;
                effect.getEffect().applyInstantenousEffect(null, null, living, effect.getAmplifier(), 1.0D);
                if (isPlayer && config.bathInstantDrainChance > 0.0
                        && (config.bathInstantDrainChance >= 1.0 || serverLevel.random.nextDouble() < config.bathInstantDrainChance)) {
                    if (!lowerCauldronLevel(serverLevel, pos, data)) {
                        break;
                    }
                }
            } else if (regularReady) {
                if (living instanceof Player player) {
                    MobEffectInstance existing = player.getEffect(effect.getEffect());
                    int baseDuration = (existing != null && existing.getAmplifier() <= effect.getAmplifier())
                            ? existing.getDuration() : 0;
                    int stackedDuration = Math.min(config.maxBathEffectDurationTicks, baseDuration + 300);
                    player.addEffect(new MobEffectInstance(
                            effect.getEffect(),
                            stackedDuration,
                            effect.getAmplifier(),
                            false, false, true
                    ));
                    if (!rolledRegularDrain) {
                        rolledRegularDrain = true;
                        if (config.bathRegularDrainChance > 0.0
                                && (config.bathRegularDrainChance >= 1.0 || serverLevel.random.nextDouble() < config.bathRegularDrainChance)) {
                            if (!lowerCauldronLevel(serverLevel, pos, data)) {
                                break;
                            }
                        }
                    }
                } else {
                    living.addEffect(new MobEffectInstance(
                            effect.getEffect(),
                            80,
                            effect.getAmplifier(),
                            false, true, true
                    ));
                }
            }
        }
    }

    public static void tickServerLevel(ServerLevel level) {
        flushPendingSpills(level);
        flushPendingSourceDrops(level);
        if (level.getGameTime() % AlchemyConstants.HEAT_CHECK_INTERVAL != 0) return;

        CauldronWorldSavedData data = CauldronWorldSavedData.get(level);
        for (Map.Entry<BlockPos, CauldronState> entry : data.copyLoadedEntries(level)) {
            BlockPos pos = entry.getKey();
            CauldronState cauldron = entry.getValue();

            BlockState blockState = level.getBlockState(pos);
            if (!blockState.is(Blocks.WATER_CAULDRON)) {
                // Cauldron is currently moving via piston (Blocks.MOVING_PISTON); preserve state until it lands.
                continue;
            }
            int heatMultiplier = getHeatMultiplier(level, pos);
            boolean hasHeat = heatMultiplier > 0;
            int cauldronLevel = blockState.getValue(LayeredCauldronBlock.LEVEL);
            boolean wasCompleted = cauldron.isBrewCompleted();
            CauldronState.HeatUpdate heatUpdate = cauldron.tickHeat(heatMultiplier, cauldronLevel);
            if (!wasCompleted && cauldron.isBrewCompleted() && !cauldron.getActiveEffects().isEmpty()) {
                for (ServerPlayer nearby : level.getEntitiesOfClass(ServerPlayer.class, new AABB(pos).inflate(12.0))) {
                    GuideAdvancements.grantBrewedPotion(nearby);
                }
            }
            if (!hasHeat
                    && cauldron.getIngredientCount() == 0
                    && !cauldron.hasLoadedDye()
                    && !cauldron.hasPumpedPotion()
                    && cauldron.getHeatTicks() == 0) {
                data.remove(level, pos);
                continue;
            }
            if (heatUpdate.boilingChanged()) {
                data.markUpdated(level, pos);
            } else if (heatUpdate.dirty()) {
                data.setDirty();
                data.syncIfVisualChanged(level, pos);
            }

            processCauldronItems(level, pos, data, cauldron, hasHeat);
        }
    }

    private static void processCauldronItems(
            ServerLevel level,
            BlockPos pos,
            CauldronWorldSavedData data,
            CauldronState cauldron,
            boolean hasHeat
    ) {
        boolean canProcessItems = (hasHeat && cauldron.canAddIngredient() && !cauldron.hasLoadedDye())
                || (AlchemyConfig.isCauldronDyeingEnabled() && cauldron.getIngredientCount() == 0)
                || cauldron.hasLoadedDye()
                || cauldron.canTipArrows()
                || (AlchemyConfig.get().enableArmorInfusion && !cauldron.getActiveEffects().isEmpty());
        if (!canProcessItems) return;

        AABB box = new AABB(
                pos.getX() + 0.2, pos.getY() + 0.3, pos.getZ() + 0.2,
                pos.getX() + 0.8, pos.getY() + 0.9, pos.getZ() + 0.8
        );
        List<ItemEntity> items = level.getEntitiesOfClass(ItemEntity.class, box, e -> !e.getItem().isEmpty());
        if (items.isEmpty()) return;

        for (ItemEntity itemEntity : items) {
            ItemStack stack = itemEntity.getItem();

            // Ingredients
            if (AspectAlchemyData.hasAspects(stack.getItem())) {
                if (!hasHeat || !cauldron.canAddIngredient() || cauldron.hasLoadedDye()) continue;
                if (cauldron.addIngredient(stack)) {
                    data.markUpdated(level, pos);
                    ItemStack remainder = getIngredientReturnContainer(stack);
                    stack.shrink(1);
                    if (stack.isEmpty()) itemEntity.discard();
                    else itemEntity.setItem(stack);
                    if (!remainder.isEmpty()) {
                        ItemEntity dropped = new ItemEntity(
                                level,
                                pos.getX() + 0.5,
                                pos.getY() + 1.0,
                                pos.getZ() + 0.5,
                                remainder
                        );
                        dropped.setDeltaMovement(0, 0.15, 0);
                        level.addFreshEntity(dropped);
                    }
                    level.playSound(null, pos, SoundEvents.GENERIC_SPLASH, SoundSource.BLOCKS, 0.5f, 1.0f);
                }
                continue;
            }

            // Dyes
            if (AlchemyConfig.isCauldronDyeingEnabled()
                    && stack.getItem() instanceof DyeItem dyeItem) {
                tryLoadThrownDye(level, pos, data, cauldron, itemEntity, stack, dyeItem.getDyeColor());
                continue;
            }

            // Leather & animal armor infusion (requires full cauldron and consumes all 3 levels)
            if (AlchemyConfig.get().enableArmorInfusion
                    && !cauldron.hasLoadedDye()
                    && !cauldron.getActiveEffects().isEmpty()
                    && PotionStackAdapter.isInfusibleArmor(stack)) {
                BlockState currentBlockState = level.getBlockState(pos);
                if (!currentBlockState.is(Blocks.WATER_CAULDRON)
                        || currentBlockState.getValue(LayeredCauldronBlock.LEVEL) < 3) {
                    continue;
                }
                List<MobEffectInstance> infused = AlchemyEngine.computeArmorInfusionEffects(cauldron.getActiveEffects());
                int cauldronColor = cauldron.getWaterColor();
                if (!infused.isEmpty() && !PotionStackAdapter.hasMatchingInfusion(stack, infused, cauldronColor)) {
                    ItemStack result = PotionStackAdapter.infuseArmor(stack, infused, cauldronColor);
                    stack.shrink(1);
                    if (stack.isEmpty()) itemEntity.discard();
                    else itemEntity.setItem(stack);
                    spawnOutputItem(level, itemEntity, result);
                    emptyCauldron(level, pos, data);
                    level.playSound(null, pos, SoundEvents.BREWING_STAND_BREW, SoundSource.BLOCKS, 0.8f, 1.0f);
                    break;
                }
                continue;
            }

            // Dyeable armor
            if (cauldron.hasLoadedDye() && PotionStackAdapter.isDyeableArmor(stack)) {
                int cauldronColor = cauldron.getWaterColor();
                Integer existingColor = PotionStackAdapter.getDyedArmorColor(stack);
                if (existingColor == null || existingColor != (cauldronColor & 0x00FFFFFF)) {
                    ItemStack result = PotionStackAdapter.applyArmorDye(stack, cauldronColor);
                    stack.shrink(1);
                    if (stack.isEmpty()) itemEntity.discard();
                    else itemEntity.setItem(stack);
                    spawnOutputItem(level, itemEntity, result);
                    boolean stillWater = lowerCauldronLevel(level, pos, data);
                    level.playSound(null, pos, SoundEvents.DYE_USE, SoundSource.BLOCKS, 0.8f, 1.0f);
                    if (!stillWater) break;
                }
                continue;
            }

            // Dyeable blocks/items
            if (cauldron.hasLoadedDye() && AspectAlchemyMod.DYEABLE_ITEMS.contains(stack.getItem())) {
                DyeColor color = cauldron.getLoadedDyeColor();
                if (color != null) {
                    Item dyedItem = getDyedItem(stack.getItem(), color);
                    if (dyedItem != Items.AIR && dyedItem != stack.getItem()) {
                        int toDye = Math.min(stack.getCount(), getMaxDyeCount(stack.getItem()));
                        ItemStack result = PotionStackAdapter.createDyedBlockStack(stack, dyedItem, toDye);
                        stack.shrink(toDye);
                        if (stack.isEmpty()) itemEntity.discard();
                        else itemEntity.setItem(stack);
                        spawnOutputItem(level, itemEntity, result);
                        boolean stillWater = lowerCauldronLevel(level, pos, data);
                        level.playSound(null, pos, SoundEvents.DYE_USE, SoundSource.BLOCKS, 0.8f, 1.0f);
                        if (!stillWater) break;
                    }
                }
                continue;
            }

            // Tipped arrows
            if (stack.is(Items.ARROW) && cauldron.canTipArrows()) {
                int tipped = cauldron.tipArrows(stack.getCount());
                if (tipped > 0) {
                    ItemStack tippedStack = createTippedArrowStack(cauldron, tipped, null);
                    stack.shrink(tipped);
                    if (stack.isEmpty()) itemEntity.discard();
                    else itemEntity.setItem(stack);
                    spawnOutputItem(level, itemEntity, tippedStack);
                    if (cauldron.consumePendingLevelDecrease()) {
                        boolean stillWater = lowerCauldronLevel(level, pos, data);
                        level.playSound(null, pos, SoundEvents.GENERIC_SPLASH, SoundSource.BLOCKS, 0.5f, 1.2f);
                        if (!stillWater) break;
                    } else {
                        data.markUpdated(level, pos);
                        level.playSound(null, pos, SoundEvents.GENERIC_SPLASH, SoundSource.BLOCKS, 0.5f, 1.2f);
                    }
                }
            }
        }
    }

    private static void spawnOutputItem(ServerLevel level, ItemEntity source, ItemStack result) {
        ItemEntity output = new ItemEntity(level, source.getX(), source.getY(), source.getZ(), result);
        output.setDeltaMovement(0, 0.1, 0);
        level.addFreshEntity(output);
    }

    public static boolean tryFillCauldronFromDispenserWaterBucket(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (state.is(Blocks.CAULDRON)) {
            level.setBlockAndUpdate(pos, Blocks.WATER_CAULDRON.defaultBlockState().setValue(LayeredCauldronBlock.LEVEL, 3));
            level.playSound(null, pos, SoundEvents.BUCKET_EMPTY, SoundSource.BLOCKS, 1.0F, 1.0F);
            level.gameEvent(GameEvent.FLUID_PLACE, pos, GameEvent.Context.of(state));
            return true;
        }
        if (!state.is(Blocks.WATER_CAULDRON)) {
            return false;
        }
        int currentLevel = state.getValue(LayeredCauldronBlock.LEVEL);
        if (currentLevel >= 3) {
            return false;
        }
        CauldronWorldSavedData data = CauldronWorldSavedData.get(level);
        CauldronState cauldron = data.getValid(level, pos);
        if (cauldron != null && (!cauldron.getActiveEffects().isEmpty()
                || cauldron.isBrewCompleted()
                || cauldron.hasPumpedPotion()
                || cauldron.hasLoadedDye())) {
            return false;
        }
        int levelsAdded = 3 - currentLevel;
        level.setBlockAndUpdate(pos, state.setValue(LayeredCauldronBlock.LEVEL, 3));
        if (cauldron != null) {
            cauldron.coolHeat(levelsAdded);
            data.markUpdated(level, pos);
        }
        level.playSound(null, pos, SoundEvents.BUCKET_EMPTY, SoundSource.BLOCKS, 1.0F, 1.0F);
        level.gameEvent(GameEvent.FLUID_PLACE, pos, GameEvent.Context.of(state));
        return true;
    }

    public static boolean canScoopWaterBucketFromDispenser(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (!state.is(Blocks.WATER_CAULDRON) || state.getValue(LayeredCauldronBlock.LEVEL) != 3) {
            return false;
        }
        CauldronState cauldron = CauldronWorldSavedData.get(level).getValid(level, pos);
        return cauldron == null || (cauldron.getActiveEffects().isEmpty()
                && !cauldron.isBrewCompleted()
                && !cauldron.hasPumpedPotion()
                && !cauldron.hasLoadedDye()
                && cauldron.getIngredientCount() == 0);
    }

    public static @Nullable CauldronState getCompletedBrewCauldronForBottle(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (!state.is(Blocks.WATER_CAULDRON)) {
            return null;
        }
        CauldronState cauldron = CauldronWorldSavedData.get(level).getValid(level, pos);
        if (cauldron == null || cauldron.hasLoadedDye()) {
            return null;
        }
        if ((!cauldron.isBrewCompleted() && !cauldron.hasPumpedPotion()) || cauldron.getActiveEffects().isEmpty()) {
            return null;
        }
        return cauldron;
    }

    public static ItemStack getIngredientReturnContainer(ItemStack stack) {
        if (stack.isEmpty()) {
            return ItemStack.EMPTY;
        }
        Item remaining = stack.getItem().getCraftingRemainingItem();
        if (remaining != null) {
            return new ItemStack(remaining);
        }
        if (stack.is(Items.MUSHROOM_STEW)
                || stack.is(Items.RABBIT_STEW)
                || stack.is(Items.BEETROOT_SOUP)
                || stack.is(Items.SUSPICIOUS_STEW)) {
            return new ItemStack(Items.BOWL);
        }
        return ItemStack.EMPTY;
    }

    private static boolean tryLoadDye(
            ServerLevel level,
            BlockPos pos,
            CauldronWorldSavedData data,
            CauldronState cauldron,
            DyeColor dyeColor
    ) {
        if (cauldron.getIngredientCount() > 0
                || cauldron.hasPumpedPotion()
                || !cauldron.getActiveEffects().isEmpty()
                || cauldron.isOnlyDye(dyeColor)) {
            return false;
        }
        if (!cauldron.loadDye(dyeColor)) {
            return false;
        }
        data.markUpdated(level, pos);
        spawnDyeEffects(level, pos, cauldron.getWaterColor());
        return true;
    }

    private static void tryLoadThrownDye(
            ServerLevel level,
            BlockPos pos,
            CauldronWorldSavedData data,
            CauldronState cauldron,
            ItemEntity itemEntity,
            ItemStack stack,
            DyeColor dyeColor
    ) {
        if (!tryLoadDye(level, pos, data, cauldron, dyeColor)) {
            return;
        }
        stack.shrink(1);
        if (stack.isEmpty()) {
            itemEntity.discard();
        } else {
            itemEntity.setItem(stack);
        }
    }

    private static void spawnDyeEffects(ServerLevel level, BlockPos pos, int rgb) {
        BlockState state = level.getBlockState(pos);
        int fillLevel = state.hasProperty(LayeredCauldronBlock.LEVEL) ? state.getValue(LayeredCauldronBlock.LEVEL) : 3;
        double surfaceY = pos.getY() + (6.0 + fillLevel * 3.0) / 16.0;
        level.playSound(null, pos, SoundEvents.DYE_USE, SoundSource.BLOCKS, 0.8F, 1.0F);
        level.playSound(null, pos, SoundEvents.GENERIC_SPLASH, SoundSource.BLOCKS, 0.4F, 1.2F);
        spawnColoredParticles(level, pos.getX() + 0.5, surfaceY, pos.getZ() + 0.5, rgb, 8, 0.25, 0.05, 0.25);
    }

    public static boolean tryDyeCauldronFromDispenser(ServerLevel level, BlockPos pos, DyeColor dyeColor) {
        if (!AlchemyConfig.isCauldronDyeingEnabled()) {
            return false;
        }
        BlockState state = level.getBlockState(pos);
        if (!state.is(Blocks.WATER_CAULDRON)) {
            return false;
        }
        CauldronWorldSavedData data = CauldronWorldSavedData.get(level);
        CauldronState existing = data.getValid(level, pos);
        if (existing != null && (existing.getIngredientCount() > 0
                || existing.hasPumpedPotion()
                || !existing.getActiveEffects().isEmpty()
                || existing.isOnlyDye(dyeColor))) {
            return false;
        }
        CauldronState cauldron = existing != null ? existing : data.getOrCreate(level, pos);
        if (!cauldron.loadDye(dyeColor)) {
            return false;
        }
        data.markUpdated(level, pos);
        spawnDyeEffects(level, pos, cauldron.getWaterColor());
        return true;
    }

    public static boolean tryInsertIngredientFromDispenser(ServerLevel level, BlockPos pos, ItemStack stack) {
        if (stack.isEmpty() || !AspectAlchemyData.hasAspects(stack.getItem())) {
            return false;
        }
        BlockState state = level.getBlockState(pos);
        if (!state.is(Blocks.WATER_CAULDRON) || !hasHeatSourceBelow(level, pos)) {
            return false;
        }
        CauldronWorldSavedData data = CauldronWorldSavedData.get(level);
        CauldronState existing = data.getValid(level, pos);
        if (existing != null && (existing.hasLoadedDye() || !existing.canAddIngredient())) {
            return false;
        }
        CauldronState cauldron = existing != null ? existing : data.getOrCreate(level, pos);
        if (!cauldron.addIngredient(stack)) {
            return false;
        }
        data.markUpdated(level, pos);
        int fillLevel = state.getValue(LayeredCauldronBlock.LEVEL);
        double surfaceY = pos.getY() + (6.0 + fillLevel * 3.0) / 16.0;
        level.playSound(null, pos, SoundEvents.GENERIC_SPLASH, SoundSource.BLOCKS, 0.5F, 1.0F);
        level.sendParticles(ParticleTypes.SPLASH, pos.getX() + 0.5, surfaceY, pos.getZ() + 0.5, 6, 0.2, 0.05, 0.2, 0.02);
        return true;
    }

    public static void queueSourceDrop(ServerLevel level, BlockPos pos, BlockState newState, boolean lava) {
        if (!newState.isAir() && !newState.canBeReplaced()) {
            return;
        }
        PENDING_SOURCE_DROPS
                .computeIfAbsent(level, ignored -> new ArrayList<>())
                .add(new PendingSourceDrop(pos.immutable(), lava));
    }

    private static void flushPendingSourceDrops(ServerLevel level) {
        List<PendingSourceDrop> queue = PENDING_SOURCE_DROPS.remove(level);
        if (queue == null || queue.isEmpty()) {
            return;
        }
        for (PendingSourceDrop drop : queue) {
            BlockPos pos = drop.pos();
            BlockState current = level.getBlockState(pos);
            if (!current.isAir() && !current.canBeReplaced()) {
                continue;
            }
            if (drop.lava()) {
                level.setBlock(pos, Blocks.LAVA.defaultBlockState(), Block.UPDATE_ALL);
                level.playSound(null, pos, SoundEvents.BUCKET_EMPTY_LAVA, SoundSource.BLOCKS, 1.0F, 1.0F);
                level.gameEvent(GameEvent.FLUID_PLACE, pos, GameEvent.Context.of(current));
            } else if (level.dimensionType().ultraWarm()) {
                level.playSound(
                        null, pos, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS,
                        0.5F, 2.6F + (level.random.nextFloat() - level.random.nextFloat()) * 0.8F
                );
                level.sendParticles(
                        ParticleTypes.LARGE_SMOKE,
                        pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
                        8, 0.3, 0.3, 0.3, 0.0
                );
            } else {
                level.setBlock(pos, Blocks.WATER.defaultBlockState(), Block.UPDATE_ALL);
                level.playSound(null, pos, SoundEvents.BUCKET_EMPTY, SoundSource.BLOCKS, 1.0F, 1.0F);
                level.gameEvent(GameEvent.FLUID_PLACE, pos, GameEvent.Context.of(current));
            }
        }
    }

    private static void flushPendingSpills(ServerLevel level) {
        List<PendingSpill> queue = PENDING_SPILLS.remove(level);
        if (queue == null || queue.isEmpty()) {
            return;
        }
        for (PendingSpill spill : queue) {
            BlockState current = level.getBlockState(spill.pos());
            if (!SpilledPotionBlockEntity.tryPrepareSpillTarget(level, spill.pos(), current)) {
                continue;
            }
            BlockState spillState = ModBlocks.SPILLED_POTION.get().defaultBlockState()
                    .setValue(SpilledPotionBlock.LEVEL, spill.initialLevel())
                    .setValue(SpilledPotionBlock.FALLING, false);
            if (level.setBlock(spill.pos(), spillState, Block.UPDATE_ALL)) {
                if (level.getBlockEntity(spill.pos()) instanceof SpilledPotionBlockEntity be) {
                    be.initializeAsSource(
                            spill.color(),
                            spill.effects(),
                            spill.spreadDepth(),
                            SpilledPotionBlockEntity.MAX_FALL_DEPTH,
                            false,
                            spill.dyeSpill(),
                            0
                    );
                }
            }
        }
    }

    public static void spawnSpillEffect(
            ServerLevel level,
            BlockPos pos,
            BlockState cauldronState,
            BlockState newState,
            CauldronState cauldron
    ) {
        int rgb = cauldron.getWaterColor() & 0x00FFFFFF;
        double cx = pos.getX() + 0.5;
        double cz = pos.getZ() + 0.5;

        level.playSound(
                null,
                pos,
                SoundEvents.SPLASH_POTION_BREAK,
                SoundSource.BLOCKS,
                0.85F,
                0.9F + level.random.nextFloat() * 0.2F
        );

        spawnColoredParticles(level, cx, pos.getY() + 0.2, cz, rgb, 18, 0.55, 0.12, 0.55);

        if (!newState.isAir() && !newState.canBeReplaced() && !newState.is(BlockTags.FIRE)) {
            return;
        }

        int fillLevel = cauldronState.hasProperty(LayeredCauldronBlock.LEVEL)
                ? cauldronState.getValue(LayeredCauldronBlock.LEVEL)
                : 3;
        int initialLevel = Math.max(1, Math.min(SpilledPotionBlock.MAX_LEVEL, fillLevel * 2 + 2));
        int spreadDepth = fillLevel >= 3 ? 2 : 1;

        List<MobEffectInstance> activeEffects = cauldron.getActiveEffects();
        List<MobEffectInstance> copiedEffects = List.of();
        if (!activeEffects.isEmpty()) {
            List<MobEffectInstance> copy = new ArrayList<>(activeEffects.size());
            for (MobEffectInstance eff : activeEffects) {
                copy.add(new MobEffectInstance(eff));
            }
            copiedEffects = List.copyOf(copy);
        }

        boolean isDyeSpill = cauldron.hasLoadedDye()
                && copiedEffects.isEmpty()
                && AlchemyConfig.isCauldronDyeingEnabled();

        PENDING_SPILLS
                .computeIfAbsent(level, ignored -> new ArrayList<>())
                .add(new PendingSpill(pos.immutable(), initialLevel, spreadDepth, rgb, copiedEffects, isDyeSpill));
    }

    public static void emptyCauldron(ServerLevel level, BlockPos pos, CauldronWorldSavedData data) {
        level.setBlockAndUpdate(pos, Blocks.CAULDRON.defaultBlockState());
        data.remove(level, pos);
    }

    public static boolean lowerCauldronLevel(ServerLevel level, BlockPos pos, CauldronWorldSavedData data) {
        BlockState currentState = level.getBlockState(pos);
        if (!currentState.is(Blocks.WATER_CAULDRON)) {
            data.remove(level, pos);
            return false;
        }
        LayeredCauldronBlock.lowerFillLevel(currentState, level, pos);
        if (level.getBlockState(pos).is(Blocks.WATER_CAULDRON)) {
            data.markUpdated(level, pos);
            return true;
        }
        data.remove(level, pos);
        return false;
    }

    public static ItemStack createPotionStack(CauldronState cauldron, Item targetPotionItem, @Nullable Player player) {
        AlchemyEngine.BrewResult brew = cauldron.getBrewResult();
        ItemStack bottle = PotionStackAdapter.createPotionStack(targetPotionItem, brew);
        if (!brew.isEmpty()) {
            unlockBrewDiscoveries(player, cauldron, brew.getBottleEffects());
        }
        return bottle;
    }

    public static ItemStack createTippedArrowStack(CauldronState cauldron, int count, @Nullable Player player) {
        AlchemyEngine.BrewResult brew = cauldron.getBrewResult();
        if (!brew.isEmpty()) {
            unlockBrewDiscoveries(player, cauldron, brew.activeEffects());
        }
        return PotionStackAdapter.createTippedArrowStack(count, brew);
    }

    public static void unlockBrewDiscoveries(@Nullable Player player, CauldronState cauldron, List<MobEffectInstance> resultEffects) {
        if (!(player instanceof ServerPlayer serverPlayer) || resultEffects.isEmpty() || serverPlayer.server == null) {
            return;
        }
        GuideAdvancements.grantBrewedPotion(serverPlayer);

        Set<MobEffect> manifested = new HashSet<>();
        for (MobEffectInstance effect : resultEffects) {
            manifested.add(effect.getEffect());
        }

        DiscoverySavedData discoveryData = DiscoverySavedData.get(serverPlayer.server);
        List<DiscoverySavedData.DiscoveryKey> allNewlyUnlocked = new ArrayList<>();

        for (ItemStack ingredient : cauldron.getInventory()) {
            if (ingredient.isEmpty()) continue;
            Item item = ingredient.getItem();
            List<AspectAlchemyData.AspectEntry> entries = AspectAlchemyData.getGroupedAspects(item);
            if (entries.isEmpty()) continue;

            ResourceLocation itemId = BuiltInRegistries.ITEM.getKey(item);
            ResourceLocation lastEffectId = BuiltInRegistries.MOB_EFFECT.getKey(
                    entries.get(entries.size() - 1).effect()
            );
            boolean lastAlreadyUnlocked = lastEffectId != null
                    && discoveryData.isDiscovered(serverPlayer.getUUID(), itemId, lastEffectId);

            List<MobEffect> matchingEffects = new ArrayList<>();
            boolean matchedAlreadyUnlocked = false;
            for (AspectAlchemyData.AspectEntry entry : entries) {
                if (manifested.contains(entry.effect())) {
                    matchingEffects.add(entry.effect());
                    ResourceLocation effectId = BuiltInRegistries.MOB_EFFECT.getKey(entry.effect());
                    if (effectId != null && discoveryData.isDiscovered(serverPlayer.getUUID(), itemId, effectId)) {
                        matchedAlreadyUnlocked = true;
                    }
                }
            }

            List<DiscoverySavedData.DiscoveryKey> directNew = matchingEffects.isEmpty()
                    ? List.of()
                    : discoveryData.unlockAndCollect(serverPlayer, item, matchingEffects);
            allNewlyUnlocked.addAll(directNew);

            if (directNew.isEmpty() && (lastAlreadyUnlocked || matchedAlreadyUnlocked)) {
                discoveryData.unlockNextUnknownFromTop(serverPlayer, item)
                        .ifPresent(allNewlyUnlocked::add);
            }
        }

        if (!allNewlyUnlocked.isEmpty()) {
            AspectAlchemyNetworking.sendIncrementalDiscoverySync(serverPlayer, allNewlyUnlocked);
        }
    }

    public static int getMaxDyeCount(Item item) {
        String itemId = BuiltInRegistries.ITEM.getKey(item).getPath();
        return (itemId.endsWith("_banner") || itemId.endsWith("_carpet")) ? 64 : 16;
    }

    private static void consumeItem(ItemStack stack, int count, Player player) {
        if (!player.getAbilities().instabuild) {
            stack.shrink(count);
        }
    }

    private static void giveItem(Player player, InteractionHand hand, ItemStack stack) {
        if (player.getItemInHand(hand).isEmpty()) player.setItemInHand(hand, stack);
        else if (!player.getInventory().add(stack)) player.drop(stack, false);
    }

    private static @Nullable Item getBottleResult(Item input) {
        if (input == Items.GLASS_BOTTLE) return Items.POTION;
        if (input == ModItems.GLASS_BOTTLE_SMALL.get()) return ModItems.POTION_SMALL.get();
        if (input == ModItems.GLASS_BOTTLE_MEDIUM.get()) return ModItems.POTION_MEDIUM.get();
        if (input == ModItems.GLASS_BOTTLE_LARGE.get()) return ModItems.POTION_LARGE.get();
        return null;
    }

    public static Item getDyedItem(Item baseItem, DyeColor color) {
        String id = BuiltInRegistries.ITEM.getKey(baseItem).getPath();
        String prefix = color.getName();
        String targetId;
        if (id.endsWith("_wool")) targetId = prefix + "_wool";
        else if (id.equals("terracotta") || id.endsWith("_terracotta")) targetId = prefix + "_terracotta";
        else if (id.equals("shulker_box") || id.endsWith("_shulker_box")) targetId = prefix + "_shulker_box";
        else if (id.endsWith("_banner")) targetId = prefix + "_banner";
        else if (id.endsWith("_carpet")) targetId = prefix + "_carpet";
        else if (id.equals("candle") || id.endsWith("_candle")) targetId = prefix + "_candle";
        else return baseItem;
        return BuiltInRegistries.ITEM.get(new ResourceLocation(targetId));
    }
}
