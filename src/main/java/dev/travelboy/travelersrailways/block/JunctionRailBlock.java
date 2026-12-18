package dev.travelboy.travelersrailways.block;

import com.mojang.serialization.MapCodec;
import dev.travelboy.travelersrailways.rail.JunctionLinks;
import dev.travelboy.travelersrailways.rail.JunctionRouting;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.vehicle.AbstractMinecart;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseRailBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.level.block.state.properties.RailShape;
import org.jetbrains.annotations.Nullable;

/**
 * A rail that connects to rails on up to four sides and sets itself for every passing train: towards the train's
 * next station (shortest route), or for carts without a schedule straight on (turning when powered).
 * It looks like a vanilla rail with a small switch stand at one edge (made by using a Junction Sign on a rail);
 * its visible shape shows the way the last cart was sent. Sneak + right-click with an empty hand takes the sign off.
 */
public class JunctionRailBlock extends BaseRailBlock {
    public static final MapCodec<JunctionRailBlock> CODEC = simpleCodec(JunctionRailBlock::new);
    public static final EnumProperty<RailShape> SHAPE = EnumProperty.create("shape", RailShape.class, s -> !s.isAscending());
    public static final BooleanProperty POWERED = BlockStateProperties.POWERED;
    public static final net.minecraft.world.level.block.state.properties.DirectionProperty SIGN = RailSigns.SIGN;

    public JunctionRailBlock(Properties props) {
        super(false, props);
        registerDefaultState(stateDefinition.any().setValue(SHAPE, RailShape.NORTH_SOUTH).setValue(POWERED, false).setValue(SIGN, net.minecraft.core.Direction.EAST).setValue(WATERLOGGED, false).setValue(RailSigns.WOOD, SignWood.DEFAULT));
    }

    @Override
    protected MapCodec<? extends BaseRailBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(SHAPE, POWERED, SIGN, WATERLOGGED, RailSigns.WOOD);
    }

    @Override
    public Property<RailShape> getShapeProperty() {
        return SHAPE;
    }

    @Override
    public boolean isValidRailShape(RailShape shape) {
        return !shape.isAscending();
    }

    @Override
    public boolean canMakeSlopes(BlockState state, BlockGetter level, BlockPos pos) {
        return false;
    }

    @Override
    protected BlockState updateDir(Level level, BlockPos pos, BlockState state, boolean placing) {
        // Never reshaped by neighbouring rails; the junction picks its shape per cart.
        return state;
    }

    @Override
    protected void updateState(BlockState state, Level level, BlockPos pos, Block neighbor) {
        boolean powered = level.hasNeighborSignal(pos);
        if (powered != state.getValue(POWERED)) level.setBlock(pos, state.setValue(POWERED, powered), Block.UPDATE_CLIENTS);
        // a rail laid beside the junction: point it into the junction, so it counts as a way out
        JunctionLinks.linkNeighbours(level, pos);
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean moved) {
        super.onPlace(state, level, pos, old, moved);
        if (!old.is(this)) JunctionLinks.linkNeighbours(level, pos);
    }

    @Override
    public RailShape getRailDirection(BlockState state, BlockGetter level, BlockPos pos, @Nullable AbstractMinecart cart) {
        if (cart != null && level instanceof ServerLevel server && !cart.level().isClientSide) {
            try {
                return JunctionRouting.shapeFor(server, pos, state, cart);
            } catch (RuntimeException e) {
                dev.travelboy.travelersrailways.TravelersRailways.LOGGER.error("Junction routing failed at {}", pos, e);
            }
        }
        return state.getValue(SHAPE);
    }

    @Override
    protected net.minecraft.world.InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, net.minecraft.world.entity.player.Player player,
                                                                    net.minecraft.world.phys.BlockHitResult hit) {
        if (!player.isSecondaryUseActive()) return net.minecraft.world.InteractionResult.PASS;
        if (!level.isClientSide) {
            RailSigns.removeSign(level, pos, state.getValue(SHAPE), RailSigns.signItem(state, dev.travelboy.travelersrailways.init.ModItems.JUNCTION_SIGN.get(), 1), player);
        }
        return net.minecraft.world.InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public net.minecraft.world.item.ItemStack getCloneItemStack(net.minecraft.world.level.LevelReader level, BlockPos pos, BlockState state) {
        return RailSigns.signItem(state, dev.travelboy.travelersrailways.init.ModItems.JUNCTION_SIGN.get(), 1);
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rot) {
        return state.setValue(SHAPE, RailShapes.rotate(state.getValue(SHAPE), rot)).setValue(SIGN, rot.rotate(state.getValue(SIGN)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.setValue(SHAPE, RailShapes.mirror(state.getValue(SHAPE), mirror)).setValue(SIGN, mirror.mirror(state.getValue(SIGN)));
    }
}
