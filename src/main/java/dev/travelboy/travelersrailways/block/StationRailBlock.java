package dev.travelboy.travelersrailways.block;

import com.mojang.serialization.MapCodec;
import dev.travelboy.travelersrailways.init.ModBlockEntities;
import dev.travelboy.travelersrailways.init.ModItems;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.AbstractMinecart;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseRailBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.level.block.state.properties.RailShape;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;

/**
 * A vanilla-looking straight rail with a small station sign at one edge (made by using a Station Sign on a rail).
 * The name is shown on the sign. Trains whose next stop has this name stop here and wait for the stop's conditions.
 * Right-click to name it; sneak + right-click with an empty hand takes the sign off. A comparator reads 0 with no train and 1-15 (cargo fill) while a train waits.
 */
public class StationRailBlock extends BaseRailBlock implements EntityBlock {
    public static final MapCodec<StationRailBlock> CODEC = simpleCodec(StationRailBlock::new);
    public static final EnumProperty<RailShape> SHAPE = EnumProperty.create("shape", RailShape.class, RailShape.NORTH_SOUTH, RailShape.EAST_WEST);
    public static final DirectionProperty SIGN = RailSigns.SIGN;
    public static final BooleanProperty OCCUPIED = BooleanProperty.create("occupied");

    public StationRailBlock(Properties props) {
        super(true, props);
        registerDefaultState(stateDefinition.any().setValue(SHAPE, RailShape.NORTH_SOUTH).setValue(SIGN, Direction.EAST).setValue(OCCUPIED, false).setValue(WATERLOGGED, false).setValue(RailSigns.WOOD, SignWood.DEFAULT));
    }

    @Override
    protected MapCodec<? extends BaseRailBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(SHAPE, SIGN, OCCUPIED, WATERLOGGED, RailSigns.WOOD);
    }

    @Override
    public Property<RailShape> getShapeProperty() {
        return SHAPE;
    }

    @Override
    public boolean isValidRailShape(RailShape shape) {
        return shape == RailShape.NORTH_SOUTH || shape == RailShape.EAST_WEST;
    }

    @Override
    public boolean canMakeSlopes(BlockState state, BlockGetter level, BlockPos pos) {
        return false;
    }

    @Override
    protected BlockState updateDir(Level level, BlockPos pos, BlockState state, boolean placing) {
        // keeps the shape it was made with, so the sign stays beside the track
        return state;
    }

    @Override
    public ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state) {
        return RailSigns.signItem(state, ModItems.STATION_SIGN.get(), 1);
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new StationBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide || type != ModBlockEntities.STATION.get()) return null;
        return (l, p, s, be) -> ((StationBlockEntity) be).serverTick((ServerLevel) l);
    }

    @Override
    public void onMinecartPass(BlockState state, Level level, BlockPos pos, AbstractMinecart cart) {
        if (level instanceof ServerLevel server && level.getBlockEntity(pos) instanceof StationBlockEntity be) {
            be.onCartPass(server, cart);
        }
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (player.isSecondaryUseActive()) {
            if (!level.isClientSide) RailSigns.removeSign(level, pos, state.getValue(SHAPE), RailSigns.signItem(state, ModItems.STATION_SIGN.get(), 1), player);
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        if (level.isClientSide && level.getBlockEntity(pos) instanceof StationBlockEntity be) {
            dev.travelboy.travelersrailways.client.ClientHooks.openStationScreen(pos, be.getStationName());
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected boolean hasAnalogOutputSignal(BlockState state) {
        return true;
    }

    @Override
    protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof StationBlockEntity be ? be.comparatorOutput() : 0;
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved) {
        if (!state.is(newState.getBlock()) && level instanceof ServerLevel server && level.getBlockEntity(pos) instanceof StationBlockEntity be) {
            be.releaseHeld(server);
        }
        super.onRemove(state, level, pos, newState, moved);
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
