package dev.travelboy.vanillarailways.block;

import dev.travelboy.vanillarailways.api.RailSettings;
import dev.travelboy.vanillarailways.init.ModBlockEntities;
import dev.travelboy.vanillarailways.rail.RailNetwork;
import dev.travelboy.vanillarailways.train.Trains;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.vehicle.AbstractMinecart;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.UUID;

public class SignalBlockEntity extends BlockEntity {
    @Nullable private Holding holding;

    public SignalBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.SIGNAL.get(), pos, state);
    }

    private Direction facing() {
        BlockState s = getBlockState();
        return s.hasProperty(SignalRailBlock.FACING) ? s.getValue(SignalRailBlock.FACING) : Direction.NORTH;
    }

    public RailNetwork.Section section(ServerLevel level) {
        return section(level, facing());
    }

    public RailNetwork.Section section(ServerLevel level, Direction dir) {
        return RailNetwork.get(level).section(worldPosition, dir);
    }

    private boolean anyOccupied(ServerLevel level) {
        RailNetwork net = RailNetwork.get(level);
        if (net.occupant(section(level, facing()), null) != null) return true;
        BlockState s = getBlockState();
        return s.hasProperty(SignalRailBlock.BOTH) && s.getValue(SignalRailBlock.BOTH)
            && net.occupant(section(level, facing().getOpposite()), null) != null;
    }

    public boolean isHolding() {
        return holding != null;
    }

    public void onCartPass(ServerLevel level, AbstractMinecart cart) {
        if (Trains.ignored(cart)) return;
        UUID train = Trains.trainId(cart);
        if (holding != null) {
            if (holding.train.equals(train)) cart.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
            return;
        }
        Direction dir = Holding.travelDirection(cart, worldPosition, facing().getAxis());
        if (!SignalRailBlock.guards(getBlockState(), dir)) return; // leaving the protected section, or going the other way
        RailNetwork net = RailNetwork.get(level);
        RailNetwork.Section section = section(level, dir);
        if (net.occupant(section, train) == null) {
            net.reserve(section, train);
            return;
        }
        holding = new Holding(train, cart.getUUID(), dir);
        Trains.hold(Trains.cars(cart), cart, worldPosition);
        setRed(level, true);
        setChanged();
    }

    public void serverTick(ServerLevel level) {
        if (holding != null) {
            AbstractMinecart anchor = holding.anchor(level);
            if (anchor == null) {
                holding = null;
                setChanged();
                return;
            }
            List<AbstractMinecart> cars = Trains.cars(anchor);
            RailNetwork net = RailNetwork.get(level);
            RailNetwork.Section section = section(level, holding.direction);
            UUID train = Trains.trainId(anchor);
            if (net.occupant(section, train) == null) {
                net.reserve(section, train);
                Direction dir = holding.direction;
                holding = null;
                setChanged();
                Trains.release(cars, anchor, dir);
                setRed(level, false);
            } else {
                Trains.hold(cars, anchor, worldPosition);
            }
            return;
        }
        if (level.getGameTime() % RailSettings.signalUpdateInterval() == Math.floorMod(worldPosition.asLong(), RailSettings.signalUpdateInterval())) {
            setRed(level, anyOccupied(level));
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
