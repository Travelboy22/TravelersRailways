package dev.travelboy.travelersrailways.rail;

import dev.travelboy.travelersrailways.api.RailSettings;
import dev.travelboy.travelersrailways.api.RailEvents;
import dev.travelboy.travelersrailways.block.JunctionRailBlock;
import dev.travelboy.travelersrailways.schedule.ScheduleEntry;
import dev.travelboy.travelersrailways.schedule.TrainState;
import dev.travelboy.travelersrailways.train.Trains;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.vehicle.AbstractMinecart;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.RailShape;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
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

        Direction exit = decide(level, pos, cart, entered, exits, state.getValue(JunctionRailBlock.POWERED));

        RailShape shape = RailGeometry.shapeBetween(entered, exit);
        if (shape == null) return current;
        net.rememberCart(cart, pos, shape, now);
        if (current != shape) level.setBlock(pos, state.setValue(JunctionRailBlock.SHAPE, shape), Block.UPDATE_CLIENTS);
        return shape;
    }

    /**
     * Which way a cart arriving through {@code entered} leaves a junction or switch at {@code pos}: the way an earlier
     * car of its train went, the way its driver steers, towards its next stop, or (without a schedule) straight on,
     * turning when {@code powered}. Remembered for the rest of the train.
     */
    public static Direction decide(ServerLevel level, BlockPos pos, AbstractMinecart cart, Direction entered, List<Direction> exits, boolean powered) {
        RailNetwork net = RailNetwork.get(level);
        long now = level.getGameTime();
        UUID train = Trains.trainId(cart);
        Direction steered = dev.travelboy.travelersrailways.stock.TrainSteering.exitFor(cart, entered, exits);
        Direction exit = steered != null ? steered : net.trainDecision(train, cart, pos, entered, now);
        if (steered != null) {
            net.rememberTrain(train, cart, pos, entered, steered, now);
        } else if (exit == null || !exits.contains(exit)) {
            String target = null;
            exit = null;
            TrainState ts = Trains.state(cart);
            ScheduleEntry entry = ts == null ? null : ts.current();
            if (entry != null && !entry.station().isEmpty()) {
                target = entry.station();
                exit = chooseByCost(level, net, pos, entered, target, exits, train);
                if (exit != null) dev.travelboy.travelersrailways.book.RailwayTrigger.fireNear(level, pos, "train_routed");
            }
            if (exit == null) exit = defaultExit(powered, entered, exits);
            exit = RailEvents.junction(level, pos, cart, entered, List.copyOf(exits), exit, target);
            if (exit == null || !exits.contains(exit)) exit = defaultExit(powered, entered, exits);
            net.rememberTrain(train, cart, pos, entered, exit, now);
        }
        return exit;
    }

    /**
     * The exit a train arriving through {@code entered} will most likely take, without changing anything: used by
     * trains looking ahead for signals and stations beyond a junction. Null if the junction has no other exit.
     */
    @Nullable
    public static Direction predictExit(ServerLevel level, BlockPos pos, BlockState state, AbstractMinecart cart, UUID train,
                                        Direction entered, @Nullable ScheduleEntry entry) {
        List<Direction> exits = Nodes.exits(level, pos, entered);
        if (exits.isEmpty()) return null;
        if (exits.size() == 1) return exits.get(0);
        if (cart instanceof dev.travelboy.travelersrailways.stock.TrainCar car && car.train() != null && car.train().manual()) {
            Direction moving = entered.getOpposite();
            Direction want = switch (car.train().steer()) {
                case LEFT -> moving.getCounterClockWise();
                case RIGHT -> moving.getClockWise();
                default -> moving;
            };
            return exits.contains(want) ? want : exits.contains(moving) ? moving : exits.get(0);
        }
        RailNetwork net = RailNetwork.get(level);
        Direction remembered = net.peekTrainDecision(train, pos, entered, level.getGameTime());
        if (remembered != null && exits.contains(remembered)) return remembered;
        if (entry != null && !entry.station().isEmpty()) {
            Direction d = chooseByCost(level, net, pos, entered, entry.station(), exits, train);
            if (d != null) return d;
        }
        if (RailcraftSwitches.is(state)) {
            // a Railcraft switch nobody throws for this train: the way it is set now
            Direction now = RailcraftSwitches.currentExit(level, pos, state, entered);
            if (now != null && exits.contains(now)) return now;
        }
        return defaultExit(Nodes.powered(level, pos), entered, exits);
    }

    /** How much longer (in blocks) a free alternative may be before a train waits for the shortest way instead. */

    /**
     * The exit towards the train's next stop: the shortest one, unless it leads straight to a busy platform or a red
     * signal and another way to a matching station is free and not much longer (so trains spread over platforms).
     */
    @Nullable
    static Direction chooseByCost(ServerLevel level, RailNetwork net, BlockPos pos, Direction entered, String target,
                                  List<Direction> exits, UUID train) {
        Map<Direction, Integer> costs = net.routeCosts(pos, entered, target);
        List<Direction> reach = new ArrayList<>(costs.keySet());
        reach.retainAll(exits);
        if (reach.isEmpty()) return null;
        reach.sort(Comparator.comparingInt(costs::get));
        Direction best = reach.get(0);
        if (reach.size() == 1 || !busyAhead(level, pos, best, train)) return best;
        int limit = costs.get(best) + RailSettings.get("junctionFreeDetour").intValue();
        for (Direction d : reach) {
            if (d == best || costs.get(d) > limit) continue;
            if (!busyAhead(level, pos, d, train)) return d;
        }
        return best;
    }

    /** True if the track from the junction through {@code exit} leads to a station holding another train, or a red block-family signal. */
    static boolean busyAhead(ServerLevel level, BlockPos junction, Direction exit, UUID train) {
        Switches.Leave leave = Nodes.leave(level, junction, exit);
        RailGeometry.Step step = leave == null ? null : leave.step();
        for (int i = 0; step != null && i < 128; i++) {
            BlockPos p = step.pos();
            BlockState s = level.getBlockState(p);
            if (Nodes.isNode(level, p)) return false;
            Direction travel = step.enteredFrom().getOpposite();
            if (s.getBlock() instanceof dev.travelboy.travelersrailways.block.SignalRailBlock) {
                if (!dev.travelboy.travelersrailways.block.SignalRailBlock.guards(s, travel)) return false;
                if (s.getValue(dev.travelboy.travelersrailways.block.SignalRailBlock.TYPE).isPath()) return false;
                return s.getValue(dev.travelboy.travelersrailways.block.SignalRailBlock.RED);
            }
            if (level.getBlockEntity(p) instanceof dev.travelboy.travelersrailways.block.StationBlockEntity st && st.isHolding()
                && st.holding() != null && !st.holding().train.equals(train)) return true;
            RailShape shape = RailGeometry.shapeAt(level, p);
            if (shape == null) return false;
            RailGeometry.Exit out = null;
            for (RailGeometry.Exit ex : RailGeometry.exits(shape)) if (ex.side() != step.enteredFrom()) out = ex;
            if (out == null) return false;
            step = RailGeometry.next(level, p, out.side(), out.up());
        }
        return false;
    }

    /** Without a schedule: straight on if possible; when powered, turn (right first). */
    public static Direction defaultExit(BlockState state, Direction entered, List<Direction> exits) {
        return defaultExit(state.hasProperty(JunctionRailBlock.POWERED) && state.getValue(JunctionRailBlock.POWERED), entered, exits);
    }

    public static Direction defaultExit(boolean powered, Direction entered, List<Direction> exits) {
        Direction moving = entered.getOpposite();
        Direction right = moving.getClockWise();
        Direction left = moving.getCounterClockWise();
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
