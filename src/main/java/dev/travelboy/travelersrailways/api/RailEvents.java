package dev.travelboy.travelersrailways.api;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.vehicle.AbstractMinecart;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Hooks for scripts and other mods (the KubeJS integration is built on these). Listeners run on the server thread.
 */
public final class RailEvents {
    private RailEvents() {}

    public interface Listener {
        default void trainArrived(ServerLevel level, BlockPos station, String stationName, AbstractMinecart cart, List<AbstractMinecart> cars) {}

        default void trainDeparted(ServerLevel level, BlockPos station, String stationName, AbstractMinecart cart, List<AbstractMinecart> cars) {}

        /**
         * Lets a listener pick the exit of a junction. Return null to keep {@code chosen}.
         * @param target the station the train is heading to, or null for carts without a schedule
         */
        @Nullable
        default Direction junctionRoute(ServerLevel level, BlockPos junction, AbstractMinecart cart, Direction enteredFrom,
                                        List<Direction> exits, @Nullable Direction chosen, @Nullable String target) {
            return null;
        }

        /**
         * Decides a "custom" wait condition. Return null if this listener does not know the id.
         */
        /** Frames are about to become a train. Return false to stop it (the player is told it was blocked). */
        default boolean trainAssembling(ServerLevel level, BlockPos controls, @Nullable net.minecraft.world.entity.player.Player player, int cars) {
            return true;
        }

        /** Two trains are about to be coupled. Return false to stop it. */
        default boolean trainCoupling(ServerLevel level, AbstractMinecart a, AbstractMinecart b) {
            return true;
        }

        /** A player names a train with a name tag. Return the name to use (possibly changed), or null to refuse it. */
        @Nullable
        default String trainNaming(ServerLevel level, AbstractMinecart car, String name, @Nullable net.minecraft.world.entity.player.Player player) {
            return name;
        }

        @Nullable
        default Boolean customCondition(ServerLevel level, BlockPos station, String stationName, String id,
                                        AbstractMinecart cart, List<AbstractMinecart> cars, int waitedTicks) {
            return null;
        }
    }

    private static final List<Listener> LISTENERS = new CopyOnWriteArrayList<>();

    public static void register(Listener l) {
        LISTENERS.add(l);
    }

    public static void arrived(ServerLevel level, BlockPos station, String name, AbstractMinecart cart, List<AbstractMinecart> cars) {
        for (Listener l : LISTENERS) safe(() -> l.trainArrived(level, station, name, cart, cars));
    }

    public static void departed(ServerLevel level, BlockPos station, String name, AbstractMinecart cart, List<AbstractMinecart> cars) {
        for (Listener l : LISTENERS) safe(() -> l.trainDeparted(level, station, name, cart, cars));
    }

    @Nullable
    public static Direction junction(ServerLevel level, BlockPos pos, AbstractMinecart cart, Direction entered, List<Direction> exits,
                                     @Nullable Direction chosen, @Nullable String target) {
        Direction result = chosen;
        for (Listener l : LISTENERS) {
            try {
                Direction d = l.junctionRoute(level, pos, cart, entered, exits, result, target);
                if (d != null && exits.contains(d)) result = d;
            } catch (Throwable t) {
                dev.travelboy.travelersrailways.TravelersRailways.LOGGER.error("Traveler's Railways junction listener failed", t);
            }
        }
        return result;
    }

    public static boolean assembling(ServerLevel level, BlockPos controls, @Nullable net.minecraft.world.entity.player.Player player, int cars) {
        for (Listener l : LISTENERS) {
            try {
                if (!l.trainAssembling(level, controls, player, cars)) return false;
            } catch (Throwable t) {
                dev.travelboy.travelersrailways.TravelersRailways.LOGGER.error("Traveler's Railways assembly listener failed", t);
            }
        }
        return true;
    }

    public static boolean coupling(ServerLevel level, AbstractMinecart a, AbstractMinecart b) {
        for (Listener l : LISTENERS) {
            try {
                if (!l.trainCoupling(level, a, b)) return false;
            } catch (Throwable t) {
                dev.travelboy.travelersrailways.TravelersRailways.LOGGER.error("Traveler's Railways coupling listener failed", t);
            }
        }
        return true;
    }

    /** The name a train ends up with, or null if a listener refused it. */
    @Nullable
    public static String naming(ServerLevel level, AbstractMinecart car, String name, @Nullable net.minecraft.world.entity.player.Player player) {
        String result = name;
        for (Listener l : LISTENERS) {
            try {
                result = l.trainNaming(level, car, result, player);
                if (result == null) return null;
            } catch (Throwable t) {
                dev.travelboy.travelersrailways.TravelersRailways.LOGGER.error("Traveler's Railways naming listener failed", t);
            }
        }
        return result;
    }

    /** Null if nobody handled the id. */
    @Nullable
    public static Boolean custom(ServerLevel level, BlockPos station, String name, String id, AbstractMinecart cart, List<AbstractMinecart> cars, int waited) {
        for (Listener l : LISTENERS) {
            try {
                Boolean b = l.customCondition(level, station, name, id, cart, cars, waited);
                if (b != null) return b;
            } catch (Throwable t) {
                dev.travelboy.travelersrailways.TravelersRailways.LOGGER.error("Traveler's Railways condition listener failed", t);
            }
        }
        return null;
    }

    private static void safe(Runnable r) {
        try {
            r.run();
        } catch (Throwable t) {
            dev.travelboy.travelersrailways.TravelersRailways.LOGGER.error("Traveler's Railways event listener failed", t);
        }
    }
}
