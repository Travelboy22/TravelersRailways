package dev.travelboy.vanillarailways.compat.kubejs;

import dev.latvian.mods.kubejs.script.ScriptType;
import dev.travelboy.vanillarailways.api.RailEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.vehicle.AbstractMinecart;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** Bridges Vanilla Railways' Java hooks to KubeJS server events. */
final class KubeJSRailListener implements RailEvents.Listener {

    @Override
    public void trainArrived(ServerLevel level, BlockPos station, String name, AbstractMinecart cart, List<AbstractMinecart> cars) {
        if (VanillaRailwaysJSEvents.TRAIN_ARRIVED.hasListeners()) {
            VanillaRailwaysJSEvents.TRAIN_ARRIVED.post(ScriptType.SERVER, new TrainStationKubeEvent(level, station, name, cart, cars));
        }
    }

    @Override
    public void trainDeparted(ServerLevel level, BlockPos station, String name, AbstractMinecart cart, List<AbstractMinecart> cars) {
        if (VanillaRailwaysJSEvents.TRAIN_DEPARTED.hasListeners()) {
            VanillaRailwaysJSEvents.TRAIN_DEPARTED.post(ScriptType.SERVER, new TrainStationKubeEvent(level, station, name, cart, cars));
        }
    }

    @Nullable
    @Override
    public Direction junctionRoute(ServerLevel level, BlockPos junction, AbstractMinecart cart, Direction enteredFrom, List<Direction> exits,
                                   @Nullable Direction chosen, @Nullable String target) {
        if (!VanillaRailwaysJSEvents.JUNCTION_ROUTE.hasListeners()) return null;
        JunctionRouteKubeEvent e = new JunctionRouteKubeEvent(level, junction, cart, enteredFrom, exits, chosen, target);
        VanillaRailwaysJSEvents.JUNCTION_ROUTE.post(ScriptType.SERVER, e);
        return e.getExit();
    }

    @Nullable
    @Override
    public Boolean customCondition(ServerLevel level, BlockPos station, String name, String id, AbstractMinecart cart,
                                   List<AbstractMinecart> cars, int waited) {
        if (!VanillaRailwaysJSEvents.CUSTOM_CONDITION.hasListeners(id)) return null;
        CustomConditionKubeEvent e = new CustomConditionKubeEvent(level, station, name, id, cart, cars, waited);
        VanillaRailwaysJSEvents.CUSTOM_CONDITION.post(ScriptType.SERVER, id, e);
        return e.isMet();
    }
}
