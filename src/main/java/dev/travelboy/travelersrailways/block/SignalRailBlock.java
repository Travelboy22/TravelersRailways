package dev.travelboy.travelersrailways.block;

import com.mojang.serialization.MapCodec;
import dev.travelboy.travelersrailways.init.ModBlockEntities;
import dev.travelboy.travelersrailways.init.ModItems;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.LevelReader;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.AbstractMinecart;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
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
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.level.block.state.properties.RailShape;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;

/**
 * A signal rail: a vanilla-looking straight rail with a small semaphore signal at one edge, its arm facing the trains
 * it stops (arm level = stop, raised = go). The {@link SignalType} decides how it works (OpenTTD's block, entry, exit,
 * combo, path and one-way path signals). Right-click a one-way signal to turn it around; sneak + right-click with an
 * empty hand takes it off. A comparator reads 15 while the signal shows stop; while a train is in the section ahead
 * the signal gives out redstone below it and beside its post.
 */
public class SignalRailBlock extends BaseRailBlock implements EntityBlock {
    public static final MapCodec<SignalRailBlock> CODEC = simpleCodec(SignalRailBlock::new);
    public static final EnumProperty<RailShape> SHAPE = EnumProperty.create("shape", RailShape.class, RailShape.NORTH_SOUTH, RailShape.EAST_WEST);
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final BooleanProperty RED = BooleanProperty.create("red");
    /** Also guards the opposite direction (a second signal was added on the other edge). Block-family signals only. */
    public static final BooleanProperty BOTH = BooleanProperty.create("both");
    public static final EnumProperty<SignalType> TYPE = EnumProperty.create("type", SignalType.class);
    public static final DirectionProperty SIGN = RailSigns.SIGN;

    public SignalRailBlock(Properties props) {
        super(true, props);
        registerDefaultState(stateDefinition.any().setValue(SHAPE, RailShape.NORTH_SOUTH).setValue(FACING, Direction.NORTH)
            .setValue(RED, true).setValue(BOTH, false).setValue(TYPE, SignalType.BLOCK).setValue(SIGN, Direction.EAST).setValue(WATERLOGGED, false)
            .setValue(RailSigns.WOOD, SignWood.DEFAULT));
    }

    @Override
    protected MapCodec<? extends BaseRailBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(SHAPE, FACING, RED, BOTH, TYPE, SIGN, WATERLOGGED, RailSigns.WOOD);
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

    static RailShape shapeFor(Direction facing) {
        return facing.getAxis() == Direction.Axis.X ? RailShape.EAST_WEST : RailShape.NORTH_SOUTH;
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        BlockState base = super.getStateForPlacement(ctx);
        if (base == null) return null;
        Direction facing = ctx.getHorizontalDirection();
        return base.setValue(FACING, facing).setValue(SHAPE, shapeFor(facing));
    }

    @Override
    protected BlockState updateDir(Level level, BlockPos pos, BlockState state, boolean placing) {
        // fixed by its arrow; never reshaped by neighbours
        return state.setValue(SHAPE, shapeFor(state.getValue(FACING)));
    }

    @Override
    public RailShape getRailDirection(BlockState state, BlockGetter level, BlockPos pos, @Nullable AbstractMinecart cart) {
        return shapeFor(state.getValue(FACING));
    }

    @Override
    public ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state) {
        return RailSigns.signItem(state, itemFor(state.getValue(TYPE)), 1);
    }

    /** True if carts travelling in {@code dir} are guarded by this signal. */
    public static boolean guards(BlockState state, Direction dir) {
        Direction f = state.getValue(FACING);
        return dir == f || (state.getValue(BOTH) && state.getValue(TYPE).isBlockFamily() && dir == f.getOpposite());
    }

    /**
     * True if routing may send a train through this signal travelling in {@code dir}: always in a guarded
     * direction, and from the back only for ordinary (two-way) path signals.
     */
    public static boolean routable(BlockState state, Direction dir) {
        if (guards(state, dir)) return true;
        return state.getValue(TYPE) == SignalType.PATH;
    }

    public static net.minecraft.world.item.Item itemFor(SignalType type) {
        return switch (type) {
            case BLOCK -> ModItems.SIGNAL_SIGN.get();
            case ENTRY -> ModItems.ENTRY_SIGNAL.get();
            case EXIT -> ModItems.EXIT_SIGNAL.get();
            case COMBO -> ModItems.COMBO_SIGNAL.get();
            case PATH -> ModItems.PATH_SIGNAL.get();
            case PATH_ONEWAY -> ModItems.ONEWAY_PATH_SIGNAL.get();
        };
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new SignalBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide || type != ModBlockEntities.SIGNAL.get()) return null;
        return (l, p, s, be) -> ((SignalBlockEntity) be).serverTick((ServerLevel) l);
    }

    @Override
    public void onMinecartPass(BlockState state, Level level, BlockPos pos, AbstractMinecart cart) {
        if (level instanceof ServerLevel server && level.getBlockEntity(pos) instanceof SignalBlockEntity be) {
            be.onCartPass(server, cart);
        }
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (player.isSecondaryUseActive()) {
            if (!level.isClientSide) {
                int count = state.getValue(BOTH) ? 2 : 1;
                RailSigns.removeSign(level, pos, shapeFor(state.getValue(FACING)), RailSigns.signItem(state, itemFor(state.getValue(TYPE)), count), player);
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        if (state.getValue(BOTH) && state.getValue(TYPE).isBlockFamily()) return InteractionResult.PASS;
        if (!level.isClientSide) {
            if (level.getBlockEntity(pos) instanceof SignalBlockEntity be) be.releaseHeld((ServerLevel) level);
            level.setBlock(pos, state.setValue(FACING, state.getValue(FACING).getOpposite()), Block.UPDATE_ALL);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    /**
     * While a train is in the section it guards, a signal gives out redstone: into the block it stands on (a strong
     * signal, as a lever on that block gives) and on the side its post stands on. Not along the track, so a junction
     * or powered rail next to it is not switched by it.
     */
    @Override
    protected boolean isSignalSource(BlockState state) {
        return true;
    }

    @Override
    protected int getSignal(BlockState state, BlockGetter level, BlockPos pos, Direction direction) {
        if (direction != Direction.UP && direction != state.getValue(SIGN).getOpposite()) return 0;
        return level.getBlockEntity(pos) instanceof SignalBlockEntity be && be.occupied() ? 15 : 0;
    }

    @Override
    protected int getDirectSignal(BlockState state, BlockGetter level, BlockPos pos, Direction direction) {
        return direction == Direction.UP ? getSignal(state, level, pos, direction) : 0;
    }

    @Override
    protected boolean hasAnalogOutputSignal(BlockState state) {
        return true;
    }

    @Override
    protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos) {
        return state.getValue(RED) ? 15 : 0;
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved) {
        if (!state.is(newState.getBlock()) && level instanceof ServerLevel server && level.getBlockEntity(pos) instanceof SignalBlockEntity be) {
            be.releaseHeld(server);
        }
        super.onRemove(state, level, pos, newState, moved);
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rot) {
        Direction f = rot.rotate(state.getValue(FACING));
        return state.setValue(FACING, f).setValue(SHAPE, shapeFor(f)).setValue(SIGN, rot.rotate(state.getValue(SIGN)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        Direction f = mirror.mirror(state.getValue(FACING));
        return state.setValue(FACING, f).setValue(SHAPE, shapeFor(f)).setValue(SIGN, mirror.mirror(state.getValue(SIGN)));
    }
}
