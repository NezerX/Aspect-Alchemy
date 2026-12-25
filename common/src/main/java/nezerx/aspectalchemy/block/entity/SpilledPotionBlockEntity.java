package nezerx.aspectalchemy.block.entity;

import com.mojang.serialization.Codec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ColorParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.AbstractSkullBlock;
import net.minecraft.world.level.block.BambooStalkBlock;
import net.minecraft.world.level.block.BaseRailBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BushBlock;
import net.minecraft.world.level.block.ButtonBlock;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.block.CandleCakeBlock;
import net.minecraft.world.level.block.CarpetBlock;
import net.minecraft.world.level.block.CocoaBlock;
import net.minecraft.world.level.block.DiodeBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.EndGatewayBlock;
import net.minecraft.world.level.block.EndPortalBlock;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.NetherPortalBlock;
import net.minecraft.world.level.block.RedStoneWireBlock;
import net.minecraft.world.level.block.SignBlock;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.SugarCaneBlock;
import net.minecraft.world.level.block.TorchBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.TripWireBlock;
import net.minecraft.world.level.block.TripWireHookBlock;
import net.minecraft.world.level.block.WebBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.level.material.PushReaction;
import nezerx.aspectalchemy.alchemy.AlchemyConstants;
import nezerx.aspectalchemy.alchemy.DyeMixer;
import nezerx.aspectalchemy.block.SpilledPotionBlock;
import nezerx.aspectalchemy.init.ModBlockEntities;
import nezerx.aspectalchemy.init.ModBlocks;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

public class SpilledPotionBlockEntity extends BlockEntity {
    public static final int MAX_FALL_DEPTH = 6;
    public static final int SLOPE_FIND_DISTANCE = 4;
    public static final int SPREAD_INTERVAL_TICKS = 4;
    public static final int PEAK_HOLD_TICKS = 22;
    public static final int DRAIN_INTERVAL_TICKS = 4;
    public static final int MAX_LIFETIME_TICKS = 120;

    private static final int NO_SLOPE_FOUND = SLOPE_FIND_DISTANCE + 1;
    private static final Codec<List<MobEffectInstance>> EFFECTS_CODEC = MobEffectInstance.CODEC.listOf();
    private static final String[] DYEABLE_SUFFIXES = new String[]{
            "_wool",
            "_carpet",
            "_concrete_powder",
            "_concrete",
            "_stained_glass_pane",
            "_stained_glass",
            "_terracotta",
            "_candle"
    };

    private int color = AlchemyConstants.DEFAULT_WATER_COLOR;
    private List<MobEffectInstance> effects = List.of();
    private int age = 0;
    private int recedeTick = 0;
    private boolean isSource = false;
    private boolean receding = false;
    private boolean hasSpread = false;
    private int spreadDepth = 0;
    private int fallDepth = MAX_FALL_DEPTH;
    private boolean falling = false;
    private boolean dyeSpill = false;
    private boolean hasStained = false;

    private final Map<UUID, Long> lastEffectTick = new HashMap<>();
    private final Set<UUID> appliedInstant = new HashSet<>();

    public SpilledPotionBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.SPILLED_POTION.get(), pos, state);
    }

    public void initializeAsSource(
            int color,
            List<MobEffectInstance> effects,
            int spreadDepth,
            int fallDepth,
            boolean falling,
            boolean dyeSpill,
            int initialAge
    ) {
        initialize(color, effects, spreadDepth, fallDepth, falling, dyeSpill, initialAge);
        this.isSource = true;
        syncToClients();
    }

    public void initialize(int color, List<MobEffectInstance> effects, int spreadDepth, int initialAge) {
        initialize(color, effects, spreadDepth, MAX_FALL_DEPTH, false, false, initialAge);
    }

    public void initialize(
            int color,
            List<MobEffectInstance> effects,
            int spreadDepth,
            int fallDepth,
            boolean falling,
            int initialAge
    ) {
        initialize(color, effects, spreadDepth, fallDepth, falling, false, initialAge);
    }

    public void initialize(
            int color,
            List<MobEffectInstance> effects,
            int spreadDepth,
            int fallDepth,
            boolean falling,
            boolean dyeSpill,
            int initialAge
    ) {
        this.color = color & 0x00FFFFFF;
        if (effects == null || effects.isEmpty()) {
            this.effects = List.of();
        } else {
            List<MobEffectInstance> copy = new ArrayList<>(effects.size());
            for (MobEffectInstance eff : effects) {
                copy.add(new MobEffectInstance(eff));
            }
            this.effects = List.copyOf(copy);
        }
        this.spreadDepth = Math.max(0, spreadDepth);
        this.fallDepth = Math.max(0, fallDepth);
        this.falling = falling;
        this.dyeSpill = dyeSpill;
        this.hasStained = false;
        this.isSource = false;
        this.age = Math.max(0, initialAge);
        this.recedeTick = 0;
        this.receding = false;
        this.hasSpread = false;
        syncToClients();
    }

    public int getColor() {
        return color;
    }

    public List<MobEffectInstance> getEffects() {
        return effects;
    }

    public void tryApplyEffects(ServerLevel level, LivingEntity entity) {
        if (effects.isEmpty()) {
            return;
        }
        UUID id = entity.getUUID();
        long now = level.getGameTime();
        Long last = lastEffectTick.get(id);
        if (last != null && now - last < 20L) {
            return;
        }
        lastEffectTick.put(id, now);

        for (MobEffectInstance eff : effects) {
            if (eff.getEffect().value().isInstantenous()) {
                if (appliedInstant.add(id)) {
                    eff.getEffect().value().applyInstantenousEffect(null, null, entity, 0, 0.5D);
                }
            } else {
                int duration = Math.max(40, Math.min(100, eff.getDuration() / 6));
                int amplifier = Math.max(0, eff.getAmplifier() - 1);
                entity.addEffect(new MobEffectInstance(eff.getEffect(), duration, amplifier, false, true, true));
            }
        }
    }

    public static void tick(Level level, BlockPos pos, BlockState state, SpilledPotionBlockEntity be) {
        if (level.isClientSide || !(level instanceof ServerLevel serverLevel)) {
            return;
        }
        if (!(state.getBlock() instanceof SpilledPotionBlock)) {
            return;
        }

        be.age++;
        int currentLevel = state.getValue(SpilledPotionBlock.LEVEL);
        boolean isFalling = state.getValue(SpilledPotionBlock.FALLING);
        be.falling = isFalling;

        // Dye-only spill: stain adjacent stateless dyeable blocks once
        if (be.dyeSpill && !be.hasStained) {
            be.hasStained = true;
            be.stainAdjacentBlocks(serverLevel, pos);
            be.setChanged();
        }

        // Priority flow phase (vanilla-like cadence)
        if (!be.receding && !be.hasSpread && be.age >= SPREAD_INTERVAL_TICKS) {
            be.hasSpread = true;
            be.flowDownOrSpread(serverLevel, pos, currentLevel, isFalling);
            be.setChanged();
        }

        // Recede / drying phase
        boolean shouldRecede;
        if (be.age >= MAX_LIFETIME_TICKS) {
            shouldRecede = true;
        } else if (be.isSource) {
            shouldRecede = be.age >= PEAK_HOLD_TICKS;
        } else if (isFalling) {
            BlockPos above = pos.above();
            shouldRecede = serverLevel.isLoaded(above)
                    && !serverLevel.getBlockState(above).is(ModBlocks.SPILLED_POTION.get());
        } else {
            shouldRecede = (be.hasSpread || be.age >= PEAK_HOLD_TICKS)
                    && !isBeingFed(serverLevel, pos, currentLevel);
        }

        if (!shouldRecede) {
            return;
        }
        if (!be.receding) {
            be.receding = true;
            be.recedeTick = 0;
            be.setChanged();
        }

        // Step down smoothly on DRAIN_INTERVAL_TICKS; falling columns drain faster top-down
        boolean doDrainStep = (be.recedeTick % DRAIN_INTERVAL_TICKS) == 0;
        be.recedeTick++;
        if (!doDrainStep) {
            return;
        }

        if (isFalling && be.age < MAX_LIFETIME_TICKS) {
            BlockPos above = pos.above();
            if (serverLevel.isLoaded(above) && serverLevel.getBlockState(above).is(ModBlocks.SPILLED_POTION.get())) {
                return;
            }
            if (currentLevel <= 2) {
                serverLevel.removeBlock(pos, false);
            } else {
                serverLevel.setBlock(
                        pos,
                        state.setValue(SpilledPotionBlock.LEVEL, currentLevel - 2),
                        Block.UPDATE_ALL
                );
            }
            return;
        }

        if (currentLevel <= 1) {
            serverLevel.removeBlock(pos, false);
        } else {
            serverLevel.setBlock(
                    pos,
                    state.setValue(SpilledPotionBlock.LEVEL, currentLevel - 1),
                    Block.UPDATE_ALL
            );
        }
    }

    private static boolean isBeingFed(ServerLevel level, BlockPos pos, int currentLevel) {
        BlockPos above = pos.above();
        if (level.isLoaded(above) && level.getBlockState(above).is(ModBlocks.SPILLED_POTION.get())) {
            return true;
        }
        for (Direction dir : Direction.Plane.HORIZONTAL) {
            BlockPos neighbor = pos.relative(dir);
            if (!level.isLoaded(neighbor)) {
                continue;
            }
            BlockState ns = level.getBlockState(neighbor);
            if (!ns.is(ModBlocks.SPILLED_POTION.get())) {
                continue;
            }
            int nLevel = ns.getValue(SpilledPotionBlock.LEVEL);
            boolean nFalling = ns.getValue(SpilledPotionBlock.FALLING);
            if (nLevel > currentLevel || (nFalling && nLevel >= currentLevel)) {
                return true;
            }
        }
        return false;
    }

    private void flowDownOrSpread(ServerLevel level, BlockPos origin, int parentLevel, boolean isFalling) {
        boolean[] playedExtinguish = new boolean[]{false};

        // 1. Priority 1 — Downward: flow straight down into air/passable blocks (never fan out mid-air)
        BlockPos below = origin.below();
        if (level.isLoaded(below)) {
            BlockState belowState = level.getBlockState(below);
            if (belowState.is(ModBlocks.SPILLED_POTION.get()) && belowState.getValue(SpilledPotionBlock.FALLING)) {
                return;
            }
            if (tryPrepareSpillTarget(level, below, belowState, playedExtinguish)) {
                if (fallDepth > 0) {
                    placeChild(level, below, SpilledPotionBlock.MAX_LEVEL, spreadDepth, fallDepth - 1, true, 0);
                }
                return;
            }
        }

        // 2. Priority 2 — Resting on a non-passable surface: spread via nearest-slope pathfinding
        if (spreadDepth <= 0 || parentLevel <= 1) {
            return;
        }
        int childLevel = isFalling
                ? SpilledPotionBlock.MAX_LEVEL - 1
                : Math.max(1, parentLevel - 1);
        int childDepth = spreadDepth - 1;

        List<Direction> spreadDirs = getSpreadDirections(level, origin);
        for (Direction dir : spreadDirs) {
            BlockPos neighbor = origin.relative(dir);
            if (!level.isLoaded(neighbor)) {
                continue;
            }
            if (tryPrepareSpillTarget(level, neighbor, level.getBlockState(neighbor), playedExtinguish)) {
                placeChild(level, neighbor, childLevel, childDepth, MAX_FALL_DEPTH, false, 0);
            }
        }
    }

    /**
     * Vanilla {@code FlowingFluid#getSpread}-style direction selection:
     * picks the horizontal direction(s) with the shortest distance (up to {@link #SLOPE_FIND_DISTANCE})
     * to a drop-off hole; if no drop-off exists within range, spreads evenly to all passable sides.
     */
    private static List<Direction> getSpreadDirections(ServerLevel level, BlockPos origin) {
        int minDistance = NO_SLOPE_FOUND;
        Map<Direction, Integer> distances = new EnumMap<>(Direction.class);

        for (Direction dir : Direction.Plane.HORIZONTAL) {
            BlockPos neighbor = origin.relative(dir);
            if (!level.isLoaded(neighbor)) {
                continue;
            }
            BlockState neighborState = level.getBlockState(neighbor);
            if (!canFlowIntoReadOnly(neighborState)) {
                continue;
            }
            BlockPos neighborBelow = neighbor.below();
            int dist;
            if (level.isLoaded(neighborBelow) && canFlowIntoReadOnly(level.getBlockState(neighborBelow))) {
                dist = 0;
            } else {
                dist = getSlopeDistance(level, origin, neighbor);
            }
            distances.put(dir, dist);
            if (dist < minDistance) {
                minDistance = dist;
            }
        }

        List<Direction> result = new ArrayList<>(4);
        for (Map.Entry<Direction, Integer> entry : distances.entrySet()) {
            if (entry.getValue() == minDistance) {
                result.add(entry.getKey());
            }
        }
        return result;
    }

    private static int getSlopeDistance(ServerLevel level, BlockPos origin, BlockPos start) {
        Set<Long> visited = new HashSet<>();
        visited.add(origin.asLong());
        visited.add(start.asLong());
        Deque<BlockPos> queue = new ArrayDeque<>();
        Deque<Integer> depths = new ArrayDeque<>();
        queue.addLast(start);
        depths.addLast(0);

        while (!queue.isEmpty()) {
            BlockPos current = queue.removeFirst();
            int depth = depths.removeFirst();
            int nextDepth = depth + 1;
            if (nextDepth > SLOPE_FIND_DISTANCE) {
                continue;
            }
            for (Direction dir : Direction.Plane.HORIZONTAL) {
                BlockPos next = current.relative(dir);
                if (!visited.add(next.asLong())) {
                    continue;
                }
                if (!level.isLoaded(next)) {
                    continue;
                }
                BlockState nextState = level.getBlockState(next);
                if (!canFlowIntoReadOnly(nextState)) {
                    continue;
                }
                BlockPos nextBelow = next.below();
                if (level.isLoaded(nextBelow) && canFlowIntoReadOnly(level.getBlockState(nextBelow))) {
                    return nextDepth;
                }
                if (nextDepth < SLOPE_FIND_DISTANCE) {
                    queue.addLast(next);
                    depths.addLast(nextDepth);
                }
            }
        }
        return NO_SLOPE_FOUND;
    }

    /**
     * Read-only passability check matching {@link #tryPrepareSpillTarget} rules so pathfinding
     * never washes, breaks, or extinguishes blocks speculatively.
     */
    private static boolean canFlowIntoReadOnly(BlockState targetState) {
        if (targetState.isAir()) {
            return true;
        }
        if (isProtectedTarget(targetState)) {
            return false;
        }
        if (targetState.is(BlockTags.FIRE)) {
            return true;
        }
        Block block = targetState.getBlock();
        if (block instanceof CampfireBlock || block instanceof CandleBlock || block instanceof CandleCakeBlock) {
            return false;
        }
        return isWaterWashable(targetState, block);
    }

    private static boolean isProtectedTarget(BlockState targetState) {
        Block block = targetState.getBlock();
        // Never overwrite cauldrons, placed bottles, fluids, waterlogged blocks, or existing spills
        if (targetState.is(Blocks.CAULDRON)
                || targetState.is(Blocks.WATER_CAULDRON)
                || targetState.is(Blocks.LAVA_CAULDRON)
                || targetState.is(Blocks.POWDER_SNOW_CAULDRON)
                || targetState.is(ModBlocks.SPILLED_POTION.get())
                || targetState.is(ModBlocks.ASPECT_CAULDRON.get())
                || targetState.is(ModBlocks.ASPECT_EMPTY_CAULDRON.get())
                || targetState.is(ModBlocks.PLACED_BOTTLES.get())
                || !targetState.getFluidState().isEmpty()) {
            return true;
        }
        // Protect doors, signs, ladders, portals
        if (block instanceof DoorBlock
                || block instanceof TrapDoorBlock
                || block instanceof SignBlock
                || block instanceof LadderBlock
                || block instanceof NetherPortalBlock
                || block instanceof EndPortalBlock
                || block instanceof EndGatewayBlock) {
            return true;
        }
        // Protect arbitrary storage/machine BlockEntities except comparators/diodes and skulls/heads
        boolean isAllowedBlockEntity = block instanceof DiodeBlock || block instanceof AbstractSkullBlock;
        return targetState.hasBlockEntity() && !isAllowedBlockEntity;
    }

    public static boolean tryPrepareSpillTarget(ServerLevel level, BlockPos targetPos, BlockState targetState) {
        return tryPrepareSpillTarget(level, targetPos, targetState, new boolean[]{false});
    }

    private static boolean tryPrepareSpillTarget(
            ServerLevel level,
            BlockPos targetPos,
            BlockState targetState,
            boolean[] playedExtinguish
    ) {
        if (targetState.isAir()) {
            return true;
        }
        if (isProtectedTarget(targetState)) {
            return false;
        }
        Block block = targetState.getBlock();

        // Fire & Soul Fire: remove without drops, play extinguish + smoke puff
        if (targetState.is(BlockTags.FIRE)) {
            level.removeBlock(targetPos, false);
            spawnExtinguishEffects(level, targetPos, playedExtinguish);
            return true;
        }

        // Lit Campfires & Lit Candles: extinguish in place, do NOT replace or destroy
        if (block instanceof CampfireBlock || block instanceof CandleBlock || block instanceof CandleCakeBlock) {
            if (targetState.hasProperty(BlockStateProperties.LIT) && targetState.getValue(BlockStateProperties.LIT)) {
                level.setBlock(targetPos, targetState.setValue(BlockStateProperties.LIT, false), Block.UPDATE_ALL);
                level.levelEvent(null, 1009, targetPos, 0);
                level.sendParticles(
                        ParticleTypes.SMOKE,
                        targetPos.getX() + 0.5,
                        targetPos.getY() + 0.4,
                        targetPos.getZ() + 0.5,
                        5, 0.2, 0.15, 0.2, 0.01
                );
            }
            return false;
        }

        if (isWaterWashable(targetState, block)) {
            Block.dropResources(targetState, level, targetPos, level.getBlockEntity(targetPos));
            return true;
        }

        return false;
    }

    private static boolean isWaterWashable(BlockState state, Block block) {
        if (block instanceof TorchBlock
                || block instanceof RedStoneWireBlock
                || block instanceof DiodeBlock
                || block instanceof ButtonBlock
                || block instanceof LeverBlock
                || block instanceof BaseRailBlock
                || block instanceof BushBlock
                || block instanceof WebBlock
                || block instanceof CarpetBlock
                || block instanceof SnowLayerBlock
                || block instanceof TripWireBlock
                || block instanceof TripWireHookBlock
                || block instanceof AbstractSkullBlock
                || block instanceof SugarCaneBlock
                || block instanceof BambooStalkBlock
                || block instanceof CocoaBlock) {
            return true;
        }
        return state.getPistonPushReaction() == PushReaction.DESTROY;
    }

    private static void spawnExtinguishEffects(ServerLevel level, BlockPos pos, boolean[] playedExtinguish) {
        if (!playedExtinguish[0]) {
            playedExtinguish[0] = true;
            level.playSound(
                    null,
                    pos,
                    SoundEvents.FIRE_EXTINGUISH,
                    SoundSource.BLOCKS,
                    0.35F,
                    1.8F + level.random.nextFloat() * 0.6F
            );
        }
        level.sendParticles(
                ParticleTypes.SMOKE,
                pos.getX() + 0.5,
                pos.getY() + 0.25,
                pos.getZ() + 0.5,
                4, 0.2, 0.1, 0.2, 0.01
        );
    }

    private void placeChild(
            ServerLevel level,
            BlockPos targetPos,
            int childLevel,
            int childSpreadDepth,
            int childFallDepth,
            boolean childFalling,
            int initialAge
    ) {
        BlockState childState = ModBlocks.SPILLED_POTION.get().defaultBlockState()
                .setValue(SpilledPotionBlock.LEVEL, Math.clamp(childLevel, 1, SpilledPotionBlock.MAX_LEVEL))
                .setValue(SpilledPotionBlock.FALLING, childFalling);
        if (level.setBlock(targetPos, childState, Block.UPDATE_ALL)) {
            if (level.getBlockEntity(targetPos) instanceof SpilledPotionBlockEntity childBe) {
                childBe.initialize(color, effects, childSpreadDepth, childFallDepth, childFalling, dyeSpill, initialAge);
            }
        }
    }

    private void stainAdjacentBlocks(ServerLevel level, BlockPos origin) {
        DyeColor targetDye = DyeMixer.findNearestDyeColor(color);
        int argb = 0xFF000000 | (color & 0x00FFFFFF);
        ColorParticleOption dyeParticle = ColorParticleOption.create(ParticleTypes.ENTITY_EFFECT, argb);
        boolean playedSound = false;

        for (Direction dir : Direction.values()) {
            BlockPos adj = origin.relative(dir);
            if (!level.isLoaded(adj)) {
                continue;
            }
            BlockState adjState = level.getBlockState(adj);
            if (adjState.isAir() || adjState.hasBlockEntity() || adjState.getBlock() instanceof CandleCakeBlock) {
                continue;
            }
            BlockState recolored = findRecoloredBlockState(adjState, targetDye);
            if (recolored == null || recolored == adjState) {
                continue;
            }
            level.setBlock(adj, recolored, Block.UPDATE_ALL);
            if (!playedSound) {
                playedSound = true;
                level.playSound(null, adj, SoundEvents.DYE_USE, SoundSource.BLOCKS, 0.55F, 1.0F);
            }
            level.sendParticles(
                    dyeParticle,
                    adj.getX() + 0.5,
                    adj.getY() + 0.5,
                    adj.getZ() + 0.5,
                    5, 0.35, 0.35, 0.35, 0.02
            );
        }
    }

    private static @Nullable BlockState findRecoloredBlockState(BlockState current, DyeColor targetDye) {
        Block block = current.getBlock();
        ResourceLocation id = BuiltInRegistries.BLOCK.getKey(block);
        if (!"minecraft".equals(id.getNamespace())) {
            return null;
        }
        String path = id.getPath();
        String targetPrefix = targetDye.getName() + "_";

        String suffix = null;
        if ("terracotta".equals(path)) {
            suffix = "_terracotta";
        } else if ("candle".equals(path)) {
            suffix = "_candle";
        } else {
            for (String candidate : DYEABLE_SUFFIXES) {
                if (path.endsWith(candidate) && !path.endsWith("_glazed_terracotta")) {
                    suffix = candidate;
                    break;
                }
            }
        }
        if (suffix == null) {
            return null;
        }
        String newPath = targetPrefix + suffix.substring(1);
        if (path.equals(newPath)) {
            return null;
        }
        Optional<Block> targetOpt = BuiltInRegistries.BLOCK.getOptional(
                ResourceLocation.withDefaultNamespace(newPath)
        );
        if (targetOpt.isEmpty()) {
            return null;
        }
        BlockState next = targetOpt.get().defaultBlockState();
        next = copyPropertyIfPresent(current, next, BlockStateProperties.NORTH);
        next = copyPropertyIfPresent(current, next, BlockStateProperties.SOUTH);
        next = copyPropertyIfPresent(current, next, BlockStateProperties.EAST);
        next = copyPropertyIfPresent(current, next, BlockStateProperties.WEST);
        next = copyPropertyIfPresent(current, next, BlockStateProperties.WATERLOGGED);
        next = copyPropertyIfPresent(current, next, BlockStateProperties.CANDLES);
        next = copyPropertyIfPresent(current, next, BlockStateProperties.LIT);
        return next;
    }

    private static <T extends Comparable<T>> BlockState copyPropertyIfPresent(
            BlockState from,
            BlockState to,
            Property<T> property
    ) {
        if (from.hasProperty(property) && to.hasProperty(property)) {
            return to.setValue(property, from.getValue(property));
        }
        return to;
    }

    private void syncToClients() {
        setChanged();
        if (level != null && !level.isClientSide) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_ALL);
        }
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveWithoutMetadata(registries);
    }

    @Nullable
    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putInt("Color", color);
        tag.putInt("Age", age);
        tag.putInt("RecedeTick", recedeTick);
        tag.putBoolean("IsSource", isSource);
        tag.putBoolean("Receding", receding);
        tag.putBoolean("HasSpread", hasSpread);
        tag.putInt("SpreadDepth", spreadDepth);
        tag.putInt("FallDepth", fallDepth);
        tag.putBoolean("Falling", falling);
        tag.putBoolean("DyeSpill", dyeSpill);
        tag.putBoolean("HasStained", hasStained);
        if (!effects.isEmpty()) {
            EFFECTS_CODEC.encodeStart(registries.createSerializationContext(NbtOps.INSTANCE), effects)
                    .result()
                    .ifPresent(encoded -> tag.put("Effects", encoded));
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        color = tag.contains("Color") ? (tag.getInt("Color") & 0x00FFFFFF) : AlchemyConstants.DEFAULT_WATER_COLOR;
        age = tag.getInt("Age");
        recedeTick = tag.getInt("RecedeTick");
        isSource = tag.getBoolean("IsSource");
        receding = tag.getBoolean("Receding");
        hasSpread = tag.getBoolean("HasSpread");
        spreadDepth = tag.getInt("SpreadDepth");
        fallDepth = tag.contains("FallDepth") ? tag.getInt("FallDepth") : MAX_FALL_DEPTH;
        falling = tag.getBoolean("Falling");
        dyeSpill = tag.getBoolean("DyeSpill");
        hasStained = tag.getBoolean("HasStained");
        effects = List.of();
        if (tag.contains("Effects")) {
            EFFECTS_CODEC.parse(registries.createSerializationContext(NbtOps.INSTANCE), tag.get("Effects"))
                    .result()
                    .ifPresent(parsed -> effects = List.copyOf(parsed));
        }
    }
}
