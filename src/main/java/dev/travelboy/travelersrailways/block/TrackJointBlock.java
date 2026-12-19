package dev.travelboy.travelersrailways.block;

import com.mojang.serialization.MapCodec;
import dev.travelboy.travelersrailways.curve.Curves;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/**
 * Where curve pieces meet inside a curve (a joint facing one of the diagonal ways, or the exact end of a piece cut
 * short at a gap), with no rail of its own to see. It holds the pieces like a {@link TrackAnchorBlock} does, but it
 * is not a rail: nothing aims at it, and minecarts going by follow the curve, not a rail block that isn't there.
 */
public class TrackJointBlock extends Block implements EntityBlock, net.minecraft.world.level.block.SimpleWaterloggedBlock {
    public static final MapCodec<TrackJointBlock> CODEC = simpleCodec(TrackJointBlock::new);
    public static final BooleanProperty WATERLOGGED = BlockStateProperties.WATERLOGGED;

    public TrackJointBlock(Properties props) {
        super(props);
        registerDefaultState(stateDefinition.any().setValue(WATERLOGGED, false));
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(WATERLOGGED);
    }

    @Override
    protected FluidState getFluidState(BlockState state) {
        return state.getValue(WATERLOGGED) ? Fluids.WATER.getSource(false) : super.getFluidState(state);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return Shapes.empty();
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return Shapes.empty();
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL; // an empty model: the pieces are drawn by their block entity
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        return true;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new TrackAnchorBlockEntity(pos, state);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved) {
        if (!state.is(newState.getBlock()) && level instanceof ServerLevel server && level.getBlockEntity(pos) instanceof TrackAnchorBlockEntity be) {
            // turning back into a rail end block keeps the pieces and the sign (see TrackAnchorBlockEntity#onLoad)
            if (be.signSide() != null && !be.noDrops && !(newState.getBlock() instanceof TrackAnchorBlock)) TrackAnchorBlock.dropSign(level, pos, be, null);
            Curves.anchorRemoved(server, pos, be);
        }
        super.onRemove(state, level, pos, newState, moved);
    }
}
