package nezerx.aspectalchemy.item;

import dev.architectury.event.EventResult;
import net.minecraft.ChatFormatting;
import net.minecraft.advancements.triggers.CriteriaTriggers;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Prediction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.cow.AbstractCow;
import net.minecraft.world.entity.animal.goat.Goat;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.Consumable;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BeehiveBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.block.LiquidBlockContainer;
import net.minecraft.world.level.block.entity.BeehiveBlockEntity;
import net.minecraft.world.level.block.sounds.BlockSoundSet;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import nezerx.aspectalchemy.alchemy.BottleEnchantmentHelper;
import nezerx.aspectalchemy.alchemy.CauldronManager;
import nezerx.aspectalchemy.alchemy.CauldronState;
import nezerx.aspectalchemy.alchemy.CauldronVisualState;
import nezerx.aspectalchemy.client.ClientCauldronCache;
import nezerx.aspectalchemy.data.CauldronWorldSavedData;
import nezerx.aspectalchemy.init.ModItems;
import org.jetbrains.annotations.Nullable;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.function.Consumer;
import java.util.function.Supplier;

public class MultiUseFluidBottleItem extends Item {
    private static final Identifier SUPPLEMENTARIES_JAR_ID =
            Identifier.fromNamespaceAndPath("supplementaries", "jar");

    public enum FluidKind {
        WATER(0xFF3F76E4, 1.6F),
        HONEY(0xFFFFA81E, 2.0F),
        LAVA(0xFFFF7A20, 1.6F),
        MILK(0xFFFFFFFF, 1.6F);

        private final int tintColor;
        private final float consumeSeconds;

        FluidKind(int tintColor, float consumeSeconds) {
            this.tintColor = tintColor;
            this.consumeSeconds = consumeSeconds;
        }

        public int getTintColor() {
            return tintColor;
        }

        public float getConsumeSeconds() {
            return consumeSeconds;
        }

        public Consumable createConsumable() {
            return Consumable.builder()
                    .consumeSeconds(consumeSeconds)
                    .animation(ItemUseAnimation.DRINK)
                    .sound(this == HONEY ? SoundEvents.HONEY_DRINK : SoundEvents.GENERIC_DRINK)
                    .hasConsumeParticles(false)
                    .build();
        }
    }

    private final FluidKind fluidKind;
    private final int maxSips;
    private final Supplier<Item> emptyBottle;

    public MultiUseFluidBottleItem(Properties properties, FluidKind fluidKind, int maxSips, Supplier<Item> emptyBottle) {
        super(properties.component(DataComponents.CONSUMABLE, fluidKind.createConsumable()));
        this.fluidKind = fluidKind;
        this.maxSips = maxSips;
        this.emptyBottle = emptyBottle;
    }

    public FluidKind getFluidKind() {
        return fluidKind;
    }

    public int getMaxSips() {
        return maxSips;
    }

    public int getMaxSips(ItemStack stack) {
        return BottleEnchantmentHelper.getEffectiveMaxSips(stack, maxSips);
    }

    public Item getEmptyBottle() {
        return emptyBottle.get();
    }

    public int getSipsLeft(ItemStack stack) {
        return PotionStackAdapter.getSipsLeft(stack, getMaxSips(stack));
    }

    public void setSipsLeft(ItemStack stack, int sips) {
        PotionStackAdapter.setSipsLeft(stack, sips, getMaxSips(stack));
    }

    @Override
    public ItemStack getDefaultInstance() {
        ItemStack stack = super.getDefaultInstance();
        setSipsLeft(stack, maxSips);
        return stack;
    }

    @Override
    public boolean isBarVisible(ItemStack stack) {
        return getSipsLeft(stack) < getMaxSips(stack);
    }

    @Override
    public int getBarWidth(ItemStack stack) {
        return Math.round(13.0F * getSipsLeft(stack) / Math.max(1, getMaxSips(stack)));
    }

    @Override
    public int getBarColor(ItemStack stack) {
        return fluidKind.getTintColor() & 0x00FFFFFF;
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity entity) {
        return BottleEnchantmentHelper.getDrinkDuration(stack, super.getUseDuration(stack, entity));
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Player player = context.getPlayer();
        if (player == null) {
            return InteractionResult.PASS;
        }
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        BlockState state = level.getBlockState(pos);
        InteractionHand hand = context.getHand();
        ItemStack stack = context.getItemInHand();

        if (isCauldronBlock(state)) {
            InteractionResult cauldronResult = tryEarlyCauldronInteraction(level, pos, state, player, hand, stack);
            return cauldronResult != null ? cauldronResult : InteractionResult.PASS;
        }
        if (isSupplementariesJar(state)) {
            return InteractionResult.PASS;
        }

        if (player.isShiftKeyDown()) {
            return tryPlaceFullLargeBottle(context, level, player, hand, stack);
        }

        if (!level.mayInteract(player, pos)) {
            return InteractionResult.PASS;
        }
        return switch (fluidKind) {
            case WATER -> handleWaterWorldUseOn(level, pos, state, player, hand, stack);
            case HONEY -> handleHoneyBlockInteraction(level, pos, state, player, hand, stack);
            case LAVA, MILK -> InteractionResult.PASS;
        };
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        int effectiveMax = getMaxSips(stack);
        if (getSipsLeft(stack) < effectiveMax) {
            BlockHitResult hit = getPlayerPOVHitResult(level, player, ClipContext.Fluid.SOURCE_ONLY);
            if (hit.getType() == HitResult.Type.BLOCK) {
                BlockPos pos = hit.getBlockPos();
                FluidState fluidState = level.getFluidState(pos);
                if (fluidKind == FluidKind.WATER && fluidState.is(FluidTags.WATER) && fluidState.isSource()) {
                    if (!level.isClientSide()) {
                        setSipsLeft(stack, effectiveMax);
                        level.playSound(null, player.getX(), player.getY(), player.getZ(),
                                SoundEvents.BOTTLE_FILL, SoundSource.NEUTRAL, 1.0F, 1.0F);
                        level.gameEvent(player, GameEvent.FLUID_PICKUP, pos);
                    }
                    return level.isClientSide() ? InteractionResult.SUCCESS : InteractionResult.SUCCESS_SERVER;
                }
                if (fluidKind == FluidKind.LAVA && fluidState.is(FluidTags.LAVA) && fluidState.isSource()) {
                    if (!level.isClientSide()) {
                        setSipsLeft(stack, Math.min(effectiveMax, getSipsLeft(stack) + 4));
                        level.playSound(null, player.getX(), player.getY(), player.getZ(),
                                SoundEvents.BUCKET_FILL_LAVA, SoundSource.NEUTRAL, 1.0F, 1.0F);
                        level.gameEvent(player, GameEvent.FLUID_PICKUP, pos);
                    }
                    return level.isClientSide() ? InteractionResult.SUCCESS : InteractionResult.SUCCESS_SERVER;
                }
            }
        }
        return ItemUtils.startUsingInstantly(level, player, hand);
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity user) {
        Player player = user instanceof Player p ? p : null;
        if (player instanceof ServerPlayer serverPlayer) {
            CriteriaTriggers.CONSUME_ITEM.trigger(serverPlayer, stack);
        }

        if (level instanceof ServerLevel serverLevel) {
            switch (fluidKind) {
                case WATER -> {
                    if (user.isOnFire()) {
                        user.clearFire();
                    }
                }
                case HONEY -> {
                    if (player != null) {
                        player.getFoodData().eat(6, 0.1F);
                    }
                    user.removeEffect(MobEffects.POISON);
                }
                case LAVA -> {
                    user.hurtServer(serverLevel, serverLevel.damageSources().lava(), 4.0F);
                    user.igniteForSeconds(6.0F);
                    serverLevel.playSound(null, user.blockPosition(), SoundEvents.LAVA_EXTINGUISH, SoundSource.PLAYERS, 0.8F, 1.0F);
                }
                case MILK -> clearMilkEffects(user);
            }
        }

        if (player != null) {
            player.awardStat(Stats.ITEM_USED.get(this));
            if (!player.getAbilities().instabuild) {
                boolean preserved = !level.isClientSide()
                        && BottleEnchantmentHelper.shouldPreserveSipOnDrink(stack, level.getRandom());
                if (!preserved) {
                    int sips = getSipsLeft(stack) - 1;
                    if (sips <= 0) {
                        ItemStack empty = BottleEnchantmentHelper.copyPreservedComponents(stack, new ItemStack(emptyBottle.get()));
                        stack.shrink(1);
                        if (stack.isEmpty()) {
                            return empty;
                        } else if (!player.getInventory().add(empty)) {
                            player.drop(empty, false, Prediction.SERVER_ONLY);
                        }
                    } else {
                        setSipsLeft(stack, sips);
                    }
                }
            }
        }

        user.gameEvent(GameEvent.DRINK);
        return stack;
    }

    @Override
    public void appendHoverText(
            ItemStack stack,
            Item.TooltipContext context,
            TooltipDisplay tooltipDisplay,
            Consumer<Component> tooltip,
            TooltipFlag flag
    ) {
        super.appendHoverText(stack, context, tooltipDisplay, tooltip, flag);
        int sips = getSipsLeft(stack);
        tooltip.accept(Component.translatable("item.aspectalchemy.tooltip.sips", sips, getMaxSips(stack))
                .withStyle(ChatFormatting.GRAY));
        if (fluidKind == FluidKind.LAVA) {
            tooltip.accept(Component.translatable("item.aspectalchemy.tooltip.lava_warning")
                    .withStyle(ChatFormatting.GOLD));
        }
    }

    // ── Shared empty-flask & fluid-bottle world interaction hooks ─────────────

    public static EventResult onRightClickItem(Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (stack.isEmpty() || !PotionStackAdapter.isEmptyMultiUseBottle(stack)) {
            return EventResult.pass();
        }
        Level level = player.level();
        BlockHitResult hit = Item.getPlayerPOVHitResult(level, player, ClipContext.Fluid.SOURCE_ONLY);
        if (hit.getType() != HitResult.Type.BLOCK) {
            return EventResult.pass();
        }
        BlockPos pos = hit.getBlockPos();
        if (!level.mayInteract(player, pos)) {
            return EventResult.pass();
        }
        FluidState fluidState = level.getFluidState(pos);
        if (fluidState.is(FluidTags.WATER) && fluidState.isSource()) {
            Item filledItem = getWaterBottleFor(stack.getItem());
            if (filledItem instanceof MultiUseFluidBottleItem waterBottle) {
                if (level.isClientSide()) {
                    return EventResult.interruptTrue();
                }
                ItemStack filled = createFilled(stack, waterBottle, waterBottle.getMaxSips(stack));
                replaceOneOrGive(player, hand, stack, filled);
                level.playSound(null, player.getX(), player.getY(), player.getZ(),
                        SoundEvents.BOTTLE_FILL, SoundSource.NEUTRAL, 1.0F, 1.0F);
                level.gameEvent(player, GameEvent.FLUID_PICKUP, pos);
                return EventResult.interruptTrue();
            }
        }
        if (fluidState.is(FluidTags.LAVA) && fluidState.isSource() && stack.is(ModItems.GLASS_BOTTLE_LARGE.get())) {
            Item filledItem = ModItems.LAVA_BOTTLE_LARGE.get();
            if (filledItem instanceof MultiUseFluidBottleItem lavaBottle) {
                if (level.isClientSide()) {
                    return EventResult.interruptTrue();
                }
                ItemStack filled = createFilled(stack, lavaBottle, Math.min(4, lavaBottle.getMaxSips(stack)));
                replaceOneOrGive(player, hand, stack, filled);
                level.playSound(null, player.getX(), player.getY(), player.getZ(),
                        SoundEvents.BUCKET_FILL_LAVA, SoundSource.NEUTRAL, 1.0F, 1.0F);
                level.gameEvent(player, GameEvent.FLUID_PICKUP, pos);
                return EventResult.interruptTrue();
            }
        }
        return EventResult.pass();
    }

    public static EventResult onRightClickBlock(Player player, InteractionHand hand, BlockPos pos, Direction face) {
        ItemStack stack = player.getItemInHand(hand);
        if (stack.isEmpty() || !PotionStackAdapter.isEmptyMultiUseBottle(stack)) {
            return EventResult.pass();
        }
        Level level = player.level();
        if (!level.mayInteract(player, pos)) {
            return EventResult.pass();
        }
        BlockState state = level.getBlockState(pos);
        InteractionResult res = tryEmptyFlaskBlockInteraction(level, pos, state, player, hand, stack);
        return res == InteractionResult.PASS ? EventResult.pass() : EventResult.interruptTrue();
    }

    public static boolean isCauldronBlock(BlockState state) {
        return state.is(Blocks.CAULDRON)
                || state.is(Blocks.WATER_CAULDRON)
                || state.is(Blocks.LAVA_CAULDRON)
                || state.is(Blocks.POWDER_SNOW_CAULDRON);
    }

    public static boolean isSupplementariesJar(BlockState state) {
        return SUPPLEMENTARIES_JAR_ID.equals(BuiltInRegistries.BLOCK.getKey(state.getBlock()));
    }

    /**
     * Early-priority cauldron interaction hook for {@link MultiUseFluidBottleItem} and empty multi-use flasks.
     * Runs before Amendments' default cauldron handler on Fabric and NeoForge.
     */
    public static @Nullable InteractionResult tryEarlyCauldronInteraction(
            Level level,
            BlockPos pos,
            BlockState state,
            Player player,
            InteractionHand hand,
            ItemStack stack
    ) {
        if (stack.isEmpty() || !isCauldronBlock(state) || player.isSpectator() || !level.mayInteract(player, pos)) {
            return null;
        }

        if (PotionStackAdapter.isEmptyMultiUseBottle(stack)) {
            return tryEmptyFlaskCauldronInteraction(level, pos, state, player, hand, stack);
        }

        if (stack.getItem() instanceof MultiUseFluidBottleItem fluidBottle) {
            return fluidBottle.handleCauldronInteraction(level, pos, state, player, hand, stack);
        }

        return null;
    }

    private static @Nullable InteractionResult tryEmptyFlaskCauldronInteraction(
            Level level,
            BlockPos pos,
            BlockState state,
            Player player,
            InteractionHand hand,
            ItemStack stack
    ) {
        // 1. Plain water cauldron -> scoop 1 level into water_bottle_*
        if (state.is(Blocks.WATER_CAULDRON) && isPlainWaterCauldron(level, pos)) {
            Item filledItem = getWaterBottleFor(stack.getItem());
            if (filledItem instanceof MultiUseFluidBottleItem waterBottle) {
                if (level instanceof ServerLevel serverLevel) {
                    ItemStack filled = createFilled(stack, waterBottle, 1);
                    replaceOneOrGive(player, hand, stack, filled);
                    CauldronManager.lowerCauldronLevel(serverLevel, pos, CauldronWorldSavedData.get(serverLevel));
                    serverLevel.playSound(null, pos, SoundEvents.BOTTLE_FILL, SoundSource.BLOCKS, 1.0F, 1.0F);
                    serverLevel.gameEvent(player, GameEvent.FLUID_PICKUP, pos);
                }
                return level.isClientSide() ? InteractionResult.SUCCESS : InteractionResult.SUCCESS_SERVER;
            }
        }

        // 2. Lava cauldron -> ONLY glass_bottle_large empties cauldron into full 4/4 lava_bottle_large
        if (state.is(Blocks.LAVA_CAULDRON) && stack.is(ModItems.GLASS_BOTTLE_LARGE.get())) {
            Item filledItem = ModItems.LAVA_BOTTLE_LARGE.get();
            if (filledItem instanceof MultiUseFluidBottleItem lavaBottle) {
                if (!level.isClientSide()) {
                    ItemStack filled = createFilled(stack, lavaBottle, Math.min(4, lavaBottle.getMaxSips(stack)));
                    replaceOneOrGive(player, hand, stack, filled);
                    level.setBlockAndUpdate(pos, Blocks.CAULDRON.defaultBlockState());
                    level.playSound(null, pos, SoundEvents.BUCKET_FILL_LAVA, SoundSource.BLOCKS, 1.0F, 1.0F);
                    level.gameEvent(player, GameEvent.FLUID_PICKUP, pos);
                }
                return level.isClientSide() ? InteractionResult.SUCCESS : InteractionResult.SUCCESS_SERVER;
            }
        }

        // Return null so CauldronManager still handles brewed/dyed/ingredient cauldrons cleanly
        return null;
    }

    private InteractionResult handleCauldronInteraction(
            Level level,
            BlockPos pos,
            BlockState state,
            Player player,
            InteractionHand hand,
            ItemStack stack
    ) {
        boolean sneaking = player.isShiftKeyDown();
        int sips = getSipsLeft(stack);

        // ── Empty cauldron ────────────────────────────────────────────────────
        if (state.is(Blocks.CAULDRON)) {
            if (!sneaking) {
                // Uniform rule: plain RMB on an empty cauldron does NOT pour and does NOT drink
                return InteractionResult.FAIL;
            }
            if (fluidKind == FluidKind.WATER && sips > 0) {
                if (!level.isClientSide()) {
                    level.setBlockAndUpdate(pos, Blocks.WATER_CAULDRON.defaultBlockState().setValue(LayeredCauldronBlock.LEVEL, 1));
                    consumeOneSip(player, hand, stack);
                    player.awardStat(Stats.ITEM_USED.get(this));
                    level.playSound(null, pos, SoundEvents.BOTTLE_EMPTY, SoundSource.BLOCKS, 1.0F, 1.0F);
                    level.gameEvent(player, GameEvent.FLUID_PLACE, pos);
                }
                return level.isClientSide() ? InteractionResult.SUCCESS : InteractionResult.SUCCESS_SERVER;
            }
            if (fluidKind == FluidKind.LAVA) {
                if (maxSips == 4 && sips >= 4) {
                    if (!level.isClientSide()) {
                        level.setBlockAndUpdate(pos, Blocks.LAVA_CAULDRON.defaultBlockState());
                        consumeSips(player, hand, stack, 4);
                        player.awardStat(Stats.ITEM_USED.get(this));
                        level.playSound(null, pos, SoundEvents.BUCKET_EMPTY_LAVA, SoundSource.BLOCKS, 1.0F, 1.0F);
                        level.gameEvent(player, GameEvent.FLUID_PLACE, pos);
                    }
                    return level.isClientSide() ? InteractionResult.SUCCESS : InteractionResult.SUCCESS_SERVER;
                }
                if (!level.isClientSide()) {
                    level.levelEvent(1001, pos, 0);
                }
                return InteractionResult.FAIL;
            }
            // Honey / milk cannot be poured into an empty cauldron (and must not spill beside it)
            return InteractionResult.FAIL;
        }

        // ── Water cauldron ────────────────────────────────────────────────────
        if (state.is(Blocks.WATER_CAULDRON)) {
            int currentLevel = state.getValue(LayeredCauldronBlock.LEVEL);
            if (sneaking) {
                if (fluidKind == FluidKind.WATER) {
                    if (sips <= 0 || currentLevel >= 3 || !canPourWaterIntoCauldron(level, pos)) {
                        return InteractionResult.FAIL;
                    }
                    if (level instanceof ServerLevel serverLevel) {
                        serverLevel.setBlockAndUpdate(pos, state.setValue(LayeredCauldronBlock.LEVEL, currentLevel + 1));
                        CauldronWorldSavedData data = CauldronWorldSavedData.get(serverLevel);
                        CauldronState cauldron = data.getValid(serverLevel, pos);
                        if (cauldron != null) {
                            cauldron.coolHeat(1);
                            data.markUpdated(serverLevel, pos);
                        }
                        consumeOneSip(player, hand, stack);
                        player.awardStat(Stats.ITEM_USED.get(this));
                        serverLevel.playSound(null, pos, SoundEvents.BOTTLE_EMPTY, SoundSource.BLOCKS, 1.0F, 1.0F);
                        serverLevel.gameEvent(player, GameEvent.FLUID_PLACE, pos);
                    }
                    return level.isClientSide() ? InteractionResult.SUCCESS : InteractionResult.SUCCESS_SERVER;
                }
                if (fluidKind == FluidKind.LAVA) {
                    if (level instanceof ServerLevel serverLevel) {
                        serverLevel.playSound(null, pos, SoundEvents.LAVA_EXTINGUISH, SoundSource.BLOCKS, 0.7F, 1.2F);
                        serverLevel.sendParticles(
                                ParticleTypes.SMOKE,
                                pos.getX() + 0.5, pos.getY() + 0.9, pos.getZ() + 0.5,
                                8, 0.2, 0.1, 0.2, 0.02
                        );
                    }
                    return level.isClientSide() ? InteractionResult.SUCCESS : InteractionResult.SUCCESS_SERVER;
                }
                return InteractionResult.FAIL;
            }

            // Plain RMB -> scoop 1 level from a plain water cauldron
            if (fluidKind == FluidKind.WATER && sips < getMaxSips(stack) && isPlainWaterCauldron(level, pos)) {
                if (level instanceof ServerLevel serverLevel) {
                    setSipsLeft(stack, sips + 1);
                    CauldronManager.lowerCauldronLevel(serverLevel, pos, CauldronWorldSavedData.get(serverLevel));
                    serverLevel.playSound(null, pos, SoundEvents.BOTTLE_FILL, SoundSource.BLOCKS, 1.0F, 1.0F);
                    serverLevel.gameEvent(player, GameEvent.FLUID_PICKUP, pos);
                }
                return level.isClientSide() ? InteractionResult.SUCCESS : InteractionResult.SUCCESS_SERVER;
            }
            // Protect brewed/dyed/ingredient cauldrons and prevent accidental drinking
            return InteractionResult.FAIL;
        }

        // ── Lava / powder snow cauldrons ──────────────────────────────────────
        return InteractionResult.FAIL;
    }

    private static InteractionResult tryEmptyFlaskBlockInteraction(
            Level level,
            BlockPos pos,
            BlockState state,
            Player player,
            InteractionHand hand,
            ItemStack stack
    ) {
        if (isCauldronBlock(state)) {
            InteractionResult cauldronResult = tryEmptyFlaskCauldronInteraction(level, pos, state, player, hand, stack);
            return cauldronResult != null ? cauldronResult : InteractionResult.PASS;
        }

        // Full beehive / bee nest -> collect 1 sip into honey_bottle_*
        if (state.getBlock() instanceof BeehiveBlock beehive
                && state.getValue(BeehiveBlock.HONEY_LEVEL) >= BeehiveBlock.MAX_HONEY_LEVELS) {
            Item filledItem = getHoneyBottleFor(stack.getItem());
            if (filledItem instanceof MultiUseFluidBottleItem honeyBottle) {
                if (!level.isClientSide()) {
                    ItemStack filled = createFilled(stack, honeyBottle, 1);
                    replaceOneOrGive(player, hand, stack, filled);
                    harvestBeehive(level, pos, state, beehive, player);
                }
                return level.isClientSide() ? InteractionResult.SUCCESS : InteractionResult.SUCCESS_SERVER;
            }
        }

        return InteractionResult.PASS;
    }

    private InteractionResult tryPlaceFullLargeBottle(
            UseOnContext context,
            Level level,
            Player player,
            InteractionHand hand,
            ItemStack stack
    ) {
        if (maxSips != 4 || getSipsLeft(stack) < 4) {
            // Do not consume sips and do not start drinking while sneaking over a block
            return InteractionResult.FAIL;
        }
        return switch (fluidKind) {
            case WATER -> tryPlaceWaterSource(context, level, player, hand, stack);
            case LAVA -> tryPlaceLavaSource(context, level, player, hand, stack);
            case HONEY -> tryPlaceHoneyBlock(context, level, player, hand, stack);
            case MILK -> InteractionResult.FAIL;
        };
    }

    private InteractionResult tryPlaceWaterSource(
            UseOnContext context,
            Level level,
            Player player,
            InteractionHand hand,
            ItemStack stack
    ) {
        BlockPos hitPos = context.getClickedPos();
        Direction face = context.getClickedFace();
        BlockState hitState = level.getBlockState(hitPos);

        BlockPos targetPos;
        BlockState targetState;
        LiquidBlockContainer waterlogTarget = null;
        FluidState waterState = Fluids.WATER.getSource();

        if (hitState.getBlock() instanceof LiquidBlockContainer container
                && container.canPlaceLiquid(player, level, hitPos, hitState, waterState)) {
            targetPos = hitPos;
            targetState = hitState;
            waterlogTarget = container;
        } else if (hitState.isAir() || hitState.canBeReplaced(Fluids.WATER)) {
            targetPos = hitPos;
            targetState = hitState;
        } else {
            targetPos = hitPos.relative(face);
            targetState = level.getBlockState(targetPos);
            if (targetState.getBlock() instanceof LiquidBlockContainer container
                    && container.canPlaceLiquid(player, level, targetPos, targetState, waterState)) {
                waterlogTarget = container;
            } else if (!(targetState.isAir() || targetState.canBeReplaced(Fluids.WATER))) {
                return InteractionResult.FAIL;
            }
        }

        if (!level.mayInteract(player, targetPos) || !player.mayUseItemAt(targetPos, face, stack)) {
            return InteractionResult.FAIL;
        }

        if (level instanceof ServerLevel serverLevel) {
            if (serverLevel.environmentAttributes().getValue(EnvironmentAttributes.WATER_EVAPORATES, targetPos)) {
                serverLevel.playSound(
                        null, targetPos, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS,
                        0.5F, 2.6F + (serverLevel.getRandom().nextFloat() - serverLevel.getRandom().nextFloat()) * 0.8F
                );
                serverLevel.sendParticles(
                        ParticleTypes.LARGE_SMOKE,
                        targetPos.getX() + 0.5, targetPos.getY() + 0.5, targetPos.getZ() + 0.5,
                        8, 0.3, 0.3, 0.3, 0.0
                );
            } else if (waterlogTarget != null) {
                waterlogTarget.placeLiquid(serverLevel, targetPos, targetState, waterState);
                serverLevel.playSound(null, targetPos, SoundEvents.BUCKET_EMPTY, SoundSource.BLOCKS, 1.0F, 1.0F);
                serverLevel.gameEvent(player, GameEvent.FLUID_PLACE, targetPos);
            } else {
                if (!targetState.isAir() && targetState.getFluidState().isEmpty()) {
                    serverLevel.destroyBlock(targetPos, true);
                }
                if (!serverLevel.setBlock(targetPos, Blocks.WATER.defaultBlockState(), 11)) {
                    return InteractionResult.FAIL;
                }
                serverLevel.playSound(null, targetPos, SoundEvents.BUCKET_EMPTY, SoundSource.BLOCKS, 1.0F, 1.0F);
                serverLevel.gameEvent(player, GameEvent.FLUID_PLACE, targetPos);
            }
            consumeSips(player, hand, stack, 4);
            player.awardStat(Stats.ITEM_USED.get(this));
        }
        return level.isClientSide() ? InteractionResult.SUCCESS : InteractionResult.SUCCESS_SERVER;
    }

    private InteractionResult tryPlaceLavaSource(
            UseOnContext context,
            Level level,
            Player player,
            InteractionHand hand,
            ItemStack stack
    ) {
        BlockPos hitPos = context.getClickedPos();
        Direction face = context.getClickedFace();
        BlockState hitState = level.getBlockState(hitPos);

        BlockPos targetPos = (hitState.isAir() || hitState.canBeReplaced(Fluids.LAVA))
                ? hitPos
                : hitPos.relative(face);
        BlockState targetState = level.getBlockState(targetPos);

        if (!(targetState.isAir() || targetState.canBeReplaced(Fluids.LAVA))) {
            return InteractionResult.FAIL;
        }
        if (!level.mayInteract(player, targetPos) || !player.mayUseItemAt(targetPos, face, stack)) {
            return InteractionResult.FAIL;
        }

        if (level instanceof ServerLevel serverLevel) {
            if (!targetState.isAir() && targetState.getFluidState().isEmpty()) {
                serverLevel.destroyBlock(targetPos, true);
            }
            if (!serverLevel.setBlock(targetPos, Blocks.LAVA.defaultBlockState(), 11)) {
                return InteractionResult.FAIL;
            }
            serverLevel.playSound(null, targetPos, SoundEvents.BUCKET_EMPTY_LAVA, SoundSource.BLOCKS, 1.0F, 1.0F);
            serverLevel.gameEvent(player, GameEvent.FLUID_PLACE, targetPos);
            consumeSips(player, hand, stack, 4);
            player.awardStat(Stats.ITEM_USED.get(this));
        }
        return level.isClientSide() ? InteractionResult.SUCCESS : InteractionResult.SUCCESS_SERVER;
    }

    private InteractionResult tryPlaceHoneyBlock(
            UseOnContext context,
            Level level,
            Player player,
            InteractionHand hand,
            ItemStack stack
    ) {
        BlockPlaceContext placeContext = new BlockPlaceContext(context);
        if (!placeContext.canPlace()) {
            return InteractionResult.FAIL;
        }
        BlockPos placePos = placeContext.getClickedPos();
        Direction face = context.getClickedFace();
        if (!level.mayInteract(player, placePos) || !player.mayUseItemAt(placePos, face, stack)) {
            return InteractionResult.FAIL;
        }
        BlockState honeyState = Blocks.HONEY_BLOCK.defaultBlockState();
        if (!level.isUnobstructed(honeyState, placePos, CollisionContext.of(player))) {
            return InteractionResult.FAIL;
        }

        if (!level.isClientSide()) {
            if (!level.setBlock(placePos, honeyState, 11)) {
                return InteractionResult.FAIL;
            }
            BlockSoundSet soundSet = honeyState.getSounds(level);
            soundSet.placeSound().ifPresent(sound -> level.playSound(
                    null, placePos, sound.value(), SoundSource.BLOCKS,
                    (soundSet.volume() + 1.0F) / 2.0F, soundSet.pitch() * 0.8F
            ));
            level.gameEvent(GameEvent.BLOCK_PLACE, placePos, GameEvent.Context.of(player, honeyState));
            consumeSips(player, hand, stack, 4);
            player.awardStat(Stats.ITEM_USED.get(this));
        }
        return level.isClientSide() ? InteractionResult.SUCCESS : InteractionResult.SUCCESS_SERVER;
    }

    private InteractionResult handleWaterWorldUseOn(
            Level level,
            BlockPos pos,
            BlockState state,
            Player player,
            InteractionHand hand,
            ItemStack stack
    ) {
        // Dirt -> Mud (vanilla water bottle parity)
        if (state.is(Blocks.DIRT) || state.is(Blocks.COARSE_DIRT) || state.is(Blocks.ROOTED_DIRT)) {
            if (level instanceof ServerLevel serverLevel) {
                serverLevel.setBlockAndUpdate(pos, Blocks.MUD.defaultBlockState());
                consumeOneSip(player, hand, stack);
                serverLevel.playSound(null, pos, SoundEvents.GENERIC_SPLASH, SoundSource.BLOCKS, 1.0F, 1.0F);
                serverLevel.sendParticles(
                        ParticleTypes.SPLASH,
                        pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5,
                        5, 0.25, 0.1, 0.25, 0.05
                );
                serverLevel.gameEvent(player, GameEvent.FLUID_PLACE, pos);
            }
            return level.isClientSide() ? InteractionResult.SUCCESS : InteractionResult.SUCCESS_SERVER;
        }

        return InteractionResult.PASS;
    }

    private InteractionResult handleHoneyBlockInteraction(
            Level level,
            BlockPos pos,
            BlockState state,
            Player player,
            InteractionHand hand,
            ItemStack stack
    ) {
        if (getSipsLeft(stack) < getMaxSips(stack)
                && state.getBlock() instanceof BeehiveBlock beehive
                && state.getValue(BeehiveBlock.HONEY_LEVEL) >= BeehiveBlock.MAX_HONEY_LEVELS) {
            if (!level.isClientSide()) {
                setSipsLeft(stack, getSipsLeft(stack) + 1);
                harvestBeehive(level, pos, state, beehive, player);
            }
            return level.isClientSide() ? InteractionResult.SUCCESS : InteractionResult.SUCCESS_SERVER;
        }
        return InteractionResult.PASS;
    }

    public void consumeOneSip(Player player, InteractionHand hand, ItemStack stack) {
        consumeSips(player, hand, stack, 1);
    }

    public void consumeSips(Player player, InteractionHand hand, ItemStack stack, int amount) {
        if (player.getAbilities().instabuild || amount <= 0) {
            return;
        }
        int remaining = getSipsLeft(stack) - amount;
        if (remaining <= 0) {
            ItemStack empty = BottleEnchantmentHelper.copyPreservedComponents(stack, new ItemStack(emptyBottle.get()));
            player.setItemInHand(hand, empty);
        } else {
            setSipsLeft(stack, remaining);
        }
    }

    private static void harvestBeehive(
            Level level,
            BlockPos pos,
            BlockState state,
            BeehiveBlock beehive,
            Player player
    ) {
        level.playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.BOTTLE_FILL, SoundSource.BLOCKS, 1.0F, 1.0F);
        level.gameEvent(player, GameEvent.FLUID_PICKUP, pos);
        if (!CampfireBlock.isSmokeyPos(level, pos) && !player.getAbilities().instabuild) {
            beehive.releaseBeesAndResetHoneyLevel(level, state, pos, player, BeehiveBlockEntity.BeeReleaseStatus.EMERGENCY);
        } else {
            beehive.resetHoneyLevel(level, state, pos);
        }
    }

    private static boolean isPlainWaterCauldron(Level level, BlockPos pos) {
        if (level.isClientSide()) {
            CauldronVisualState visual = ClientCauldronCache.get(level.dimension().identifier(), pos);
            return visual == null || (!visual.hasBrewedEffects() && !visual.hasLoadedDye() && visual.ingredientCount() == 0);
        }
        if (!(level instanceof ServerLevel serverLevel)) {
            return false;
        }
        CauldronState cauldron = CauldronWorldSavedData.get(serverLevel).getValid(serverLevel, pos);
        return cauldron == null || (cauldron.getActiveEffects().isEmpty()
                && !cauldron.isBrewCompleted()
                && !cauldron.hasPumpedPotion()
                && !cauldron.hasLoadedDye()
                && cauldron.getIngredientCount() == 0);
    }

    private static boolean canPourWaterIntoCauldron(Level level, BlockPos pos) {
        if (level.isClientSide()) {
            CauldronVisualState visual = ClientCauldronCache.get(level.dimension().identifier(), pos);
            return visual == null || (!visual.hasBrewedEffects() && !visual.hasLoadedDye());
        }
        if (!(level instanceof ServerLevel serverLevel)) {
            return false;
        }
        CauldronState cauldron = CauldronWorldSavedData.get(serverLevel).getValid(serverLevel, pos);
        return cauldron == null || (cauldron.getActiveEffects().isEmpty()
                && !cauldron.isBrewCompleted()
                && !cauldron.hasPumpedPotion()
                && !cauldron.hasLoadedDye());
    }

    public static ItemStack createFilledStack(MultiUseFluidBottleItem item, int sips) {
        return createFilled(ItemStack.EMPTY, item, sips);
    }

    public static ItemStack createFilledStack(ItemStack source, MultiUseFluidBottleItem item, int sips) {
        return createFilled(source, item, sips);
    }

    public static @Nullable Item getFilledBottleFor(Item emptyFlask, FluidKind kind) {
        return switch (kind) {
            case WATER -> getWaterBottleFor(emptyFlask);
            case HONEY -> getHoneyBottleFor(emptyFlask);
            case MILK -> getMilkBottleFor(emptyFlask);
            case LAVA -> emptyFlask == ModItems.GLASS_BOTTLE_LARGE.get() ? ModItems.LAVA_BOTTLE_LARGE.get() : null;
        };
    }

    private static ItemStack createFilled(ItemStack source, MultiUseFluidBottleItem item, int sips) {
        ItemStack stack = new ItemStack(item);
        BottleEnchantmentHelper.copyPreservedComponents(source, stack);
        item.setSipsLeft(stack, sips);
        return stack;
    }

    private static ItemStack replaceOneOrGive(Player player, InteractionHand hand, ItemStack input, ItemStack output) {
        if (player.getAbilities().instabuild) {
            if (!player.getInventory().add(output)) {
                player.drop(output, false, Prediction.SERVER_ONLY);
            }
            return input;
        }
        input.shrink(1);
        if (input.isEmpty()) {
            player.setItemInHand(hand, output);
            return output;
        }
        if (!player.getInventory().add(output)) {
            player.drop(output, false, Prediction.SERVER_ONLY);
        }
        return input;
    }

    private static @Nullable Item getWaterBottleFor(Item emptyFlask) {
        if (emptyFlask == ModItems.GLASS_BOTTLE_SMALL.get()) return ModItems.WATER_BOTTLE_SMALL.get();
        if (emptyFlask == ModItems.GLASS_BOTTLE_MEDIUM.get()) return ModItems.WATER_BOTTLE_MEDIUM.get();
        if (emptyFlask == ModItems.GLASS_BOTTLE_LARGE.get()) return ModItems.WATER_BOTTLE_LARGE.get();
        return null;
    }

    private static @Nullable Item getHoneyBottleFor(Item emptyFlask) {
        if (emptyFlask == ModItems.GLASS_BOTTLE_SMALL.get()) return ModItems.HONEY_BOTTLE_SMALL.get();
        if (emptyFlask == ModItems.GLASS_BOTTLE_MEDIUM.get()) return ModItems.HONEY_BOTTLE_MEDIUM.get();
        if (emptyFlask == ModItems.GLASS_BOTTLE_LARGE.get()) return ModItems.HONEY_BOTTLE_LARGE.get();
        return null;
    }

    private static @Nullable Item getMilkBottleFor(Item emptyFlask) {
        if (emptyFlask == ModItems.GLASS_BOTTLE_SMALL.get()) return ModItems.MILK_BOTTLE_SMALL.get();
        if (emptyFlask == ModItems.GLASS_BOTTLE_MEDIUM.get()) return ModItems.MILK_BOTTLE_MEDIUM.get();
        if (emptyFlask == ModItems.GLASS_BOTTLE_LARGE.get()) return ModItems.MILK_BOTTLE_LARGE.get();
        return null;
    }

    public static EventResult onInteractEntity(Player player, Entity entity, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (stack.isEmpty()) {
            return EventResult.pass();
        }
        SoundEvent milkSound;
        if (entity instanceof AbstractCow cow && !cow.isBaby()) {
            milkSound = SoundEvents.COW_MILK;
        } else if (entity instanceof Goat goat && !goat.isBaby()) {
            milkSound = goat.isScreamingGoat() ? SoundEvents.GOAT_SCREAMING_MILK : SoundEvents.GOAT_MILK;
        } else {
            return EventResult.pass();
        }

        if (PotionStackAdapter.isEmptyMultiUseBottle(stack)) {
            Item filledItem = getMilkBottleFor(stack.getItem());
            if (filledItem instanceof MultiUseFluidBottleItem milkBottle) {
                player.playSound(milkSound, 1.0F, 1.0F);
                if (!player.level().isClientSide()) {
                    replaceOneOrGive(player, hand, stack, createFilled(stack, milkBottle, milkBottle.getMaxSips(stack)));
                }
                return EventResult.interruptTrue();
            }
        } else if (stack.getItem() instanceof MultiUseFluidBottleItem fluidBottle
                && fluidBottle.getFluidKind() == FluidKind.MILK
                && fluidBottle.getSipsLeft(stack) < fluidBottle.getMaxSips(stack)) {
            player.playSound(milkSound, 1.0F, 1.0F);
            if (!player.level().isClientSide()) {
                fluidBottle.setSipsLeft(stack, fluidBottle.getMaxSips(stack));
            }
            return EventResult.interruptTrue();
        }

        return EventResult.pass();
    }

    private static boolean milkCureChecked = false;
    private static @Nullable Method neoForgeRemoveEffectsCuredBy = null;
    private static @Nullable Object neoForgeMilkCure = null;

    private static void clearMilkEffects(LivingEntity entity) {
        if (!milkCureChecked) {
            milkCureChecked = true;
            try {
                Class<?> curesClass = Class.forName("net.neoforged.neoforge.common.EffectCures");
                Class<?> cureClass = Class.forName("net.neoforged.neoforge.common.EffectCure");
                Field milkField = curesClass.getField("MILK");
                neoForgeMilkCure = milkField.get(null);
                neoForgeRemoveEffectsCuredBy = LivingEntity.class.getMethod("removeEffectsCuredBy", cureClass);
            } catch (Throwable ignored) {
                neoForgeMilkCure = null;
                neoForgeRemoveEffectsCuredBy = null;
            }
        }
        if (neoForgeRemoveEffectsCuredBy != null && neoForgeMilkCure != null) {
            try {
                neoForgeRemoveEffectsCuredBy.invoke(entity, neoForgeMilkCure);
                return;
            } catch (Throwable ignored) {
                // fall through to vanilla removeAllEffects
            }
        }
        entity.removeAllEffects();
    }
}
