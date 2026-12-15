package nezerx.aspectalchemy.block;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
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
import nezerx.aspectalchemy.block.entity.AspectCauldronBlockEntity;
import nezerx.aspectalchemy.init.ModBlockEntities;
import org.jetbrains.annotations.Nullable;

public class AspectCauldronBlock extends Block implements EntityBlock {
    public static final IntegerProperty LEVEL = IntegerProperty.create("level", 1, 3);
    public static final BooleanProperty BOILING = BooleanProperty.create("boiling");

    private static final VoxelShape OUTLINE_SHAPE = Block.box(2.0, 0.0, 2.0, 14.0, 16.0, 14.0);
    private static final VoxelShape COLLISION_SHAPE;

    static {
        VoxelShape bottom = Block.box(2.0, 0.0, 2.0, 14.0, 3.0, 14.0);
        VoxelShape north = Block.box(2.0, 3.0, 0.0, 14.0, 16.0, 2.0);
        VoxelShape south = Block.box(2.0, 3.0, 14.0, 14.0, 16.0, 16.0);
        VoxelShape west = Block.box(0.0, 3.0, 2.0, 2.0, 16.0, 14.0);
        VoxelShape east = Block.box(14.0, 3.0, 2.0, 16.0, 16.0, 14.0);
        COLLISION_SHAPE = Shapes.or(bottom, north, south, west, east);
    }

    public AspectCauldronBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any()
                .setValue(LEVEL, 1)
                .setValue(BOILING, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(LEVEL, BOILING);
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter world, BlockPos pos, CollisionContext context) {
        return OUTLINE_SHAPE;
    }

    @Override
    public VoxelShape getCollisionShape(BlockState state, BlockGetter world, BlockPos pos, CollisionContext context) {
        return COLLISION_SHAPE;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new AspectCauldronBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (type != ModBlockEntities.ASPECT_CAULDRON.get() || level.isClientSide()) return null;
        return (l, p, s, be) -> AspectCauldronBlockEntity.tick(l, p, s, (AspectCauldronBlockEntity) be);
    }
}
