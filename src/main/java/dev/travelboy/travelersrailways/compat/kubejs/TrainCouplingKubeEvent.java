package dev.travelboy.travelersrailways.compat.kubejs;

import dev.latvian.mods.kubejs.level.KubeLevelEvent;
import dev.travelboy.travelersrailways.api.TravelersRailwaysAPI;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.vehicle.AbstractMinecart;
import net.minecraft.world.level.Level;

import java.util.List;

/** Two trains are about to be coupled into one: {@code event.cancel()} stops it. */
public class TrainCouplingKubeEvent implements KubeLevelEvent {
    private final ServerLevel level;
    private final AbstractMinecart first, second;

    public TrainCouplingKubeEvent(ServerLevel level, AbstractMinecart first, AbstractMinecart second) {
        this.level = level;
        this.first = first;
        this.second = second;
    }

    @Override public Level getLevel() { return level; }
    /** A car of the first train (the one the Coupler was used on first, or the vehicle just placed). */
    public AbstractMinecart getFirst() { return first; }
    /** A car of the second train. */
    public AbstractMinecart getSecond() { return second; }
    public List<AbstractMinecart> getFirstCars() { return TravelersRailwaysAPI.getTrainCars(first); }
    public List<AbstractMinecart> getSecondCars() { return TravelersRailwaysAPI.getTrainCars(second); }
}
