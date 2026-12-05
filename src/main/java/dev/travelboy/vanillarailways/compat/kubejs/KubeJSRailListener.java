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

    @Override
    public boolean trainAssembling(ServerLevel level, BlockPos controls, @Nullable net.minecraft.world.entity.player.Player player, int cars) {
        if (!VanillaRailwaysJSEvents.TRAIN_ASSEMBLING.hasListeners()) return true;
        return !VanillaRailwaysJSEvents.TRAIN_ASSEMBLING.post(ScriptType.SERVER, new TrainAssemblingKubeEvent(level, controls, player, cars)).interruptFalse();
    }

    @Override
    public boolean trainCoupling(ServerLevel level, AbstractMinecart a, AbstractMinecart b) {
        if (!VanillaRailwaysJSEvents.TRAIN_COUPLING.hasListeners()) return true;
        return !VanillaRailwaysJSEvents.TRAIN_COUPLING.post(ScriptType.SERVER, new TrainCouplingKubeEvent(level, a, b)).interruptFalse();
    }

    @Nullable
    @Override
    public String trainNaming(ServerLevel level, AbstractMinecart car, String name, @Nullable net.minecraft.world.entity.player.Player player) {
        if (!VanillaRailwaysJSEvents.TRAIN_NAMING.hasListeners()) return name;
        TrainNamingKubeEvent e = new TrainNamingKubeEvent(level, car, name, player);
        if (VanillaRailwaysJSEvents.TRAIN_NAMING.post(ScriptType.SERVER, e).interruptFalse()) return null;
        return e.getName();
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
