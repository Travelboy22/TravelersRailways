package dev.travelboy.travelersrailways.compat.railcraft;

import dev.travelboy.travelersrailways.train.TrainAdapter;
import dev.travelboy.travelersrailways.train.Trains;
import mods.railcraft.api.carts.RollingStock;
import mods.railcraft.world.entity.vehicle.locomotive.Locomotive;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.vehicle.AbstractMinecart;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Railcraft Reborn trains: Railcraft links any minecart (its own and vanilla ones) into trains. Holding idles every
 * running locomotive for a few ticks at a time, so it resumes on its own once the hold ends.
 * Only loaded when Railcraft Reborn is installed.
 */
public final class RailcraftAdapter implements TrainAdapter {
    private static final Trains.VanillaAdapter VANILLA = new Trains.VanillaAdapter();

    private static RollingStock stock(AbstractMinecart cart) {
        return cart.getCapability(RollingStock.CAPABILITY).resolve().orElse(null);
    }

    @Override
    public boolean handles(AbstractMinecart cart) {
        RollingStock s = stock(cart);
        return s != null && (s.isLinked() || cart instanceof Locomotive);
    }

    @Override
    public List<AbstractMinecart> cars(AbstractMinecart cart) {
        RollingStock s = stock(cart);
        List<AbstractMinecart> out = new ArrayList<>();
        if (s != null) s.train().entities().forEach(out::add);
        if (!out.contains(cart)) out.add(cart);
        return out;
    }

    @Override
    public UUID trainId(AbstractMinecart cart) {
        RollingStock s = stock(cart);
        return s != null ? s.train().id() : cart.getUUID();
    }

    @Override
    public void hold(List<AbstractMinecart> cars, AbstractMinecart anchor) {
        for (AbstractMinecart c : cars) if (c instanceof Locomotive loco) loco.forceIdle(4);
        VANILLA.hold(cars, anchor);
    }

    @Override
    public void release(List<AbstractMinecart> cars, AbstractMinecart anchor, Direction direction) {
        boolean running = false;
        for (AbstractMinecart c : cars) if (c instanceof Locomotive loco && loco.getMode() == Locomotive.Mode.RUNNING) running = true;
        if (!running) VANILLA.release(cars, anchor, direction);
    }
}
