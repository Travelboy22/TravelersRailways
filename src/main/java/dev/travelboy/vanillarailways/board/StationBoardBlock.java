package dev.travelboy.vanillarailways.board;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/**
 * A Station Board: a framed board that shows the nearest station, the trains on its network and where they are going,
 * and every station on the network. Boards placed side by side and on top of each other (up to three by three, all
 * facing the same way) join into one bigger board. FACING is the way the front of the board faces.
 */
public class StationBoardBlock extends HorizontalDirectionalBlock implements EntityBlock {
    public static final MapCodec<StationBoardBlock> CODEC = simpleCodec(StationBoardBlock::new);
    /** True where another board of the same facing joins on: no frame on that side. */
    public static final BooleanProperty UP = BooleanProperty.create("up"), DOWN = BooleanProperty.create("down"),
        LEFT = BooleanProperty.create("left"), RIGHT = BooleanProperty.create("right");
    private static final VoxelShape[] SHAPES = {   // by facing: south, west, north, east (2D data value)
        Block.box(0, 0, 0, 16, 16, 2.2), Block.box(13.8, 0, 0, 16, 16, 16), Block.box(0, 0, 13.8, 16, 16, 16), Block.box(0, 0, 0, 2.2, 16, 16)};
    public static final int MAX = 3;

    public StationBoardBlock(Properties props) {
        super(props);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH)
            .setValue(UP, false).setValue(DOWN, false).setValue(LEFT, false).setValue(RIGHT, false));
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, UP, DOWN, LEFT, RIGHT);
    }

    /** The viewer's left and right, looking at the front of a board facing {@code facing}. */
    public static Direction left(Direction facing) {
        return facing.getClockWise();
    }

    public static Direction right(Direction facing) {
        return facing.getCounterClockWise();
    }

    public static boolean isBoard(BlockGetter level, BlockPos pos, Direction facing) {
        BlockState s = level.getBlockState(pos);
        return s.getBlock() instanceof StationBoardBlock && s.getValue(FACING) == facing;
    }

    private BlockState joined(BlockState state, BlockGetter level, BlockPos pos) {
        Direction f = state.getValue(FACING);
        return state.setValue(UP, isBoard(level, pos.above(), f)).setValue(DOWN, isBoard(level, pos.below(), f))
            .setValue(LEFT, isBoard(level, pos.relative(left(f)), f)).setValue(RIGHT, isBoard(level, pos.relative(right(f)), f));
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return joined(defaultBlockState().setValue(FACING, ctx.getHorizontalDirection().getOpposite()), ctx.getLevel(), ctx.getClickedPos());
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction dir, BlockState neighbor, LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        return joined(state, level, pos);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return SHAPES[state.getValue(FACING).get2DDataValue()];
    }

    /** The top-left board of the board this block belongs to (the one that shows the text). */
    public static BlockPos master(BlockGetter level, BlockPos pos, Direction facing) {
        BlockPos p = pos;
        for (int i = 0; i < MAX * 2; i++) {
            if (isBoard(level, p.above(), facing)) p = p.above();
            else if (isBoard(level, p.relative(left(facing)), facing)) p = p.relative(left(facing));
            else break;
        }
        return p;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new StationBoardBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide || type != BoardRegistry.BOARD_BE.get()) return null;
        return (l, p, s, be) -> ((StationBoardBlockEntity) be).serverTick((ServerLevel) l);
    }
}
