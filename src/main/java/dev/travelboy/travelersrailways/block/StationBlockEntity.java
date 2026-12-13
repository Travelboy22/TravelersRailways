package dev.travelboy.travelersrailways.block;

import dev.travelboy.travelersrailways.api.RailEvents;
import dev.travelboy.travelersrailways.api.RailSettings;
import dev.travelboy.travelersrailways.init.ModBlockEntities;
import dev.travelboy.travelersrailways.rail.RailNetwork;
import dev.travelboy.travelersrailways.schedule.Conditions;
import dev.travelboy.travelersrailways.schedule.ScheduleEntry;
import dev.travelboy.travelersrailways.schedule.StationNames;
import dev.travelboy.travelersrailways.schedule.TrainState;
import dev.travelboy.travelersrailways.train.Cargo;
import dev.travelboy.travelersrailways.train.Trains;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.vehicle.AbstractMinecart;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.RailShape;
import org.jetbrains.annotations.Nullable;

import java.util.*;

/**
 * State of a Station Rail: the station's name, the train it is holding and the cargo watch used by the
 * "cargo idle" wait condition. Keeps a per-level list of loaded stations, which schedules, junction routing
 * and Station Boards use to find stations by name.
 */
public class StationBlockEntity extends BlockEntity {
    private static final Map<Level, Set<StationBlockEntity>> LOADED = new WeakHashMap<>();

    private String stationName = "";
    @Nullable private Holding holding;
    private long cargoHash;
    private int cargoUnchanged;
    private int comparator;

    public StationBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.STATION.get(), pos, state);
    }

    // ------------------------------------------------------------------ registry of loaded stations

    public static synchronized List<StationBlockEntity> loaded(Level level) {
        Set<StationBlockEntity> set = LOADED.get(level);
        return set == null ? List.of() : new ArrayList<>(set);
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (level != null && !level.isClientSide) {
            synchronized (StationBlockEntity.class) {
                LOADED.computeIfAbsent(level, l -> new HashSet<>()).add(this);
            }
        }
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        unregister();
    }

    @Override
    public void onChunkUnloaded() {
        super.onChunkUnloaded();
        unregister();
    }

    private void unregister() {
        if (level != null) {
            synchronized (StationBlockEntity.class) {
                Set<StationBlockEntity> set = LOADED.get(level);
                if (set != null) set.remove(this);
            }
        }
    }

    // ------------------------------------------------------------------ name

    public String getStationName() {
        return stationName;
    }

    public void setStationName(String name) {
        String clean = StationNames.clean(name);
        if (clean.equals(stationName)) return;
        stationName = clean;
        setChanged();
        if (level != null) {
            RailNetwork.get(level).invalidate();
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    // ------------------------------------------------------------------ trains

    public boolean isHolding() {
        return holding != null;
    }

    @Nullable
    public Holding holding() {
        return holding;
    }

    public int comparatorOutput() {
        return comparator;
    }

    private Direction.Axis axis() {
        BlockState s = getBlockState();
        if (!s.hasProperty(StationRailBlock.SHAPE)) return Direction.Axis.Z;
        RailShape shape = s.getValue(StationRailBlock.SHAPE);
        return shape == RailShape.EAST_WEST || shape == RailShape.ASCENDING_EAST || shape == RailShape.ASCENDING_WEST ? Direction.Axis.X : Direction.Axis.Z;
    }

    /** Called every tick a cart is on this rail. */
    public void onCartPass(ServerLevel level, AbstractMinecart cart) {
        if (Trains.ignored(cart)) return;
        long now = level.getGameTime();
        List<AbstractMinecart> cars = Trains.cars(cart);
        if (holding != null) {
            if (holding.train.equals(Trains.trainId(cart))) cart.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
            return;
        }
        AbstractMinecart carrier = Trains.carrier(cars);
        if (carrier == null) return;
        TrainState state = TrainState.get(carrier);
        if (state == null) return;
        if (state.justDeparted(worldPosition, now, RailSettings.departGraceTicks())) {
            state.touchDeparted(now);
            return;
        }
        ScheduleEntry entry = state.current();
        if (entry == null || stationName.isEmpty() || !entry.matches(stationName)) return;

        Direction dir = Holding.travelDirection(cart, worldPosition, axis());
        if (Trains.stillArriving(cart, worldPosition, dir)) return;
        holding = new Holding(carrier.getUUID(), cart.getUUID(), dir);
        cargoHash = Cargo.stats(cars).hash();
        cargoUnchanged = 0;
        Trains.hold(cars, cart, worldPosition);
        updateOutputs(level, cars);
        setChanged();
        dev.travelboy.travelersrailways.schedule.Timetable.arrived(carrier, stationName, now);
        RailEvents.arrived(level, worldPosition, stationName, cart, cars);
        dev.travelboy.travelersrailways.book.RailwayTrigger.fireNear(level, worldPosition, "train_arrived");
    }

    public void serverTick(ServerLevel level) {
        if (holding == null) return;
        AbstractMinecart anchor = holding.anchor(level);
        if (anchor == null || !(level.getEntity(holding.train) instanceof AbstractMinecart carrierCart) || carrierCart.isRemoved()) {
            // the train was broken up, picked up or unloaded
            clearHolding(level);
            return;
        }
        List<AbstractMinecart> cars = Trains.cars(anchor);
        TrainState state = TrainState.get(carrierCart);
        if (state == null || state.current() == null) {
            // schedule was removed while waiting: let the train go
            Trains.release(cars, anchor, holding.direction);
            clearHolding(level);
            return;
        }
        Trains.hold(cars, anchor, worldPosition);
        holding.waited++;

        Cargo.Stats stats = Cargo.stats(cars);
        if (stats.hash() != cargoHash) {
            cargoHash = stats.hash();
            cargoUnchanged = 0;
        } else cargoUnchanged++;
        if (holding.waited % 10 == 0) updateOutputs(level, cars);

        ScheduleEntry entry = state.current();
        if (Conditions.allMet(level, this, entry, anchor, cars, holding.waited, cargoUnchanged, stats)) {
            Direction dir = holding.direction;
            dev.travelboy.travelersrailways.schedule.Timetable.departed(carrierCart, stationName, state.index(), holding.waited, level.getGameTime());
            state.advance();
            TrainState after = TrainState.get(carrierCart);
            if (after != null) after.markDeparted(worldPosition, level.getGameTime());
            clearHolding(level);
            Trains.release(cars, anchor, dir);
            RailEvents.departed(level, worldPosition, stationName, anchor, cars);
        } else {
            setChanged();
        }
    }

    /** Lets a held train go without advancing its schedule (station broken). */
    public void releaseHeld(ServerLevel level) {
        if (holding == null) return;
        AbstractMinecart anchor = holding.anchor(level);
        if (anchor != null) Trains.release(Trains.cars(anchor), anchor, holding.direction);
        holding = null;
    }

    private void clearHolding(ServerLevel level) {
        holding = null;
        updateOutputs(level, List.of());
        setChanged();
    }

    private void updateOutputs(ServerLevel level, List<AbstractMinecart> cars) {
        int out = 0;
        if (holding != null) {
            Cargo.Stats s = Cargo.stats(cars);
            out = 1 + (int) Math.floor(s.fill() * 14);
        }
        BlockState bs = getBlockState();
        boolean occ = holding != null;
        if (bs.hasProperty(StationRailBlock.OCCUPIED) && bs.getValue(StationRailBlock.OCCUPIED) != occ) {
            level.setBlock(worldPosition, bs.setValue(StationRailBlock.OCCUPIED, occ), Block.UPDATE_CLIENTS);
        }
        if (out != comparator) {
            comparator = out;
            level.updateNeighbourForOutputSignal(worldPosition, getBlockState().getBlock());
        }
    }

    // ------------------------------------------------------------------ save / sync

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putString("name", stationName);
        if (holding != null) tag.put("holding", holding.save());
        tag.putInt("cargo_unchanged", cargoUnchanged);
        tag.putLong("cargo_hash", cargoHash);
        tag.putInt("comparator", comparator);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        stationName = StationNames.clean(tag.getString("name"));
        holding = tag.contains("holding") ? Holding.load(tag.getCompound("holding")) : null;
        cargoUnchanged = tag.getInt("cargo_unchanged");
        cargoHash = tag.getLong("cargo_hash");
        comparator = tag.getInt("comparator");
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        tag.putString("name", stationName);
        return tag;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
