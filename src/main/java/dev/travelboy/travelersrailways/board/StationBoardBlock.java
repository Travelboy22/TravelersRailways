package dev.travelboy.travelersrailways.board;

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

import java.util.*;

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

    /** A rectangle of joined boards: its top-left block shows the text across it. */
    public record Region(BlockPos master, int width, int height) {}

    /**
     * Splits the boards joined to {@code pos} into rectangles, reading them like a page: row by row from the top, left
     * to right. Each free board starts a rectangle as wide as the free boards to its right (at most three), and it
     * grows down while the row below is exactly as wide. So any shape of boards becomes neat boards that never
     * overlap; a T, for example, becomes a small board on top of a wide one.
     */
    public static Region region(BlockGetter level, BlockPos pos, Direction facing) {
        Direction right = right(facing);
        // the joined boards near pos, by (row from the top, column from the left)
        Map<Long, BlockPos> cells = new HashMap<>();
        Deque<BlockPos> todo = new ArrayDeque<>();
        todo.add(pos);
        while (!todo.isEmpty() && cells.size() < 64) {
            BlockPos p = todo.poll();
            int col = (p.getX() - pos.getX()) * right.getStepX() + (p.getZ() - pos.getZ()) * right.getStepZ();
            int row = pos.getY() - p.getY();
            long key = key(row, col);
            if (cells.containsKey(key) || !isBoard(level, p, facing) || Math.abs(col) > 8 || Math.abs(row) > 8) continue;
            cells.put(key, p);
            todo.add(p.above());
            todo.add(p.below());
            todo.add(p.relative(right));
            todo.add(p.relative(right.getOpposite()));
        }
        List<Long> order = new ArrayList<>(cells.keySet());
        order.sort(Comparator.comparingInt((Long k) -> (int) (k >> 32)).thenComparingInt(k -> (int) (long) k));
        Set<Long> used = new HashSet<>();
        for (long k : order) {
            if (used.contains(k)) continue;
            int row = (int) (k >> 32), col = (int) k;
            int w = 1;
            while (w < MAX && cells.containsKey(key(row, col + w)) && !used.contains(key(row, col + w))) w++;
            int h = 1;
            grow:
            while (h < MAX) {
                int r = row + h;
                for (int c = col; c < col + w; c++) if (!cells.containsKey(key(r, c)) || used.contains(key(r, c))) break grow;
                // the row below must not run on past either side, or it would be cut in two
                if (free(cells, used, r, col - 1) || free(cells, used, r, col + w)) break;
                h++;
            }
            boolean mine = false;
            for (int r = row; r < row + h; r++) for (int c = col; c < col + w; c++) {
                used.add(key(r, c));
                if (r == 0 && c == 0) mine = true;
            }
            if (mine) return new Region(cells.get(k), w, h);
        }
        return new Region(pos, 1, 1);
    }

    private static boolean free(Map<Long, BlockPos> cells, Set<Long> used, int row, int col) {
        long k = key(row, col);
        return cells.containsKey(k) && !used.contains(k);
    }

    private static long key(int row, int col) {
        return ((long) row << 32) | (col & 0xFFFFFFFFL);
    }

    /** The block that shows the text of the board this block belongs to. */
    public static BlockPos master(BlockGetter level, BlockPos pos, Direction facing) {
        return region(level, pos, facing).master();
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
