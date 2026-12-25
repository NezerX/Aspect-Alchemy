package nezerx.aspectalchemy.block;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.InsideBlockEffectApplier;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import nezerx.aspectalchemy.block.entity.SpilledPotionBlockEntity;
import nezerx.aspectalchemy.init.ModBlockEntities;
import org.jetbrains.annotations.Nullable;

public class SpilledPotionBlock extends Block implements EntityBlock {
    public static final int MAX_LEVEL = 8;
    public static final IntegerProperty LEVEL = IntegerProperty.create("level", 1, MAX_LEVEL);
    public static final BooleanProperty FALLING = BooleanProperty.create("falling");

    private static final VoxelShape[] SHAPES = new VoxelShape[MAX_LEVEL + 1];

    static {
        SHAPES[0] = Shapes.empty();
        for (int i = 1; i <= MAX_LEVEL; i++) {
            double heightPx = (i / 9.0D) * 16.0D;
            SHAPES[i] = Block.box(0.0D, 0.0D, 0.0D, 16.0D, heightPx, 16.0D);
        }
    }

    public SpilledPotionBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(
                this.stateDefinition.any()
                        .setValue(LEVEL, MAX_LEVEL)
                        .setValue(FALLING, false)
        );
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(LEVEL, FALLING);
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        // Rendered smoothly by SpilledPotionBlockEntityRenderer; blockstate retains particle texture only.
        return RenderShape.INVISIBLE;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        if (state.getValue(FALLING)) {
            return Shapes.block();
        }
        return SHAPES[state.getValue(LEVEL)];
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return Shapes.empty();
    }

    @Override
    protected void entityInside(
            BlockState state,
            Level level,
            BlockPos pos,
            Entity entity,
            InsideBlockEffectApplier effectApplier,
            boolean isPrecise
    ) {
        if (level.isClientSide() || !(level instanceof ServerLevel serverLevel)) {
            return;
        }
        if (entity.isOnFire()) {
            entity.clearFire();
        }
        if (entity instanceof LivingEntity living
                && level.getBlockEntity(pos) instanceof SpilledPotionBlockEntity be) {
            be.tryApplyEffects(serverLevel, living);
        }
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new SpilledPotionBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(
            Level level,
            BlockState state,
            BlockEntityType<T> type
    ) {
        if (level.isClientSide() || type != ModBlockEntities.SPILLED_POTION.get()) {
            return null;
        }
        return (lvl, pos, st, be) -> SpilledPotionBlockEntity.tick(lvl, pos, st, (SpilledPotionBlockEntity) be);
    }
}
