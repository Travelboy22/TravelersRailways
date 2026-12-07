package dev.travelboy.travelersrailways.compat.littlelogistics;

import dev.murad.shipping.capability.StallingCapability;
import dev.murad.shipping.entity.custom.train.AbstractTrainCarEntity;
import dev.murad.shipping.entity.custom.train.locomotive.AbstractLocomotiveEntity;
import dev.travelboy.travelersrailways.train.TrainAdapter;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.vehicle.AbstractMinecart;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Little Logistics trains: chained cars behind a locomotive. Holding uses the locomotive's own stall mechanism
 * (the same one Little Logistics' docks use), so the locomotive stops pushing and the whole chain stands still.
 * Only loaded when Little Logistics is installed.
 */
public final class LittleLogisticsAdapter implements TrainAdapter {

    @Override
    public boolean handles(AbstractMinecart cart) {
        return cart instanceof AbstractTrainCarEntity;
    }

    @Override
    public List<AbstractMinecart> cars(AbstractMinecart cart) {
        AbstractTrainCarEntity car = (AbstractTrainCarEntity) cart;
        List<AbstractMinecart> out = new ArrayList<>();
        var train = car.getTrain();
        if (train != null) for (AbstractTrainCarEntity c : train.asList()) out.add(c);
        if (!out.contains(cart)) out.add(cart);
        return out;
    }

    @Override
    public UUID trainId(AbstractMinecart cart) {
        var train = ((AbstractTrainCarEntity) cart).getTrain();
        if (train != null && train.getHead() != null) return train.getHead().getUUID();
        return cart.getUUID();
    }

    @Override
    public void hold(List<AbstractMinecart> cars, AbstractMinecart anchor) {
        for (AbstractMinecart c : cars) if (c instanceof AbstractLocomotiveEntity loco) loco.getCapability(StallingCapability.STALLING_CAPABILITY).ifPresent(StallingCapability::stall);
    }

    @Override
    public void release(List<AbstractMinecart> cars, AbstractMinecart anchor, Direction direction) {
        boolean hasLoco = false;
        for (AbstractMinecart c : cars) {
            if (c instanceof AbstractLocomotiveEntity loco) {
                loco.getCapability(StallingCapability.STALLING_CAPABILITY).ifPresent(StallingCapability::unstall);
                hasLoco = true;
            }
        }
        if (!hasLoco) {
            // unpowered Little Logistics cars: give them a push like a vanilla cart
            dev.travelboy.travelersrailways.train.Trains.VanillaAdapter v = new dev.travelboy.travelersrailways.train.Trains.VanillaAdapter();
            v.release(List.of(anchor), anchor, direction);
        }
    }
}
