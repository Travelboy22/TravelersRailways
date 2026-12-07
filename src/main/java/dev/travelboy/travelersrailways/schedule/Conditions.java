package dev.travelboy.travelersrailways.schedule;

import dev.travelboy.travelersrailways.TravelersRailways;
import dev.travelboy.travelersrailways.api.RailEvents;
import dev.travelboy.travelersrailways.block.StationBlockEntity;
import dev.travelboy.travelersrailways.train.Cargo;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.vehicle.AbstractMinecart;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Checks the wait conditions of a stop. All of them must hold. A stop without conditions departs at once. */
public final class Conditions {
    private Conditions() {}

    private static final Set<String> WARNED = new HashSet<>();

    public static boolean allMet(ServerLevel level, StationBlockEntity station, ScheduleEntry entry, AbstractMinecart anchor,
                                 List<AbstractMinecart> cars, int waited, int cargoUnchanged, Cargo.Stats cargo) {
        for (WaitCondition c : entry.conditions()) {
            if (!met(level, station, c, anchor, cars, waited, cargoUnchanged, cargo)) return false;
        }
        return true;
    }

    public static boolean met(ServerLevel level, StationBlockEntity station, WaitCondition c, AbstractMinecart anchor,
                              List<AbstractMinecart> cars, int waited, int cargoUnchanged, Cargo.Stats cargo) {
        return switch (c.type()) {
            case TIME -> waited >= c.ticks();
            case CARGO_FULL -> cargo.full();
            case CARGO_EMPTY -> cargo.empty();
            case CARGO_IDLE -> cargoUnchanged >= c.ticks();
            case REDSTONE_ON -> level.hasNeighborSignal(station.getBlockPos());
            case REDSTONE_OFF -> !level.hasNeighborSignal(station.getBlockPos());
            case STATION_OCCUPIED -> stationOccupied(level, station, c.text());
            case STATION_FREE -> !stationOccupied(level, station, c.text());
            case CUSTOM -> {
                Boolean b = RailEvents.custom(level, station.getBlockPos(), station.getStationName(), c.text(), anchor, cars, waited);
                if (b == null) {
                    if (WARNED.add(c.text())) {
                        TravelersRailways.LOGGER.warn("No script handles the custom wait condition '{}'; treating it as met", c.text());
                    }
                    yield true;
                }
                yield b;
            }
        };
    }

    private static boolean stationOccupied(ServerLevel level, StationBlockEntity self, String name) {
        for (StationBlockEntity be : StationBlockEntity.loaded(level)) {
            if (be != self && be.isHolding() && StationNames.matches(name, be.getStationName())) return true;
        }
        return false;
    }
}
