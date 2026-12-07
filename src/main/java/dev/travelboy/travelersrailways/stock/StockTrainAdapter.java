package dev.travelboy.travelersrailways.stock;

import dev.travelboy.travelersrailways.train.TrainAdapter;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.vehicle.AbstractMinecart;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Traveler's Railways' own trains: all cars of a train are one train, held and released through the train's brakes. */
public final class StockTrainAdapter implements TrainAdapter {
    @Override
    public boolean handles(AbstractMinecart cart) {
        return cart instanceof TrainCar;
    }

    @Override
    public List<AbstractMinecart> cars(AbstractMinecart cart) {
        List<AbstractMinecart> out = new ArrayList<>();
        Train t = ((TrainCar) cart).train();
        if (t == null || !(cart.level() instanceof ServerLevel level)) {
            out.add(cart);
            return out;
        }
        for (UUID u : t.cars) {
            Entity e = level.getEntity(u);
            if (e instanceof TrainCar c && !c.isRemoved()) out.add(c);
        }
        if (!out.contains(cart)) out.add(cart);
        return out;
    }

    @Override
    public UUID trainId(AbstractMinecart cart) {
        Train t = ((TrainCar) cart).train();
        return t == null ? cart.getUUID() : t.id;
    }

    @Override
    public void hold(List<AbstractMinecart> cars, AbstractMinecart anchor) {
        Train t = ((TrainCar) anchor).train();
        if (t != null) t.hold(anchor.level().getGameTime());
    }

    @Override
    public void release(List<AbstractMinecart> cars, AbstractMinecart anchor, Direction direction) {
        Train t = ((TrainCar) anchor).train();
        if (t != null) t.release();
    }
}
