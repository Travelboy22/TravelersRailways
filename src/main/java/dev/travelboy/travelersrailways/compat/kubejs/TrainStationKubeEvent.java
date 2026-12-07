package dev.travelboy.travelersrailways.compat.kubejs;

import dev.latvian.mods.kubejs.level.KubeLevelEvent;
import dev.travelboy.travelersrailways.api.TravelersRailwaysAPI;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.vehicle.AbstractMinecart;
import net.minecraft.world.level.Level;

import java.util.List;

/**
 * KubeJS events {@code trainArrived} and {@code trainDeparted}: a scheduled train stopped at, or left, a station.
 */
public class TrainStationKubeEvent implements KubeLevelEvent {
    private final ServerLevel level;
    private final BlockPos pos;
    private final String station;
    private final AbstractMinecart cart;
    private final List<AbstractMinecart> cars;

    public TrainStationKubeEvent(ServerLevel level, BlockPos pos, String station, AbstractMinecart cart, List<AbstractMinecart> cars) {
        this.level = level;
        this.pos = pos;
        this.station = station;
        this.cart = cart;
        this.cars = cars;
    }

    @Override public Level getLevel() { return level; }
    public BlockPos getPos() { return pos; }
    public String getStation() { return station; }
    /** The car standing on the station rail. */
    public AbstractMinecart getCart() { return cart; }
    public List<AbstractMinecart> getCars() { return cars; }
    /** The next stop after this event (for trainDeparted: where the train goes now). */
    public String getNextStop() { return TravelersRailwaysAPI.getCurrentStop(cart); }
}
