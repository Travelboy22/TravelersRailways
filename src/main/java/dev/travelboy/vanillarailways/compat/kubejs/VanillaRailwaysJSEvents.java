package dev.travelboy.vanillarailways.compat.kubejs;

import dev.latvian.mods.kubejs.event.EventGroup;
import dev.latvian.mods.kubejs.event.EventHandler;
import dev.latvian.mods.kubejs.event.EventTargetType;
import dev.latvian.mods.kubejs.event.TargetedEventHandler;

public interface VanillaRailwaysJSEvents {
    EventGroup GROUP = EventGroup.of("VanillaRailwaysEvents");

    /** A train stopped at a station of its schedule. */
    EventHandler TRAIN_ARRIVED = GROUP.server("trainArrived", () -> TrainStationKubeEvent.class);
    /** A train's wait conditions were met and it left the station. */
    EventHandler TRAIN_DEPARTED = GROUP.server("trainDeparted", () -> TrainStationKubeEvent.class);
    /** A cart reached a junction; call event.setExit('north'|'east'|...) to send it another way. */
    EventHandler JUNCTION_ROUTE = GROUP.server("junctionRoute", () -> JunctionRouteKubeEvent.class);
    /** Decides a "custom" wait condition with the given id: event.setMet(true) lets the train go. */
    TargetedEventHandler<String> CUSTOM_CONDITION = GROUP.server("customCondition", () -> CustomConditionKubeEvent.class)
        .supportsTarget(EventTargetType.STRING);
}
