package dev.travelboy.travelersrailways.block;

import dev.travelboy.travelersrailways.api.RailSettings;
import dev.travelboy.travelersrailways.init.ModBlockEntities;
import dev.travelboy.travelersrailways.rail.RailNetwork;
import dev.travelboy.travelersrailways.train.Trains;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.vehicle.AbstractMinecart;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.UUID;

/**
 * The logic of a signal rail, by {@link SignalType}:
 * <ul>
 *   <li>block: a train may pass when the section ahead is free;</li>
 *   <li>entry / combo: as block, and at least one exit (or combo) signal at the far end of the section must be
 *       clear (if the section has any);</li>
 *   <li>exit: as block (entry and combo signals behind it read it);</li>
 *   <li>path / one-way path: a train may pass when it can reserve its path up to the next signal.</li>
 * </ul>
 * A train that may not pass waits on the signal rail and tries again every tick.
 */
public class SignalBlockEntity extends BlockEntity {
    /** How deep chains of combo signals are followed. */
    private static final int MAX_PRESIGNAL_DEPTH = 8;

    @Nullable private Holding holding;
    /** Path signals: the train cleared through this signal and the first block of its path (arm raised while held). */
    @Nullable private UUID clearedTrain;
    @Nullable private BlockPos clearedTo;

    /** A train is in the section this signal guards: the signal gives out redstone (see {@link SignalRailBlock#getSignal}). */
    private boolean occupied;

    public SignalBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.SIGNAL.get(), pos, state);
    }

    private Direction facing() {
        BlockState s = getBlockState();
        return s.hasProperty(SignalRailBlock.FACING) ? s.getValue(SignalRailBlock.FACING) : Direction.NORTH;
    }

    private SignalType type() {
        BlockState s = getBlockState();
        return s.hasProperty(SignalRailBlock.TYPE) ? s.getValue(SignalRailBlock.TYPE) : SignalType.BLOCK;
    }

    public RailNetwork.Section section(ServerLevel level) {
        return section(level, facing());
    }

    public RailNetwork.Section section(ServerLevel level, Direction dir) {
        return RailNetwork.get(level).section(worldPosition, dir);
    }

    public boolean isHolding() {
        return holding != null;
    }

    // ------------------------------------------------------------------ block-family rules

    /** May a train (null = any train) travelling {@code dir} enter the section behind this block-family signal? */
    static boolean blockClear(ServerLevel level, BlockPos pos, BlockState state, Direction dir, @Nullable UUID train, int depth) {
        RailNetwork net = RailNetwork.get(level);
        RailNetwork.Section section = net.section(pos, dir);
        if (net.occupant(section, train) != null) return false;
        SignalType type = state.getValue(SignalRailBlock.TYPE);
        if (!type.readsExits() || depth >= MAX_PRESIGNAL_DEPTH) return true;
        boolean anyExit = false;
        for (RailNetwork.Boundary b : section.boundaries()) {
            BlockState s = level.getBlockState(b.pos());
            if (!(s.getBlock() instanceof SignalRailBlock) || !SignalRailBlock.guards(s, b.travel())) continue;
            if (!s.getValue(SignalRailBlock.TYPE).isExit()) continue;
            anyExit = true;
            if (blockClear(level, b.pos(), s, b.travel(), null, depth + 1)) return true;
        }
        return !anyExit; // with no exit signals an entry signal works like a block signal
    }

    /**
     * Would this signal hold the given train arriving in {@code dir}? Used by trains looking ahead so they can brake
     * in time; does not reserve anything.
     */
    public boolean wouldHold(ServerLevel level, Direction dir, UUID train) {
        if (holding != null) return !holding.train.equals(train);
        if (type().isPath()) {
            RailNetwork net = RailNetwork.get(level);
            if (train.equals(clearedTrain) && clearedTo != null && train.equals(net.paths().owner(clearedTo))) return false;
            UUID owner = net.paths().owner(worldPosition.relative(dir));
            return owner != null && !owner.equals(train);
        }
        return !blockClear(level, worldPosition, getBlockState(), dir, train, 0);
    }

    // ------------------------------------------------------------------ trains

    public void onCartPass(ServerLevel level, AbstractMinecart cart) {
        if (Trains.ignored(cart)) return;
        UUID train = Trains.trainId(cart);
        if (holding != null) {
            if (holding.train.equals(train)) cart.setDeltaMovement(Vec3.ZERO);
            return;
        }
        BlockState state = getBlockState();
        Direction dir = Holding.travelDirection(cart, worldPosition, facing().getAxis());
        if (!SignalRailBlock.guards(state, dir)) return; // the back of a signal: path signals let trains through
        if (type().isPath()) {
            RailNetwork net = RailNetwork.get(level);
            if (train.equals(clearedTrain) && clearedTo != null && train.equals(net.paths().owner(clearedTo))) return; // already cleared
            BlockPos to = net.paths().tryReserve(level, cart, worldPosition, dir);
            if (to != null) {
                clear(level, train, to);
                return;
            }
        } else if (blockClear(level, worldPosition, state, dir, train, 0)) {
            RailNetwork.get(level).reserve(section(level, dir), train);
            return;
        }
        if (Trains.stillArriving(cart, worldPosition, dir)) return;
        holding = new Holding(train, cart.getUUID(), dir);
        dev.travelboy.travelersrailways.book.RailwayTrigger.fireNear(level, worldPosition, "train_held");
        Trains.hold(Trains.cars(cart), cart, worldPosition);
        setRed(level, true);
        setChanged();
    }

    private void clear(ServerLevel level, UUID train, BlockPos to) {
        clearedTrain = train;
        clearedTo = to.immutable();
        setRed(level, false);
        setChanged();
    }

    /** True while a train is in the section ahead of this signal (either way, for a two-way block signal). */
    public boolean occupied() {
        return occupied;
    }

    private void updateOccupied(ServerLevel level) {
        RailNetwork net = RailNetwork.get(level);
        BlockState s = getBlockState();
        boolean occ = net.trainIn(section(level, facing()));
        if (!occ && s.hasProperty(SignalRailBlock.BOTH) && s.getValue(SignalRailBlock.BOTH)) occ = net.trainIn(section(level, facing().getOpposite()));
        if (occ == occupied) return;
        occupied = occ;
        setChanged();
        // below the signal (a lever-like strong signal into the block it stands on) and on the side of its post
        level.updateNeighborsAt(worldPosition, s.getBlock());
        level.updateNeighborsAt(worldPosition.below(), s.getBlock());
    }

    public void serverTick(ServerLevel level) {
        int every = RailSettings.signalUpdateInterval();
        if (level.getGameTime() % every == Math.floorMod(worldPosition.asLong() + 1, every)) updateOccupied(level);
        if (holding != null) {
            tickHolding(level);
            return;
        }
        int interval = RailSettings.signalUpdateInterval();
        if (type().isPath()) {
            // the arm stays raised while the cleared train still holds the first block of its path
            RailNetwork net = RailNetwork.get(level);
            boolean cleared = clearedTrain != null && clearedTo != null && clearedTrain.equals(net.paths().owner(clearedTo));
            if (!cleared && clearedTrain != null) {
                clearedTrain = null;
                clearedTo = null;
                setChanged();
            }
            setRed(level, !cleared);
            return;
        }
        if (level.getGameTime() % interval == Math.floorMod(worldPosition.asLong(), interval)) {
            BlockState s = getBlockState();
            boolean red = !blockClear(level, worldPosition, s, facing(), null, 0);
            if (!red && s.getValue(SignalRailBlock.BOTH)) red = !blockClear(level, worldPosition, s, facing().getOpposite(), null, 0);
            setRed(level, red);
        }
    }

    private void tickHolding(ServerLevel level) {
        AbstractMinecart anchor = holding.anchor(level);
        if (anchor == null) {
            holding = null;
            setChanged();
            return;
        }
        List<AbstractMinecart> cars = Trains.cars(anchor);
        UUID train = Trains.trainId(anchor);
        Direction dir = holding.direction;
        boolean go;
        if (type().isPath()) {
            BlockPos to = RailNetwork.get(level).paths().tryReserve(level, anchor, worldPosition, dir);
            go = to != null;
            if (go) clear(level, train, to);
        } else {
            go = blockClear(level, worldPosition, getBlockState(), dir, train, 0);
            if (go) RailNetwork.get(level).reserve(section(level, dir), train);
        }
        if (go) {
            holding = null;
            setChanged();
            Trains.release(cars, anchor, dir);
            if (!type().isPath()) setRed(level, false);
        } else {
            Trains.hold(cars, anchor, worldPosition);
        }
    }

    public void releaseHeld(ServerLevel level) {
        if (holding == null) return;
        AbstractMinecart anchor = holding.anchor(level);
        if (anchor != null) Trains.release(Trains.cars(anchor), anchor, holding.direction);
        holding = null;
        setChanged();
    }

    private void setRed(ServerLevel level, boolean red) {
        BlockState s = getBlockState();
        if (s.hasProperty(SignalRailBlock.RED) && s.getValue(SignalRailBlock.RED) != red) {
            level.setBlock(worldPosition, s.setValue(SignalRailBlock.RED, red), Block.UPDATE_CLIENTS);
            level.updateNeighbourForOutputSignal(worldPosition, s.getBlock());
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (holding != null) tag.put("holding", holding.save());
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        holding = tag.contains("holding") ? Holding.load(tag.getCompound("holding")) : null;
    }
}
