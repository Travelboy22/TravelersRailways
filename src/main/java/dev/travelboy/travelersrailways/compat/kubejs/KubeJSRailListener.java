package dev.travelboy.travelersrailways.compat.kubejs;

import dev.latvian.mods.kubejs.script.ScriptType;
import dev.travelboy.travelersrailways.api.RailEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.vehicle.AbstractMinecart;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** Bridges Traveler's Railways' Java hooks to KubeJS server events. */
final class KubeJSRailListener implements RailEvents.Listener {

    @Override
    public void trainArrived(ServerLevel level, BlockPos station, String name, AbstractMinecart cart, List<AbstractMinecart> cars) {
        if (TravelersRailwaysJSEvents.TRAIN_ARRIVED.hasListeners()) {
            TravelersRailwaysJSEvents.TRAIN_ARRIVED.post(ScriptType.SERVER, new TrainStationKubeEvent(level, station, name, cart, cars));
        }
    }

    @Override
    public void trainDeparted(ServerLevel level, BlockPos station, String name, AbstractMinecart cart, List<AbstractMinecart> cars) {
        if (TravelersRailwaysJSEvents.TRAIN_DEPARTED.hasListeners()) {
            TravelersRailwaysJSEvents.TRAIN_DEPARTED.post(ScriptType.SERVER, new TrainStationKubeEvent(level, station, name, cart, cars));
        }
    }

    @Nullable
    @Override
    public Direction junctionRoute(ServerLevel level, BlockPos junction, AbstractMinecart cart, Direction enteredFrom, List<Direction> exits,
                                   @Nullable Direction chosen, @Nullable String target) {
        if (!TravelersRailwaysJSEvents.JUNCTION_ROUTE.hasListeners()) return null;
        JunctionRouteKubeEvent e = new JunctionRouteKubeEvent(level, junction, cart, enteredFrom, exits, chosen, target);
        TravelersRailwaysJSEvents.JUNCTION_ROUTE.post(ScriptType.SERVER, e);
        return e.getExit();
    }

    @Override
    public boolean trainAssembling(ServerLevel level, BlockPos controls, @Nullable net.minecraft.world.entity.player.Player player, int cars) {
        if (!TravelersRailwaysJSEvents.TRAIN_ASSEMBLING.hasListeners()) return true;
        return !TravelersRailwaysJSEvents.TRAIN_ASSEMBLING.post(ScriptType.SERVER, new TrainAssemblingKubeEvent(level, controls, player, cars)).interruptFalse();
    }

    @Override
    public boolean trainCoupling(ServerLevel level, AbstractMinecart a, AbstractMinecart b) {
        if (!TravelersRailwaysJSEvents.TRAIN_COUPLING.hasListeners()) return true;
        return !TravelersRailwaysJSEvents.TRAIN_COUPLING.post(ScriptType.SERVER, new TrainCouplingKubeEvent(level, a, b)).interruptFalse();
    }

    @Nullable
    @Override
    public String trainNaming(ServerLevel level, AbstractMinecart car, String name, @Nullable net.minecraft.world.entity.player.Player player) {
        if (!TravelersRailwaysJSEvents.TRAIN_NAMING.hasListeners()) return name;
        TrainNamingKubeEvent e = new TrainNamingKubeEvent(level, car, name, player);
        if (TravelersRailwaysJSEvents.TRAIN_NAMING.post(ScriptType.SERVER, e).interruptFalse()) return null;
        return e.getName();
    }

    @Nullable
    @Override
    public Boolean customCondition(ServerLevel level, BlockPos station, String name, String id, AbstractMinecart cart,
                                   List<AbstractMinecart> cars, int waited) {
        if (!TravelersRailwaysJSEvents.CUSTOM_CONDITION.hasListeners(id)) return null;
        CustomConditionKubeEvent e = new CustomConditionKubeEvent(level, station, name, id, cart, cars, waited);
        TravelersRailwaysJSEvents.CUSTOM_CONDITION.post(ScriptType.SERVER, id, e);
        return e.isMet();
    }
}
