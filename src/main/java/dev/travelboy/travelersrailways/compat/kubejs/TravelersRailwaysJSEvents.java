package dev.travelboy.travelersrailways.compat.kubejs;

import dev.latvian.mods.kubejs.event.EventGroup;
import dev.latvian.mods.kubejs.event.EventHandler;
import dev.latvian.mods.kubejs.event.EventTargetType;
import dev.latvian.mods.kubejs.event.TargetedEventHandler;

/**
 * The {@code TravelersRailwaysEvents} event group for KubeJS server scripts. Fired from KubeJSRailListener,
 * which turns the mod's own RailEvents hooks into KubeJS events.
 */
public interface TravelersRailwaysJSEvents {
    EventGroup GROUP = EventGroup.of("TravelersRailwaysEvents");

    /** A train stopped at a station of its schedule. */
    EventHandler TRAIN_ARRIVED = GROUP.server("trainArrived", () -> TrainStationKubeEvent.class);
    /** A train's wait conditions were met and it left the station. */
    EventHandler TRAIN_DEPARTED = GROUP.server("trainDeparted", () -> TrainStationKubeEvent.class);
    /** A cart reached a junction; call event.setExit('north'|'east'|...) to send it another way. */
    EventHandler JUNCTION_ROUTE = GROUP.server("junctionRoute", () -> JunctionRouteKubeEvent.class);
    /** Frames are about to become a built train; event.cancel() stops it. */
    EventHandler TRAIN_ASSEMBLING = GROUP.server("trainAssembling", () -> TrainAssemblingKubeEvent.class).hasResult();
    /** Two trains are about to be coupled; event.cancel() stops it. */
    EventHandler TRAIN_COUPLING = GROUP.server("trainCoupling", () -> TrainCouplingKubeEvent.class).hasResult();
    /** A player names a train with a name tag; event.setName(...) changes the name, event.cancel() refuses it. */
    EventHandler TRAIN_NAMING = GROUP.server("trainNaming", () -> TrainNamingKubeEvent.class).hasResult();
    /** Decides a "custom" wait condition with the given id: event.setMet(true) lets the train go. */
    TargetedEventHandler<String> CUSTOM_CONDITION = GROUP.server("customCondition", () -> CustomConditionKubeEvent.class)
        .supportsTarget(EventTargetType.STRING);
}
