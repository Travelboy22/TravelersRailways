package dev.travelboy.travelersrailways.stock;

import net.minecraft.core.Direction;
import net.minecraft.world.entity.vehicle.AbstractMinecart;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** Junction choices of trains driven by a player: A and D pick the next turn, otherwise straight on. */
public final class TrainSteering {
    private TrainSteering() {}

    /** The exit a driven train takes at a junction, or null if the cart is not the front of a driven train. */
    @Nullable
    public static Direction exitFor(AbstractMinecart cart, Direction entered, List<Direction> exits) {
        if (!(cart instanceof TrainCar car)) return null;
        Train t = car.train();
        if (t == null || !t.manual || !t.isLeader(car)) return null;
        Direction moving = entered.getOpposite();
        Direction want = switch (t.steer) {
            case LEFT -> moving.getCounterClockWise();
            case RIGHT -> moving.getClockWise();
            default -> moving;
        };
        t.steer = Train.Steer.STRAIGHT;
        if (exits.contains(want)) return want;
        if (exits.contains(moving)) return moving;
        return null;
    }
}
