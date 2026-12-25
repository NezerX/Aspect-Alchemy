package nezerx.aspectalchemy.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.SupportType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import nezerx.aspectalchemy.alchemy.PlacedBottlesBreakContext;
import nezerx.aspectalchemy.block.PlacedBottleLayout.SlotTransform;
import nezerx.aspectalchemy.block.entity.PlacedBottlesBlockEntity;
import nezerx.aspectalchemy.init.ModItems;
import org.jetbrains.annotations.Nullable;

public class PlacedBottlesBlock extends Block implements EntityBlock {
    public static final IntegerProperty LAVA_COUNT = IntegerProperty.create("lava_count", 0, 4);

    public enum BottleModelKind {
        VANILLA,
        SMALL,
        MEDIUM,
        LARGE
    }

    public static final float[][] QUADRANT_OFFSETS = new float[][]{
            {0.25f, 0.25f}, // 0: NW
            {0.75f, 0.25f}, // 1: NE
            {0.25f, 0.75f}, // 2: SW
            {0.75f, 0.75f}  // 3: SE
    };

    private static final VoxelShape FALLBACK_SHAPE = Block.box(4.0D, 0.0D, 4.0D, 12.0D, 8.0D, 12.0D);

    public PlacedBottlesBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(LAVA_COUNT, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(LAVA_COUNT);
    }

    public static int lightLevelFor(BlockState state) {
        int count = state.getValue(LAVA_COUNT);
        return count <= 0 ? 0 : Math.min(15, 11 + count); // 1->12, 2->13, 3->14, 4->15
    }

    public static @Nullable BottleModelKind getModelKind(ItemStack stack) {
        if (stack.isEmpty()) {
            return null;
        }
        Item item = stack.getItem();
        if (item == Items.GLASS_BOTTLE || item == Items.POTION || item == Items.HONEY_BOTTLE) {
            return BottleModelKind.VANILLA;
        }
        if (item == ModItems.GLASS_BOTTLE_SMALL.get()
                || item == ModItems.POTION_SMALL.get()
                || item == ModItems.WATER_BOTTLE_SMALL.get()
                || item == ModItems.HONEY_BOTTLE_SMALL.get()
                || item == ModItems.MILK_BOTTLE_SMALL.get()) {
            return BottleModelKind.SMALL;
        }
        if (item == ModItems.GLASS_BOTTLE_MEDIUM.get()
                || item == ModItems.POTION_MEDIUM.get()
                || item == ModItems.WATER_BOTTLE_MEDIUM.get()
                || item == ModItems.HONEY_BOTTLE_MEDIUM.get()
                || item == ModItems.MILK_BOTTLE_MEDIUM.get()) {
            return BottleModelKind.MEDIUM;
        }
        if (item == ModItems.GLASS_BOTTLE_LARGE.get()
                || item == ModItems.POTION_LARGE.get()
                || item == ModItems.WATER_BOTTLE_LARGE.get()
                || item == ModItems.HONEY_BOTTLE_LARGE.get()
                || item == ModItems.MILK_BOTTLE_LARGE.get()
                || item == ModItems.LAVA_BOTTLE_LARGE.get()) {
            return BottleModelKind.LARGE;
        }
        return null;
    }

    public static boolean isPlaceableBottle(ItemStack stack) {
        return getModelKind(stack) != null;
    }

    public static int quadrantFromLocal(float localX, float localZ) {
        int col = localX >= 0.5f ? 1 : 0;
        int row = localZ >= 0.5f ? 1 : 0;
        return row * 2 + col;
    }

    public static boolean canSupportBottles(LevelReader level, BlockPos pos) {
        BlockPos below = pos.below();
        return level.getBlockState(below).isFaceSturdy(level, below, Direction.UP, SupportType.CENTER);
    }

    private static VoxelShape bottleBoxFor(BottleModelKind kind, float centerX, float centerZ) {
        double halfPx = switch (kind) {
            case VANILLA -> 1.75;
            case SMALL -> 2.0;
            case MEDIUM -> 2.25;
            case LARGE -> 2.75;
        };
        double heightPx = switch (kind) {
            case VANILLA -> 6.2;
            case SMALL -> 8.2;
            case MEDIUM -> 8.2;
            case LARGE -> 9.0;
        };
        double minX = Math.max(0.0, centerX * 16.0 - halfPx);
        double maxX = Math.min(16.0, centerX * 16.0 + halfPx);
        double minZ = Math.max(0.0, centerZ * 16.0 - halfPx);
        double maxZ = Math.min(16.0, centerZ * 16.0 + halfPx);
        return Block.box(minX, 0.0D, minZ, maxX, heightPx, maxZ);
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        return canSupportBottles(level, pos);
    }

    @Override
    protected BlockState updateShape(
            BlockState state,
            Direction direction,
            BlockState neighborState,
            LevelAccessor level,
            BlockPos pos,
            BlockPos neighborPos
    ) {
        if (direction == Direction.DOWN && !state.canSurvive(level, pos)) {
            return Blocks.AIR.defaultBlockState();
        }
        return super.updateShape(state, direction, neighborState, level, pos, neighborPos);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        if (level.getBlockEntity(pos) instanceof PlacedBottlesBlockEntity be) {
            int[] occupied = be.getOccupiedSlotIndices();
            if (occupied.length > 0) {
                VoxelShape shape = Shapes.empty();
                for (int rank = 0; rank < occupied.length; rank++) {
                    int slot = occupied[rank];
                    BottleModelKind kind = getModelKind(be.getSlot(slot));
                    if (kind == null) continue;
                    SlotTransform tf = PlacedBottleLayout.getSlotTransform(pos, rank, occupied.length);
                    shape = Shapes.or(shape, bottleBoxFor(kind, tf.x(), tf.z()));
                }
                if (!shape.isEmpty()) {
                    return shape;
                }
            }
        }
        return FALLBACK_SHAPE;
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return getShape(state, level, pos, context);
    }

    @Override
    protected ItemInteractionResult useItemOn(
            ItemStack stack,
            BlockState state,
            Level level,
            BlockPos pos,
            Player player,
            InteractionHand hand,
            BlockHitResult hit
    ) {
        // Plain RMB (without placeBottleKey, which is intercepted client-side) always picks up ONLY.
        // Consume immediately on both hands so holding an item (or picking into empty mainhand)
        // never falls through to Item#useOn or OFF_HAND placement on the same click.
        if (hand != InteractionHand.MAIN_HAND) {
            return ItemInteractionResult.CONSUME;
        }
        InteractionResult picked = tryPickupBottle(state, level, pos, player, hit);
        return picked.consumesAction()
                ? ItemInteractionResult.sidedSuccess(level.isClientSide)
                : ItemInteractionResult.CONSUME;
    }

    @Override
    protected InteractionResult useWithoutItem(
            BlockState state,
            Level level,
            BlockPos pos,
            Player player,
            BlockHitResult hit
    ) {
        return tryPickupBottle(state, level, pos, player, hit);
    }

    private InteractionResult tryPickupBottle(
            BlockState state,
            Level level,
            BlockPos pos,
            Player player,
            BlockHitResult hit
    ) {
        if (!(level.getBlockEntity(pos) instanceof PlacedBottlesBlockEntity be)) {
            return InteractionResult.PASS;
        }
        int[] occupied = be.getOccupiedSlotIndices();
        if (occupied.length == 0) {
            return InteractionResult.PASS;
        }

        if (!level.isClientSide) {
            if (PlacedBottleLayout.isServerOnCooldown(player.getUUID(), level.getGameTime())) {
                return InteractionResult.CONSUME;
            }
            float localX = (float) (hit.getLocation().x - pos.getX());
            float localZ = (float) (hit.getLocation().z - pos.getZ());

            // Pick the occupied bottle closest to the clicked point using the shared layout transforms
            int targetSlot = occupied[0];
            float bestDist = Float.MAX_VALUE;
            for (int rank = 0; rank < occupied.length; rank++) {
                SlotTransform tf = PlacedBottleLayout.getSlotTransform(pos, rank, occupied.length);
                float dx = localX - tf.x();
                float dz = localZ - tf.z();
                float d = dx * dx + dz * dz;
                if (d < bestDist) {
                    bestDist = d;
                    targetSlot = occupied[rank];
                }
            }

            ItemStack removed = be.takeSlot(targetSlot);
            if (!removed.isEmpty()) {
                PlacedBottleLayout.markServerInteraction(player.getUUID(), level.getGameTime());
                if (player.getMainHandItem().isEmpty()) {
                    player.setItemInHand(InteractionHand.MAIN_HAND, removed);
                } else if (!player.getInventory().add(removed)) {
                    player.drop(removed, false);
                }
                level.playSound(null, pos, SoundEvents.GLASS_PLACE, SoundSource.BLOCKS, 0.55F, 1.35F);
                level.gameEvent(player, GameEvent.BLOCK_CHANGE, pos);
                if (be.isEmpty()) {
                    level.removeBlock(pos, false);
                }
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (!level.isClientSide && player.isCreative()) {
            PlacedBottlesBreakContext.markCreativeBreak(pos);
        }
        return super.playerWillDestroy(level, pos, state, player);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!state.is(newState.getBlock()) && !level.isClientSide) {
            boolean suppressDrops = PlacedBottlesBreakContext.consumeCreativeBreak(pos);
            if (!suppressDrops && level.getBlockEntity(pos) instanceof PlacedBottlesBlockEntity be) {
                for (int i = 0; i < PlacedBottlesBlockEntity.MAX_SLOTS; i++) {
                    ItemStack stack = be.takeSlotSilent(i);
                    if (!stack.isEmpty()) {
                        Containers.dropItemStack(level, pos.getX() + 0.5, pos.getY() + 0.25, pos.getZ() + 0.5, stack);
                    }
                }
            }
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new PlacedBottlesBlockEntity(pos, state);
    }
}
