package dev.travelboy.travelersrailways.block;

import com.mojang.serialization.MapCodec;
import dev.travelboy.travelersrailways.curve.Curves;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.AbstractMinecart;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.BaseRailBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.level.block.state.properties.RailShape;
import org.jetbrains.annotations.Nullable;

/**
 * The end block of one or two curve pieces. It looks like a straight vanilla rail (or, at a diagonal joint between
 * two pieces, shows nothing of its own). Breaking it removes its pieces and drops their rails.
 */
public class TrackAnchorBlock extends BaseRailBlock implements EntityBlock {
    public static final MapCodec<TrackAnchorBlock> CODEC = simpleCodec(TrackAnchorBlock::new);
    public static final EnumProperty<RailShape> SHAPE = EnumProperty.create("shape", RailShape.class, RailShape.NORTH_SOUTH, RailShape.EAST_WEST);
    /** A joint on a diagonal: no vanilla rail is drawn, the pieces meet here. */
    public static final BooleanProperty DIAGONAL = BooleanProperty.create("diagonal");
    /** Built on a rail other than vanilla's: the block model is hidden and the curve renderer draws that rail here. */
    public static final BooleanProperty CUSTOM = BooleanProperty.create("custom");

    public TrackAnchorBlock(Properties props) {
        super(true, props);
        registerDefaultState(stateDefinition.any().setValue(SHAPE, RailShape.NORTH_SOUTH).setValue(DIAGONAL, false).setValue(CUSTOM, false).setValue(WATERLOGGED, false));
    }

    @Override
    protected MapCodec<? extends BaseRailBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(SHAPE, DIAGONAL, CUSTOM, WATERLOGGED);
    }

    /**
     * A joint inside a curve, or the exact end of a cut-short curve, has nothing to see: nothing to aim at either,
     * so the crosshair goes on to the track or the ground (no floating outline, no breaking it by accident).
     */
    @Override
    protected net.minecraft.world.phys.shapes.VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, net.minecraft.world.phys.shapes.CollisionContext ctx) {
        return state.getValue(DIAGONAL) ? net.minecraft.world.phys.shapes.Shapes.empty() : super.getShape(state, level, pos, ctx);
    }

    /** True for any block holding curve pieces: a rail end block, or a joint / cut end with no rail of its own. */
    public static boolean isTrackEnd(BlockState s) {
        return s.getBlock() instanceof TrackAnchorBlock || s.getBlock() instanceof TrackJointBlock;
    }

    /** True for a block holding curve pieces with no rail of its own: a diagonal joint, or a cut-short curve's exact end. */
    public static boolean isJoint(BlockState s) {
        return s.getBlock() instanceof TrackJointBlock || (s.getBlock() instanceof TrackAnchorBlock && s.getValue(DIAGONAL));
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
        return state;
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        return true; // curve ends may sit on bridges in the air, like Create's track
    }

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block block, BlockPos from, boolean moving) {
        // never popped off for lack of support
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new TrackAnchorBlockEntity(pos, state);
    }

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (player.getAbilities().instabuild && level.getBlockEntity(pos) instanceof TrackAnchorBlockEntity be) be.noDrops = true;
        return super.playerWillDestroy(level, pos, state, player);
    }

    /** Sneak and right-click with an empty hand: takes a Junction Sign off the end block of a switch. */
    @Override
    protected net.minecraft.world.InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, net.minecraft.world.phys.BlockHitResult hit) {
        if (!player.isSecondaryUseActive() || !(level.getBlockEntity(pos) instanceof TrackAnchorBlockEntity be) || be.signSide() == null)
            return net.minecraft.world.InteractionResult.PASS;
        if (!level.isClientSide) {
            dropSign(level, pos, be, player);
            level.playSound(null, pos, net.minecraft.sounds.SoundEvents.WOOD_BREAK, net.minecraft.sounds.SoundSource.BLOCKS, 0.8f, 1.2f);
        }
        return net.minecraft.world.InteractionResult.sidedSuccess(level.isClientSide);
    }

    /**
     * Sneak and right-click with an empty hand on the ground under (or right beside) a switch's joint block, where a
     * branch leaves a curve: takes its Junction Sign off. Joints have no shape, so the click lands on the ground.
     */
    public static void onRightClickBlock(net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.RightClickBlock event) {
        Player player = event.getEntity();
        if (event.getHand() != net.minecraft.world.InteractionHand.MAIN_HAND || !player.isSecondaryUseActive() || !player.getMainHandItem().isEmpty()) return;
        Level level = event.getLevel();
        var hit = event.getHitVec();
        BlockPos joint = dev.travelboy.travelersrailways.item.RailSignItem.switchJointNear(level, hit.getBlockPos().relative(hit.getDirection()), hit.getLocation());
        if (joint == null || !(level.getBlockEntity(joint) instanceof TrackAnchorBlockEntity be) || be.signSide() == null) return;
        if (!level.isClientSide) {
            dropSign(level, joint, be, player);
            level.playSound(null, joint, net.minecraft.sounds.SoundEvents.WOOD_BREAK, net.minecraft.sounds.SoundSource.BLOCKS, 0.8f, 1.2f);
        }
        event.setCancellationResult(net.minecraft.world.InteractionResult.sidedSuccess(level.isClientSide));
        event.setCanceled(true);
    }

    static void dropSign(Level level, BlockPos pos, TrackAnchorBlockEntity be, @Nullable Player player) {
        if (player == null || !player.getAbilities().instabuild) {
            Block.popResource(level, pos, dev.travelboy.travelersrailways.item.RailSignItem.withWood(
                new net.minecraft.world.item.ItemStack(dev.travelboy.travelersrailways.init.ModItems.JUNCTION_SIGN.get()), be.signWood()));
        }
        be.setSign(null, be.signWood());
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved) {
        // (turning into a joint block keeps the pieces: see TrackAnchorBlockEntity#onLoad)
        if (!state.is(newState.getBlock()) && !(newState.getBlock() instanceof TrackJointBlock)
            && level instanceof ServerLevel server && level.getBlockEntity(pos) instanceof TrackAnchorBlockEntity be) {
            if (be.signSide() != null && !be.noDrops) dropSign(level, pos, be, null);
            Curves.anchorRemoved(server, pos, be);
        }
        super.onRemove(state, level, pos, newState, moved);
    }

    @Override
    public void onMinecartPass(BlockState state, Level level, BlockPos pos, AbstractMinecart cart) {
        if (level instanceof ServerLevel server) dev.travelboy.travelersrailways.curve.CurveRiding.onEndBlock(server, pos, cart);
    }

    @Override
    protected java.util.List<net.minecraft.world.item.ItemStack> getDrops(BlockState state, net.minecraft.world.level.storage.loot.LootParams.Builder params) {
        if (!state.getValue(CUSTOM) || state.getValue(DIAGONAL)) return super.getDrops(state, params);
        BlockEntity be = params.getOptionalParameter(net.minecraft.world.level.storage.loot.parameters.LootContextParams.BLOCK_ENTITY);
        dev.travelboy.travelersrailways.api.RailType base = be instanceof TrackAnchorBlockEntity a ? a.baseType() : dev.travelboy.travelersrailways.api.RailTypes.RAIL;
        return java.util.List.of(new net.minecraft.world.item.ItemStack(base.item()));
    }

    @Override
    public float getRailMaxSpeed(BlockState state, Level level, BlockPos pos, AbstractMinecart cart) {
        return level.getBlockEntity(pos) instanceof TrackAnchorBlockEntity be ? (float) be.baseType().maxSpeed : 0.4f;
    }

    @Override
    public RailShape getRailDirection(BlockState state, BlockGetter level, BlockPos pos, @Nullable AbstractMinecart cart) {
        return state.getValue(SHAPE);
    }

    /** Middle-click on the end of a curve picks the rail it is made of. */
    @Override
    public net.minecraft.world.item.ItemStack getCloneItemStack(net.minecraft.world.level.LevelReader level, BlockPos pos, BlockState state) {
        if (level.getBlockEntity(pos) instanceof TrackAnchorBlockEntity be) {
            var conns = be.connections();
            var type = conns.isEmpty() ? be.baseType() : conns.get(0).type();
            return new net.minecraft.world.item.ItemStack(type.item());
        }
        return new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.RAIL);
    }
}
