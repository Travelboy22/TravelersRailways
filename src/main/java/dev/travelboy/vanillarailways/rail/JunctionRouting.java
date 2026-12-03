package dev.travelboy.vanillarailways.rail;

import dev.travelboy.vanillarailways.api.RailEvents;
import dev.travelboy.vanillarailways.block.JunctionRailBlock;
import dev.travelboy.vanillarailways.schedule.ScheduleEntry;
import dev.travelboy.vanillarailways.schedule.TrainState;
import dev.travelboy.vanillarailways.train.Trains;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.vehicle.AbstractMinecart;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.RailShape;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Decides which way a junction sends a cart. */
public final class JunctionRouting {
    private JunctionRouting() {}

    public static RailShape shapeFor(ServerLevel level, BlockPos pos, BlockState state, AbstractMinecart cart) {
        RailNetwork net = RailNetwork.get(level);
        long now = level.getGameTime();
        RailShape current = state.getValue(JunctionRailBlock.SHAPE);

        RailShape remembered = net.cartDecision(cart, pos, now);
        if (remembered != null) return remembered;
        if (Trains.ignored(cart)) return current;

        List<Direction> sides = RailGeometry.connectedSides(level, pos);
        Direction moving = RailGeometry.motionDirection(cart);
        Direction entered = moving != null ? moving.getOpposite() : null;
        if (entered == null || !sides.contains(entered)) {
            Direction edge = nearestEdge(cart, pos);
            if (sides.contains(edge)) entered = edge;
            else return current;
        }
        List<Direction> exits = new ArrayList<>(sides);
        exits.remove(entered);
        if (exits.isEmpty()) return current;

        UUID train = Trains.trainId(cart);
        Direction exit = net.trainDecision(train, cart, pos, entered, now);
        if (exit == null || !exits.contains(exit)) {
            String target = null;
            exit = null;
            TrainState ts = Trains.state(cart);
            ScheduleEntry entry = ts == null ? null : ts.current();
            if (entry != null && !entry.station().isEmpty()) {
                target = entry.station();
                exit = net.route(pos, entered, target).filter(exits::contains).orElse(null);
            }
            if (exit == null) exit = defaultExit(state, entered, exits);
            exit = RailEvents.junction(level, pos, cart, entered, List.copyOf(exits), exit, target);
            if (exit == null || !exits.contains(exit)) exit = defaultExit(state, entered, exits);
            net.rememberTrain(train, cart, pos, entered, exit, now);
        }

        RailShape shape = RailGeometry.shapeBetween(entered, exit);
        if (shape == null) return current;
        net.rememberCart(cart, pos, shape, now);
        if (current != shape) level.setBlock(pos, state.setValue(JunctionRailBlock.SHAPE, shape), Block.UPDATE_CLIENTS);
        return shape;
    }

    /** Without a schedule: straight on if possible; when powered, turn (right first). */
    public static Direction defaultExit(BlockState state, Direction entered, List<Direction> exits) {
        Direction moving = entered.getOpposite();
        Direction right = moving.getClockWise();
        Direction left = moving.getCounterClockWise();
        boolean powered = state.hasProperty(JunctionRailBlock.POWERED) && state.getValue(JunctionRailBlock.POWERED);
        Direction[] order = powered ? new Direction[]{right, left, moving} : new Direction[]{moving, right, left};
        for (Direction d : order) if (exits.contains(d)) return d;
        return exits.get(0);
    }

    @Nullable
    static Direction nearestEdge(AbstractMinecart cart, BlockPos pos) {
        double dx = cart.getX() - (pos.getX() + 0.5);
        double dz = cart.getZ() - (pos.getZ() + 0.5);
        if (Math.abs(dx) > Math.abs(dz)) return dx > 0 ? Direction.EAST : Direction.WEST;
        return dz > 0 ? Direction.SOUTH : Direction.NORTH;
    }
}
