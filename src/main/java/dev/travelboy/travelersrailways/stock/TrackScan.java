package dev.travelboy.travelersrailways.stock;

import dev.travelboy.travelersrailways.api.RailSettings;
import dev.travelboy.travelersrailways.block.JunctionRailBlock;
import dev.travelboy.travelersrailways.block.SignalBlockEntity;
import dev.travelboy.travelersrailways.block.SignalRailBlock;
import dev.travelboy.travelersrailways.block.StationBlockEntity;
import dev.travelboy.travelersrailways.block.TrackAnchorBlockEntity;
import dev.travelboy.travelersrailways.curve.Connection;
import dev.travelboy.travelersrailways.curve.CurveRiding;
import dev.travelboy.travelersrailways.curve.EndDir;
import dev.travelboy.travelersrailways.rail.RailGeometry;
import dev.travelboy.travelersrailways.schedule.ScheduleEntry;
import dev.travelboy.travelersrailways.schedule.TrainState;
import dev.travelboy.travelersrailways.train.Trains;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.vehicle.AbstractMinecart;
import net.minecraft.world.level.block.BaseRailBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.RailShape;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/**
 * Looks along the track ahead of a train for the nearest place it has to stop: its next station, a signal that
 * would hold it, another train, or the end of the line. The train uses the distance to brake in time, so it rolls
 * gently onto station and signal rails instead of being stopped dead.
 */
public final class TrackScan {
    private TrackScan() {}

    /**
     * @param distance distance from the leading car to the stopping point
     * @param creep    true if the train must reach the point (station and signal rails hold it there),
     *                 false if it must stop before it (another train, end of the track)
     */
    public record Stop(double distance, boolean creep) {}

    @Nullable
    public static Stop ahead(ServerLevel level, AbstractMinecart leader, UUID trainId, Vec3 heading, double maxDist,
                             @Nullable TrainState state, boolean stationsMatter) {
        ScheduleEntry entry = state == null ? null : state.current();
        long now = level.getGameTime();
        double dist;
        BlockPos pos;
        Direction side;
        boolean up = false;

        // a junction or switch reached without a rail step (at the far end of a curve, or under the train now)
        RailGeometry.Step pending = null;
        CurveRiding.Ride ride = CurveRiding.ride(leader);
        if (ride != null) {
            // on a curve piece: continue from its far end
            dist = Math.max(0, ride.geometry.length - ride.s) - 0.5;
            pos = ride.piece.other();
            var sw = dev.travelboy.travelersrailways.rail.Switches.layout(level, pos);
            Direction label = sw == null ? null : sw.labelTo(ride.from);
            if (label != null) {
                pending = new RailGeometry.Step(pos, label);
                side = label.getOpposite();
            } else {
                Direction out = ride.piece.theirs().opposite().cardinal();
                if (out == null) return null;
                side = out;
                dist += 0.5; // across the far end block to its edge
            }
        } else {
            pos = railPos(level, leader);
            if (pos == null) return new Stop(0, false);
            RailShape shape = RailGeometry.shapeAt(level, pos);
            if (shape == null) return null;
            RailGeometry.Exit best = null;
            double bestDot = -2;
            for (RailGeometry.Exit e : RailGeometry.exits(shape)) {
                double dot = e.side().getStepX() * heading.x + e.side().getStepZ() * heading.z;
                if (dot > bestDot) {
                    bestDot = dot;
                    best = e;
                }
            }
            if (level.getBlockState(pos).getBlock() instanceof JunctionRailBlock) {
                Direction d = Direction.getNearest(heading.x, 0, heading.z);
                best = new RailGeometry.Exit(d, false);
            }
            if (best == null) return null;
            side = best.side();
            up = best.up();
            Vec3 c = Vec3.atBottomCenterOf(pos);
            double progress = (leader.getX() - c.x) * side.getStepX() + (leader.getZ() - c.z) * side.getStepZ();
            dist = (shape.isAscending() ? 0.7 : 0.5) - progress;
            // standing on a switch: which way it sends the train is still to come
            if (dev.travelboy.travelersrailways.rail.Switches.isSwitch(level, pos)) {
                pending = new RailGeometry.Step(pos, side.getOpposite());
                dist -= 1;
            }
        }

        boolean plainNext = false; // just left a switch along its plain rail: not along the curve beside it
        for (int guard = 0; guard < 512 && dist < maxDist; guard++) {
            if (pending != null) {
                // arriving at a junction or switch at the far end of a curve: pick its way as below
                RailGeometry.Step step = pending;
                pending = null;
                double centre = dist + 0.5;
                pos = step.pos();
                Direction exit = dev.travelboy.travelersrailways.rail.JunctionRouting.predictExit(level, pos, level.getBlockState(pos), leader, trainId,
                    step.enteredFrom(), entry);
                if (exit == null) return new Stop(centre, false);
                var leave = dev.travelboy.travelersrailways.rail.Nodes.leave(level, pos, exit);
                if (leave == null) return new Stop(centre, false);
                for (var piece : leave.pieces()) if (otherTrainOnPiece(level, piece, trainId)) return new Stop(centre - 0.6, false);
                dist += 1.0 + leave.length();
                if (leave.pieces().isEmpty()) { side = exit; up = false; plainNext = true; continue; }
                RailGeometry.Step far = leave.step();
                if (dev.travelboy.travelersrailways.rail.Nodes.isNode(level, far.pos())) { pending = far; dist -= 1.0; continue; }
                pos = far.pos();
                side = far.enteredFrom().getOpposite();
                up = false;
                continue;
            }
            // a curve piece leaving this block in the direction of travel
            boolean plain = plainNext;
            plainNext = false;
            if (!plain && level.getBlockEntity(pos) instanceof TrackAnchorBlockEntity anchor) {
                Connection c = anchor.connection(EndDir.of(side));
                if (c != null) {
                    if (otherTrainOnPiece(level, CurveRiding.PieceKey.of(pos, c.other()), trainId)) return new Stop(dist - 0.6, false);
                    dist += c.geometry(pos).length - 0.5;
                    var sw = dev.travelboy.travelersrailways.rail.Switches.layout(level, c.other());
                    Direction label = sw == null ? null : sw.labelTo(pos);
                    if (label != null) {
                        pending = new RailGeometry.Step(c.other(), label);
                        dist -= 0.5;
                        continue;
                    }
                    Direction out = c.theirs().opposite().cardinal();
                    if (out == null) return null;
                    pos = c.other();
                    side = out;
                    up = false;
                    dist += 0.5;
                    continue;
                }
            }
            RailGeometry.Step step = RailGeometry.next(level, pos, side, up);
            if (step == null) {
                // the end of the line: stop on the last rail
                return new Stop(dist - 0.5, false);
            }
            pos = step.pos();
            double centre = dist + 0.5;
            Direction travel = step.enteredFrom().getOpposite();
            if (otherTrainAt(level, pos, trainId)) return new Stop(centre - 1.1, false);
            BlockState s = level.getBlockState(pos);
            if (stationsMatter && entry != null && level.getBlockEntity(pos) instanceof StationBlockEntity st) {
                String name = st.getStationName();
                if (!name.isEmpty() && entry.matches(name) && !state.justDeparted(pos, now, RailSettings.departGraceTicks()))
                    return new Stop(centre, true);
            }
            if (s.getBlock() instanceof SignalRailBlock && SignalRailBlock.guards(s, travel)
                && level.getBlockEntity(pos) instanceof SignalBlockEntity sig && sig.wouldHold(level, travel, trainId)) {
                return new Stop(centre, true);
            }
            if (s.getBlock() instanceof JunctionRailBlock || dev.travelboy.travelersrailways.rail.RailcraftSwitches.is(s)) {
                // which way it goes is decided when the train gets there; until then, look along the likely way
                Direction exit = dev.travelboy.travelersrailways.rail.JunctionRouting.predictExit(level, pos, s, leader, trainId,
                    step.enteredFrom(), entry);
                if (exit == null) return new Stop(centre, false);
                dist += exit.getAxis() != step.enteredFrom().getAxis() ? 0.71 : 1.0;
                side = exit;
                up = false;
                continue;
            }
            if (dev.travelboy.travelersrailways.rail.Switches.isSwitch(level, pos)) {
                pending = step;
                continue;
            }
            RailShape shape = RailGeometry.shapeAt(level, pos);
            if (shape == null) return new Stop(centre - 1.1, false);
            RailGeometry.Exit out = null;
            for (RailGeometry.Exit e : RailGeometry.exits(shape)) if (e.side() != step.enteredFrom()) out = e;
            if (out == null) return new Stop(centre, false);
            boolean corner = out.side().getAxis() != step.enteredFrom().getAxis();
            dist += corner ? 0.71 : (shape.isAscending() ? 1.41 : 1.0);
            side = out.side();
            up = out.up();
        }
        return null;
    }

    @Nullable
    static BlockPos railPos(ServerLevel level, AbstractMinecart cart) {
        BlockPos p = cart.blockPosition();
        if (level.getBlockState(p).getBlock() instanceof BaseRailBlock) return p;
        if (level.getBlockState(p.below()).getBlock() instanceof BaseRailBlock) return p.below();
        return null;
    }

    private static boolean otherTrainAt(ServerLevel level, BlockPos pos, UUID trainId) {
        for (AbstractMinecart cart : level.getEntitiesOfClass(AbstractMinecart.class, new AABB(pos).inflate(-0.05, 0.5, -0.05))) {
            if (cart.isRemoved() || Trains.ignored(cart)) continue;
            if (!Trains.trainId(cart).equals(trainId)) return true;
        }
        return false;
    }

    private static boolean otherTrainOnPiece(ServerLevel level, CurveRiding.PieceKey key, UUID trainId) {
        return CurveRiding.occupant(key, trainId, level) != null;
    }
}
