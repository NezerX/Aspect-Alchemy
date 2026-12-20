package nezerx.aspectalchemy.alchemy;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ColorParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.AreaEffectCloud;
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
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import nezerx.aspectalchemy.AspectAlchemyMod;
import nezerx.aspectalchemy.client.ClientCauldronCache;
import nezerx.aspectalchemy.compat.create.CreatePotionHelper;
import nezerx.aspectalchemy.config.AlchemyConfig;
import nezerx.aspectalchemy.data.AspectAlchemyData;
import nezerx.aspectalchemy.data.CauldronWorldSavedData;
import nezerx.aspectalchemy.data.DiscoverySavedData;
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
import java.util.Optional;
import java.util.Set;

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

    private static final ResourceLocation CREATE_BLAZE_BURNER = ResourceLocation.fromNamespaceAndPath("create", "blaze_burner");
    private static final ResourceLocation CREATE_LIT_BLAZE_BURNER = ResourceLocation.fromNamespaceAndPath("create", "lit_blaze_burner");
    private static final ResourceLocation SUPPLEMENTARIES_SOAP = ResourceLocation.fromNamespaceAndPath("supplementaries", "soap");
    private static final ResourceLocation SUPPLEMENTARIES_SOAP_WASH_SOUND = ResourceLocation.fromNamespaceAndPath("supplementaries", "item.soap.wash");

    public static boolean hasHeatSourceBelow(Level level, BlockPos pos) {
        BlockState below = level.getBlockState(pos.below());
        if (below.is(Blocks.CAMPFIRE) || below.is(Blocks.SOUL_CAMPFIRE)) {
            return below.getOptionalValue(CampfireBlock.LIT).orElse(false);
        }
        if (below.is(Blocks.FIRE)
                || below.is(Blocks.SOUL_FIRE)
                || below.is(Blocks.LAVA)
                || below.is(Blocks.MAGMA_BLOCK)) {
            return true;
        }
        return isActiveBlazeBurner(below);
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

    public static @Nullable ItemInteractionResult onUseItemOn(
            ItemStack stack,
            BlockState state,
            Level level,
            BlockPos pos,
            Player player,
            InteractionHand hand,
            BlockHitResult hit
    ) {
        if (!state.is(Blocks.WATER_CAULDRON) && !state.is(Blocks.CAULDRON)) return null;

        if (level.isClientSide) {
            return handleClientUse(stack, state, level, pos, player);
        }
        if (!(level instanceof ServerLevel serverLevel)) {
            return null;
        }
        return handleServerUse(stack, state, serverLevel, pos, player, hand);
    }

    private static boolean isFilledMultiUsePotion(ItemStack stack) {
        return stack.getItem() instanceof MultiUsePotionItem multiItem
                && !PotionStackAdapter.isEmptyPotion(stack)
                && multiItem.getSipsLeft(stack) > 0;
    }

    private static @Nullable ItemInteractionResult handleClientUse(
            ItemStack stack,
            BlockState state,
            Level level,
            BlockPos pos,
            Player player
    ) {
        Item item = stack.getItem();

        if (state.is(Blocks.CAULDRON)) {
            if (player.isShiftKeyDown() && isFilledMultiUsePotion(stack)) {
                PotionContents contents = stack.get(net.minecraft.core.component.DataComponents.POTION_CONTENTS);
                return !CreatePotionHelper.extractEffects(contents).isEmpty()
                        ? ItemInteractionResult.sidedSuccess(true)
                        : ItemInteractionResult.SUCCESS;
            }
            return null;
        }

        CauldronVisualState visual = ClientCauldronCache.get(level.dimension().location(), pos);

        if (item instanceof MultiUsePotionItem) {
            if (player.isShiftKeyDown() && isFilledMultiUsePotion(stack)) {
                PotionContents contents = stack.get(net.minecraft.core.component.DataComponents.POTION_CONTENTS);
                boolean canMaybePour = state.getValue(LayeredCauldronBlock.LEVEL) < 3
                        && !CreatePotionHelper.extractEffects(contents).isEmpty()
                        && (visual == null || (!visual.hasLoadedDye() && visual.hasBrewedEffects()));
                return canMaybePour
                        ? ItemInteractionResult.sidedSuccess(true)
                        : ItemInteractionResult.SUCCESS;
            }
            if (visual == null) return null;
            return visual.hasBrewedEffects()
                    ? ItemInteractionResult.sidedSuccess(true)
                    : ItemInteractionResult.SUCCESS;
        }

        Item bottleResult = getBottleResult(item);
        if (bottleResult != null) {
            if (item == Items.GLASS_BOTTLE && visual == null) {
                return null;
            }
            if (visual == null || !visual.hasBrewedEffects()) {
                return ItemInteractionResult.SUCCESS;
            }
            return ItemInteractionResult.sidedSuccess(true);
        }

        if (AspectAlchemyData.hasAspects(item)) {
            boolean heated = hasHeatSourceBelow(level, pos);
            if (visual == null) {
                return heated ? ItemInteractionResult.sidedSuccess(true) : null;
            }
            if (visual.hasLoadedDye() || !heated || visual.ingredientCount() >= AlchemyConstants.MAX_INGREDIENTS) {
                return ItemInteractionResult.SUCCESS;
            }
            return ItemInteractionResult.sidedSuccess(true);
        }

        if (item == Items.ARROW) {
            if (visual == null) return null;
            return visual.hasBrewedEffects()
                    ? ItemInteractionResult.sidedSuccess(true)
                    : ItemInteractionResult.SUCCESS;
        }

        if (item instanceof DyeItem) {
            if (!AlchemyConfig.isCauldronDyeingEnabled()) return null;
            if (visual != null && visual.ingredientCount() > 0) {
                return ItemInteractionResult.SUCCESS;
            }
            return ItemInteractionResult.sidedSuccess(true);
        }

        if (AlchemyConfig.get().enableArmorInfusion
                && PotionStackAdapter.isInfusibleArmor(stack)
                && visual != null
                && !visual.hasLoadedDye()
                && visual.hasBrewedEffects()) {
            return state.getValue(LayeredCauldronBlock.LEVEL) == 3
                    ? ItemInteractionResult.sidedSuccess(true)
                    : ItemInteractionResult.SUCCESS;
        }

        if (visual != null && visual.hasLoadedDye()
                && (stack.is(ItemTags.DYEABLE) || AspectAlchemyMod.DYEABLE_ITEMS.contains(item))) {
            return ItemInteractionResult.sidedSuccess(true);
        }

        if (SUPPLEMENTARIES_SOAP.equals(BuiltInRegistries.ITEM.getKey(item))) {
            if (visual != null && (visual.hasLoadedDye() || visual.hasBrewedEffects() || visual.ingredientCount() > 0)) {
                return ItemInteractionResult.sidedSuccess(true);
            }
            return null;
        }

        return null;
    }

    private static @Nullable ItemInteractionResult handleServerUse(
            ItemStack stack,
            BlockState state,
            ServerLevel level,
            BlockPos pos,
            Player player,
            InteractionHand hand
    ) {
        Item item = stack.getItem();
        if (state.is(Blocks.CAULDRON)) {
            if (player.isShiftKeyDown() && item instanceof MultiUsePotionItem multiItem) {
                return handlePourPotionIntoCauldron(stack, multiItem, level, pos, player, hand);
            }
            return null;
        }

        CauldronWorldSavedData data = CauldronWorldSavedData.get(level);
        CauldronState cauldron = data.getValid(level, pos);
        int currentLevel = state.getValue(LayeredCauldronBlock.LEVEL);

        // 0. Cold water cooling when adding water via bucket or water bottle
        if (stack.is(Items.WATER_BUCKET)) {
            if (cauldron != null) {
                if (cauldron.isBrewCompleted() || cauldron.hasPumpedPotion() || cauldron.hasLoadedDye()) {
                    return ItemInteractionResult.SUCCESS;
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
                stack.consume(1, player);
                SoundEvent washSound = BuiltInRegistries.SOUND_EVENT.getOptional(SUPPLEMENTARIES_SOAP_WASH_SOUND)
                        .orElse(SoundEvents.GENERIC_SPLASH);
                level.playSound(null, pos, washSound, SoundSource.BLOCKS, 1.0f, 1.0f);
                double surfaceY = pos.getY() + (6.0 + currentLevel * 3.0) / 16.0;
                level.sendParticles(ParticleTypes.BUBBLE_POP, pos.getX() + 0.5, surfaceY, pos.getZ() + 0.5, 10, 0.25, 0.08, 0.25, 0.03);
                return ItemInteractionResult.sidedSuccess(false);
            }
            return null;
        }

        // 1. Multi-use bottles
        if (item instanceof MultiUsePotionItem multiItem) {
            if (player.isShiftKeyDown() && isFilledMultiUsePotion(stack)) {
                return handlePourPotionIntoCauldron(stack, multiItem, level, pos, player, hand);
            }
            if (cauldron == null) return null;
            if (cauldron.getActiveEffects().isEmpty()) {
                player.displayClientMessage(MSG_EMPTY, true);
                return ItemInteractionResult.SUCCESS;
            }

            if (PotionStackAdapter.isEmptyPotion(stack)) {
                ItemStack result = createPotionStack(cauldron, item, player);
                stack.consume(1, player);
                giveItem(player, hand, result);
                lowerCauldronLevel(level, pos, data);
                return ItemInteractionResult.sidedSuccess(false);
            } else {
                if (!PotionStackAdapter.isPotionMatching(stack, cauldron.getActiveEffects())) {
                    player.displayClientMessage(MSG_POTION_MISMATCH, true);
                    return ItemInteractionResult.SUCCESS;
                }
                if (multiItem.getSipsLeft(stack) >= multiItem.getMaxSips()) {
                    player.displayClientMessage(MSG_BOTTLE_FULL, true);
                    return ItemInteractionResult.SUCCESS;
                }
                multiItem.setSipsLeft(stack, multiItem.getSipsLeft(stack) + 1);
                lowerCauldronLevel(level, pos, data);
                return ItemInteractionResult.sidedSuccess(false);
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
                return ItemInteractionResult.SUCCESS;
            }
            ItemStack potion = createPotionStack(cauldron, resultItem, player);
            stack.consume(1, player);
            giveItem(player, hand, potion);
            lowerCauldronLevel(level, pos, data);
            return ItemInteractionResult.sidedSuccess(false);
        }

        // 3. Ingredients with aspects
        if (AspectAlchemyData.hasAspects(item)) {
            if (!hasHeatSourceBelow(level, pos)) {
                if (cauldron == null) {
                    return null;
                }
                player.displayClientMessage(MSG_NOT_BOILING, true);
                return ItemInteractionResult.SUCCESS;
            }
            if (cauldron == null) {
                cauldron = data.getOrCreate(level, pos);
            }
            if (cauldron.hasLoadedDye()) {
                player.displayClientMessage(MSG_HAS_DYE, true);
                return ItemInteractionResult.SUCCESS;
            }
            if (!cauldron.canAddIngredient()) {
                player.displayClientMessage(MSG_FULL, true);
                return ItemInteractionResult.SUCCESS;
            }
            if (cauldron.addIngredient(stack)) {
                data.markUpdated(level, pos);
                if (stack.is(Items.MILK_BUCKET)) {
                    ItemStack result = ItemUtils.createFilledResult(stack, player, new ItemStack(Items.BUCKET));
                    player.setItemInHand(hand, result);
                } else {
                    stack.consume(1, player);
                }
                level.playSound(null, pos, SoundEvents.GENERIC_SPLASH, SoundSource.BLOCKS, 0.5f, 1.0f);
            }
            return ItemInteractionResult.sidedSuccess(false);
        }

        // 4. Tipped arrows
        if (item == Items.ARROW) {
            if (cauldron == null) return null;
            if (cauldron.getActiveEffects().isEmpty()) {
                player.displayClientMessage(MSG_EMPTY, true);
                return ItemInteractionResult.SUCCESS;
            }
            int tippedCount = cauldron.tipArrows(stack.getCount());
            if (tippedCount > 0) {
                ItemStack tippedArrows = createTippedArrowStack(cauldron, tippedCount, player);
                stack.consume(tippedCount, player);
                giveItem(player, hand, tippedArrows);
                if (cauldron.consumePendingLevelDecrease()) {
                    lowerCauldronLevel(level, pos, data);
                } else {
                    data.markUpdated(level, pos);
                }
                level.playSound(null, pos, SoundEvents.GENERIC_SPLASH, SoundSource.BLOCKS, 0.4f, 1.2f);
            }
            return ItemInteractionResult.sidedSuccess(false);
        }

        // 5. Loading dyes (respects Amendments compat mode)
        if (item instanceof DyeItem dyeItem) {
            if (!AlchemyConfig.isCauldronDyeingEnabled()) {
                return null;
            }
            if (cauldron != null) {
                if (cauldron.getIngredientCount() > 0) {
                    player.displayClientMessage(MSG_HAS_INGREDIENTS, true);
                    return ItemInteractionResult.SUCCESS;
                }
                if (cauldron.isOnlyDye(dyeItem.getDyeColor())) {
                    return ItemInteractionResult.SUCCESS;
                }
            }
            CauldronState active = cauldron;
            if (active == null) {
                active = data.getOrCreate(level, pos);
            }
            if (active.loadDye(stack)) {
                data.markUpdated(level, pos);
                stack.consume(1, player);
                level.playSound(null, pos, SoundEvents.DYE_USE, SoundSource.BLOCKS, 1.0f, 1.0f);
            }
            return ItemInteractionResult.sidedSuccess(false);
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
                return ItemInteractionResult.SUCCESS;
            }
            List<MobEffectInstance> infused = AlchemyEngine.computeArmorInfusionEffects(cauldron.getActiveEffects());
            if (infused.isEmpty()) {
                player.displayClientMessage(MSG_ARMOR_TOO_WEAK, true);
                return ItemInteractionResult.SUCCESS;
            }
            int cauldronColor = cauldron.getWaterColor();
            if (!PotionStackAdapter.hasMatchingInfusion(stack, infused, cauldronColor)) {
                ItemStack infusedArmor = PotionStackAdapter.infuseArmor(stack, infused, cauldronColor);
                unlockBrewDiscoveries(player, cauldron, cauldron.getActiveEffects());
                stack.consume(1, player);
                giveItem(player, hand, infusedArmor);
                emptyCauldron(level, pos, data);
                level.playSound(null, pos, SoundEvents.BREWING_STAND_BREW, SoundSource.BLOCKS, 0.8f, 1.0f);
                return ItemInteractionResult.sidedSuccess(false);
            }
            return ItemInteractionResult.SUCCESS;
        }

        // 7. Dyeing ItemTags.DYEABLE (leather/horse/wolf armor)
        if (cauldron != null && cauldron.hasLoadedDye() && stack.is(ItemTags.DYEABLE)) {
            int cauldronColor = cauldron.getWaterColor();
            Integer existingColor = PotionStackAdapter.getDyedArmorColor(stack);
            if (existingColor == null || existingColor != (cauldronColor & 0x00FFFFFF)) {
                ItemStack dyedStack = PotionStackAdapter.applyArmorDye(stack, cauldronColor);
                stack.consume(1, player);
                giveItem(player, hand, dyedStack);
                lowerCauldronLevel(level, pos, data);
                level.playSound(null, pos, SoundEvents.DYE_USE, SoundSource.BLOCKS, 1.0f, 1.0f);
                return ItemInteractionResult.sidedSuccess(false);
            }
            return ItemInteractionResult.SUCCESS;
        }

        // 8. Dyeing wool/terracotta/carpet/banner/candle/shulker
        if (cauldron != null && cauldron.hasLoadedDye() && AspectAlchemyMod.DYEABLE_ITEMS.contains(item)) {
            DyeColor color = cauldron.getLoadedDyeColor();
            Item dyedItem = color != null ? getDyedItem(item, color) : Items.AIR;
            if (dyedItem != Items.AIR && dyedItem != item) {
                int toDye = Math.min(stack.getCount(), getMaxDyeCount(item));
                ItemStack dyedStack = PotionStackAdapter.createDyedBlockStack(stack, dyedItem, toDye);
                stack.consume(toDye, player);
                giveItem(player, hand, dyedStack);
                lowerCauldronLevel(level, pos, data);
                level.playSound(null, pos, SoundEvents.DYE_USE, SoundSource.BLOCKS, 1.0f, 1.0f);
                return ItemInteractionResult.sidedSuccess(false);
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
            if (cauldron == null) {
                ItemStack itemStack = itemEntity.getItem();
                if (!itemStack.isEmpty()
                        && AspectAlchemyData.hasAspects(itemStack.getItem())
                        && hasHeatSourceBelow(serverLevel, pos)) {
                    data.getOrCreate(serverLevel, pos);
                    data.markUpdated(serverLevel, pos);
                    itemEntity.setDeltaMovement(itemEntity.getDeltaMovement().multiply(0.5, 0.8, 0.5));
                }
                return;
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
            if (effect.getEffect().value().isInstantenous()) {
                if (!instantReady) continue;
                effect.getEffect().value().applyInstantenousEffect(null, null, living, effect.getAmplifier(), 1.0D);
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
            boolean hasHeat = hasHeatSourceBelow(level, pos);
            int cauldronLevel = blockState.getValue(LayeredCauldronBlock.LEVEL);
            CauldronState.HeatUpdate heatUpdate = cauldron.tickHeat(hasHeat, cauldronLevel);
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
                    boolean isMilkBucket = stack.is(Items.MILK_BUCKET);
                    stack.shrink(1);
                    if (stack.isEmpty()) itemEntity.discard();
                    else itemEntity.setItem(stack);
                    if (isMilkBucket) {
                        ItemEntity bucket = new ItemEntity(
                                level,
                                pos.getX() + 0.5,
                                pos.getY() + 1.0,
                                pos.getZ() + 0.5,
                                new ItemStack(Items.BUCKET)
                        );
                        bucket.setDeltaMovement(0, 0.15, 0);
                        level.addFreshEntity(bucket);
                    }
                    level.playSound(null, pos, SoundEvents.GENERIC_SPLASH, SoundSource.BLOCKS, 0.5f, 1.0f);
                }
                continue;
            }

            // Dyes
            if (AlchemyConfig.isCauldronDyeingEnabled()
                    && stack.getItem() instanceof DyeItem dyeItem
                    && cauldron.getIngredientCount() == 0) {
                if (!cauldron.isOnlyDye(dyeItem.getDyeColor())) {
                    if (cauldron.loadDye(stack)) {
                        data.markUpdated(level, pos);
                        stack.shrink(1);
                        if (stack.isEmpty()) itemEntity.discard();
                        else itemEntity.setItem(stack);
                        level.playSound(null, pos, SoundEvents.DYE_USE, SoundSource.BLOCKS, 0.8f, 1.0f);
                    }
                }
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
            if (cauldron.hasLoadedDye() && stack.is(ItemTags.DYEABLE)) {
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

    private static ItemInteractionResult handlePourPotionIntoCauldron(
            ItemStack stack,
            MultiUsePotionItem multiItem,
            ServerLevel level,
            BlockPos pos,
            Player player,
            InteractionHand hand
    ) {
        if (PotionStackAdapter.isEmptyPotion(stack) || multiItem.getSipsLeft(stack) <= 0) {
            return ItemInteractionResult.SUCCESS;
        }
        PotionContents contents = stack.get(net.minecraft.core.component.DataComponents.POTION_CONTENTS);
        if (CreatePotionHelper.getFillablePotionCauldronLevels(level, pos, contents) <= 0) {
            BlockState targetState = level.getBlockState(pos);
            if (targetState.is(Blocks.WATER_CAULDRON) && targetState.getValue(LayeredCauldronBlock.LEVEL) >= 3) {
                player.displayClientMessage(MSG_FULL, true);
            } else {
                player.displayClientMessage(MSG_POTION_MISMATCH, true);
            }
            return ItemInteractionResult.SUCCESS;
        }
        if (contents != null) {
            CreatePotionHelper.fillPotionCauldronLevels(level, pos, contents, 1);
        }
        if (!player.getAbilities().instabuild) {
            ItemStack updated = CreatePotionHelper.applyDrainFromBottle(stack);
            if (!updated.isEmpty()) {
                player.setItemInHand(hand, updated);
            }
        }
        level.playSound(null, pos, SoundEvents.BOTTLE_EMPTY, SoundSource.BLOCKS, 1.0F, 1.0F);
        return ItemInteractionResult.sidedSuccess(false);
    }

    public static void spawnSpillEffect(ServerLevel level, BlockPos pos, CauldronState cauldron) {
        int argb = 0xFF000000 | (cauldron.getWaterColor() & 0x00FFFFFF);
        double cx = pos.getX() + 0.5;
        double cy = pos.getY() + 0.05;
        double cz = pos.getZ() + 0.5;

        level.playSound(
                null,
                pos,
                SoundEvents.SPLASH_POTION_BREAK,
                SoundSource.BLOCKS,
                0.85F,
                0.9F + level.random.nextFloat() * 0.2F
        );

        ColorParticleOption splashParticle = ColorParticleOption.create(ParticleTypes.ENTITY_EFFECT, argb);
        level.sendParticles(splashParticle, cx, pos.getY() + 0.2, cz, 28, 0.75, 0.12, 0.75, 0.02);
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                if (dx == 0 && dz == 0) continue;
                level.sendParticles(
                        splashParticle,
                        cx + dx * 0.85,
                        pos.getY() + 0.08,
                        cz + dz * 0.85,
                        4,
                        0.25,
                        0.04,
                        0.25,
                        0.01
                );
            }
        }

        List<MobEffectInstance> activeEffects = cauldron.getActiveEffects();
        if (activeEffects.isEmpty()) {
            return;
        }

        List<MobEffectInstance> diluted = new ArrayList<>(activeEffects.size());
        for (MobEffectInstance effect : activeEffects) {
            if (effect.getEffect().value().isInstantenous()) {
                diluted.add(new MobEffectInstance(effect.getEffect(), 1, 0, false, true, true));
            } else {
                int shortenedDuration = Math.max(40, Math.min(200, effect.getDuration() / 4));
                int reducedAmplifier = Math.max(0, effect.getAmplifier() - 1);
                diluted.add(new MobEffectInstance(effect.getEffect(), shortenedDuration, reducedAmplifier, false, true, true));
            }
        }

        AreaEffectCloud cloud = new AreaEffectCloud(level, cx, cy, cz);
        cloud.setRadius(1.8F);
        cloud.setDuration(140);
        cloud.setWaitTime(0);
        cloud.setRadiusOnUse(-0.25F);
        cloud.setRadiusPerTick(-cloud.getRadius() / (float) cloud.getDuration());
        cloud.setPotionContents(new PotionContents(Optional.empty(), Optional.of(argb), diluted));
        level.addFreshEntity(cloud);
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

        Set<MobEffect> manifested = new HashSet<>();
        for (MobEffectInstance effect : resultEffects) {
            manifested.add(effect.getEffect().value());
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
                    entries.get(entries.size() - 1).effect().value()
            );
            boolean lastAlreadyUnlocked = lastEffectId != null
                    && discoveryData.isDiscovered(serverPlayer.getUUID(), itemId, lastEffectId);

            List<Holder<MobEffect>> matchingEffects = new ArrayList<>();
            boolean matchedAlreadyUnlocked = false;
            for (AspectAlchemyData.AspectEntry entry : entries) {
                if (manifested.contains(entry.effect().value())) {
                    matchingEffects.add(entry.effect());
                    ResourceLocation effectId = BuiltInRegistries.MOB_EFFECT.getKey(entry.effect().value());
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
        return BuiltInRegistries.ITEM.get(ResourceLocation.withDefaultNamespace(targetId));
    }
}
