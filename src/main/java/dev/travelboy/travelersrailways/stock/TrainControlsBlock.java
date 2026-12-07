package dev.travelboy.travelersrailways.stock;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * The driver's desk of a built train. It faces the way the train will drive. Right-click it while it stands on
 * Train Frames to turn the frames and everything built on them into a train.
 */
public class TrainControlsBlock extends HorizontalDirectionalBlock {
    public static final MapCodec<TrainControlsBlock> CODEC = simpleCodec(TrainControlsBlock::new);
    /** A platform to stand on, with the control pedestal at the front (shapes by facing: north, east, south, west). */
    private static final VoxelShape[] SHAPES = {
        Shapes.or(Block.box(0, 0, 0, 16, 3, 16), Block.box(5, 3, 1, 11, 12, 4)),
        Shapes.or(Block.box(0, 0, 0, 16, 3, 16), Block.box(12, 3, 5, 15, 12, 11)),
        Shapes.or(Block.box(0, 0, 0, 16, 3, 16), Block.box(5, 3, 12, 11, 12, 15)),
        Shapes.or(Block.box(0, 0, 0, 16, 3, 16), Block.box(1, 3, 5, 4, 12, 11))};

    public TrainControlsBlock(Properties props) {
        super(props);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return defaultBlockState().setValue(FACING, ctx.getHorizontalDirection());
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return SHAPES[state.getValue(FACING).get2DDataValue() == 2 ? 0 : state.getValue(FACING).get2DDataValue() == 3 ? 1 : state.getValue(FACING).get2DDataValue() == 0 ? 2 : 3];
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level.isClientSide) return InteractionResult.SUCCESS;
        TrainAssembly.assemble((ServerLevel) level, pos, player);
        return InteractionResult.CONSUME;
    }
}
