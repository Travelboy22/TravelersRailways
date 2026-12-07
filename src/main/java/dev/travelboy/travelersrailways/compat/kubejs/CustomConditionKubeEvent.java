package dev.travelboy.travelersrailways.compat.kubejs;

import dev.latvian.mods.kubejs.level.KubeLevelEvent;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.vehicle.AbstractMinecart;
import net.minecraft.world.level.Level;

import java.util.List;

/**
 * KubeJS event {@code TravelersRailwaysEvents.customCondition(id, event => ...)}: a train waits at a station
 * on a "custom" condition with this id; the script calls {@code setMet(true)} to let it leave.
 */
public class CustomConditionKubeEvent implements KubeLevelEvent {
    private final ServerLevel level;
    private final BlockPos pos;
    private final String station;
    private final String id;
    private final AbstractMinecart cart;
    private final List<AbstractMinecart> cars;
    private final int waitedTicks;
    private boolean met;

    public CustomConditionKubeEvent(ServerLevel level, BlockPos pos, String station, String id, AbstractMinecart cart,
                                    List<AbstractMinecart> cars, int waitedTicks) {
        this.level = level;
        this.pos = pos;
        this.station = station;
        this.id = id;
        this.cart = cart;
        this.cars = cars;
        this.waitedTicks = waitedTicks;
    }

    @Override public Level getLevel() { return level; }
    public BlockPos getPos() { return pos; }
    public String getStation() { return station; }
    public String getId() { return id; }
    public AbstractMinecart getCart() { return cart; }
    public List<AbstractMinecart> getCars() { return cars; }
    public int getWaitedTicks() { return waitedTicks; }
    public boolean isMet() { return met; }
    /** true lets the train leave (once all other conditions are met too). Checked every tick. */
    public void setMet(boolean met) { this.met = met; }
}
