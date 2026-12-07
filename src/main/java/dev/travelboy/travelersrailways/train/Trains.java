package dev.travelboy.travelersrailways.train;

import dev.travelboy.travelersrailways.api.RailSettings;
import dev.travelboy.travelersrailways.init.ModTags;
import dev.travelboy.travelersrailways.schedule.TrainState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.vehicle.AbstractMinecart;
import net.minecraft.world.entity.vehicle.MinecartFurnace;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;

/** Entry point for everything train-related: grouping cars, finding the schedule, holding and releasing. */
public final class Trains {
    private Trains() {}

    private static final List<TrainAdapter> ADAPTERS = new CopyOnWriteArrayList<>();
    private static final TrainAdapter VANILLA = new VanillaAdapter();

    /** Integrations register here. Adapters registered later are asked first. */
    public static void register(TrainAdapter adapter) {
        ADAPTERS.add(0, adapter);
    }

    public static TrainAdapter adapter(AbstractMinecart cart) {
        for (TrainAdapter a : ADAPTERS) {
            try {
                if (a.handles(cart)) return a;
            } catch (Throwable ignored) {
                // a broken integration must never break vanilla carts
            }
        }
        return VANILLA;
    }

    public static boolean ignored(AbstractMinecart cart) {
        return cart.getType().is(ModTags.IGNORED_CARTS);
    }

    public static List<AbstractMinecart> cars(AbstractMinecart cart) {
        List<AbstractMinecart> cars = adapter(cart).cars(cart);
        if (cars.isEmpty()) return List.of(cart);
        return cars;
    }

    /** The car of the train that carries a schedule, or null if none does. */
    @Nullable
    public static AbstractMinecart carrier(List<AbstractMinecart> cars) {
        for (AbstractMinecart c : cars) if (TrainState.hasSchedule(c)) return c;
        return null;
    }

    @Nullable
    public static TrainState state(AbstractMinecart cart) {
        AbstractMinecart carrier = carrier(cars(cart));
        return carrier == null ? null : TrainState.get(carrier);
    }

    public static UUID trainId(AbstractMinecart cart) {
        List<AbstractMinecart> cars = cars(cart);
        AbstractMinecart carrier = carrier(cars);
        if (carrier != null) return carrier.getUUID();
        return adapter(cart).trainId(cart);
    }

    /**
     * True while one of this mod's own trains is still rolling towards the middle of a station or signal rail. Such a
     * train brakes onto the middle by itself, so it is held only once it gets there, instead of being pulled forward.
     */
    public static boolean stillArriving(AbstractMinecart cart, BlockPos at, net.minecraft.core.Direction dir) {
        if (!(cart instanceof dev.travelboy.travelersrailways.stock.TrainCar car)) return false;
        dev.travelboy.travelersrailways.stock.Train t = car.train();
        if (t == null || t.speed() <= 1.0E-4) return false;
        double off = (cart.getX() - (at.getX() + 0.5)) * dir.getStepX() + (cart.getZ() - (at.getZ() + 0.5)) * dir.getStepZ();
        return off < -0.05;
    }

    /** Stops the train and keeps the anchor car centred on {@code at}. */
    public static void hold(List<AbstractMinecart> cars, AbstractMinecart anchor, BlockPos at) {
        Vec3 c = Vec3.atBottomCenterOf(at);
        if (anchor.position().distanceToSqr(c.x, anchor.getY(), c.z) > 1.0E-4) anchor.setPos(c.x, anchor.getY(), c.z);
        for (AbstractMinecart car : cars) car.setDeltaMovement(Vec3.ZERO);
        try {
            adapter(anchor).hold(cars, anchor);
        } catch (Throwable ignored) {
        }
    }

    public static void release(List<AbstractMinecart> cars, AbstractMinecart anchor, Direction direction) {
        try {
            adapter(anchor).release(cars, anchor, direction);
        } catch (Throwable ignored) {
            VANILLA.release(cars, anchor, direction);
        }
    }

    /** Default behaviour for plain carts: every cart is its own train; furnace carts get their push back. */
    public static final class VanillaAdapter implements TrainAdapter {
        @Override public boolean handles(AbstractMinecart cart) { return true; }

        @Override public List<AbstractMinecart> cars(AbstractMinecart cart) {
            List<AbstractMinecart> l = new ArrayList<>(1);
            l.add(cart);
            return l;
        }

        @Override public UUID trainId(AbstractMinecart cart) { return cart.getUUID(); }

        @Override public void hold(List<AbstractMinecart> cars, AbstractMinecart anchor) {
            for (AbstractMinecart car : cars) {
                if (car instanceof MinecartFurnace f) {
                    f.xPush = 0;
                    f.zPush = 0;
                }
            }
        }

        @Override public void release(List<AbstractMinecart> cars, AbstractMinecart anchor, Direction direction) {
            double speed = RailSettings.departSpeed();
            for (AbstractMinecart car : cars) {
                if (car instanceof MinecartFurnace f) {
                    // the furnace cart pushes itself again if it still has fuel
                    f.xPush = direction.getStepX();
                    f.zPush = direction.getStepZ();
                }
                car.setDeltaMovement(direction.getStepX() * speed, car.getDeltaMovement().y, direction.getStepZ() * speed);
            }
        }
    }
}
