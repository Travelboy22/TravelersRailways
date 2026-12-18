package dev.travelboy.travelersrailways.rail;

import dev.travelboy.travelersrailways.block.TrackAnchorBlock;
import dev.travelboy.travelersrailways.block.TrackAnchorBlockEntity;
import dev.travelboy.travelersrailways.curve.Connection;
import dev.travelboy.travelersrailways.curve.CurveGeometry;
import dev.travelboy.travelersrailways.curve.CurveRiding;
import dev.travelboy.travelersrailways.curve.Curves;
import dev.travelboy.travelersrailways.curve.EndDir;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Switches: curve end blocks where the track splits. Two ways leave the block on one side (the legs: a curve piece
 * and the plain rails it leaves, as where a curve starts from the middle of a line of rails, or two pieces, as where
 * a branch leaves a curve), and at most one on the other (the trunk). A train coming along the trunk is sent down one
 * of the legs, as at a junction; a train coming along a leg goes on along the trunk.
 * <p>
 * Routing knows a switch's ways by direction labels, as it knows a junction's sides: the trunk is labelled with the
 * side it leaves by (on a rail end block) or the nearest side, the straight leg with the side opposite, and the
 * branch with the side it turns towards, seen by a train coming along the trunk. So "straight on", "left" and
 * "right" mean the same at a switch as at a junction.
 */
public final class Switches {
    private Switches() {}

    /** One way out of a switch: its label, the way it leaves the block, and the piece (or, for plain rails, the side). */
    public record Way(Direction label, EndDir heading, @Nullable Connection piece, @Nullable Direction plainSide) {
        public boolean plain() {
            return piece == null;
        }

        /** Carts can run along it (a piece with a broken-out section is the end of the line). */
        public boolean passable() {
            return piece == null || piece.intact();
        }
    }

    public record Layout(BlockPos pos, Direction trunk, List<Way> ways) {
        @Nullable
        public Way way(Direction label) {
            for (Way w : ways) if (w.label() == label) return w;
            return null;
        }

        public boolean isTrunk(Direction label) {
            return label == trunk;
        }

        public Direction straight() {
            return trunk.getOpposite();
        }

        /** The ways a train arriving along {@code entered} may leave by: the legs from the trunk, the trunk from a leg. */
        public List<Direction> exits(Direction entered) {
            List<Direction> out = new ArrayList<>(2);
            if (entered == trunk) {
                for (Way w : ways) if (w.label() != trunk && w.passable()) out.add(w.label());
            } else if (way(entered) != null) {
                Way t = way(trunk);
                if (t != null && t.passable()) out.add(trunk);
            }
            return out;
        }

        /** Every label, for flooding a signal section. */
        public List<Direction> labels() {
            List<Direction> out = new ArrayList<>(3);
            for (Way w : ways) out.add(w.label());
            return out;
        }

        /** The label of the piece that ends at {@code far} (its other end), or null. */
        @Nullable
        public Direction labelTo(BlockPos far) {
            for (Way w : ways) if (w.piece() != null && w.piece().other().equals(far)) return w.label();
            return null;
        }
    }

    /** The switch at {@code pos}, or null if the track doesn't split there. */
    @Nullable
    public static Layout layout(BlockGetter level, BlockPos pos) {
        if (!(level.getBlockEntity(pos) instanceof TrackAnchorBlockEntity be) || be.isRemoved()) return null;
        List<Connection> conns = be.connections();
        if (conns.size() < 2) {
            // one piece: a switch only with a plain rail beside it on the same side as the piece
            if (conns.isEmpty() || be.plainWays(conns.get(0).mine()) == 0) return null;
        }
        BlockState state = level.getBlockState(pos);
        List<Object[]> raw = new ArrayList<>(); // {EndDir heading, Connection or null, Direction plain side or null}
        for (Connection c : conns) raw.add(new Object[] {c.mine(), c, null});
        if (state.getBlock() instanceof TrackAnchorBlock && !state.getValue(TrackAnchorBlock.DIAGONAL)) {
            for (Direction d : Direction.Plane.HORIZONTAL) {
                if (be.plainWays(EndDir.of(d)) > 0) raw.add(new Object[] {EndDir.of(d), null, d});
            }
        }
        // the legs: the one heading with two ways
        EndDir legs = null;
        for (Object[] r : raw) {
            int n = 0;
            for (Object[] q : raw) if (q[0] == r[0]) n++;
            if (n == 2) legs = (EndDir) r[0];
            if (n > 2) return null;
        }
        if (legs == null) return null;
        EndDir back = legs.opposite();
        int trunkWays = 0;
        for (Object[] r : raw) {
            if (r[0] == back) trunkWays++;
            else if (r[0] != legs) return null; // a way off to the side: not a switch this mod builds
        }
        if (trunkWays > 1) return null;
        Direction trunk = back.cardinal() != null ? back.cardinal() : Direction.getNearest(back.dx, 0, back.dz);
        Direction moving = trunk.getOpposite();
        // which leg is the straight one: the plain rails, else the piece that turns least
        Object[] straight = null;
        double least = Double.MAX_VALUE;
        Vec3 h = legs.vec();
        Vec3 right = new Vec3(-h.z, 0, h.x);
        double[] lateral = new double[raw.size()];
        for (int i = 0; i < raw.size(); i++) {
            Object[] r = raw.get(i);
            if (r[0] != legs) continue;
            double lat = 0;
            if (r[1] instanceof Connection c) {
                CurveGeometry g = c.geometry(pos);
                Vec3 p = g.pointAt(Math.min(4, g.length)).subtract(g.pointAt(0));
                lat = p.x * right.x + p.z * right.z;
            }
            lateral[i] = lat;
            double dev = r[1] == null ? -1 : Math.abs(lat);
            if (dev < least) {
                least = dev;
                straight = r;
            }
        }
        List<Way> ways = new ArrayList<>(3);
        for (int i = 0; i < raw.size(); i++) {
            Object[] r = raw.get(i);
            Direction label;
            if (r[0] == back) label = trunk;
            else if (r == straight) label = moving;
            else label = lateral[i] >= 0 ? moving.getClockWise() : moving.getCounterClockWise();
            ways.add(new Way(label, (EndDir) r[0], (Connection) r[1], (Direction) r[2]));
        }
        return new Layout(pos.immutable(), trunk, ways);
    }

    public static boolean isSwitch(BlockGetter level, BlockPos pos) {
        return layout(level, pos) != null;
    }

    /** Where a train leaving a switch along one of its ways gets to, the pieces it rides there, and how far that is. */
    public record Leave(RailGeometry.Step step, List<CurveRiding.PieceKey> pieces, double length) {}

    /**
     * Leaves the switch at {@code pos} along the way labelled {@code label}: onto the plain rail beside it, or along
     * the piece (and any pieces carrying on through joints) to the next end block. Null if the track stops.
     */
    @Nullable
    public static Leave leave(BlockGetter level, Layout layout, Direction label) {
        Way w = layout.way(label);
        if (w == null || !w.passable()) return null;
        if (w.plain()) {
            RailGeometry.Step s = RailGeometry.next(level, layout.pos(), w.plainSide(), false);
            return s == null ? null : new Leave(s, List.of(), 0);
        }
        Curves.Followed f = Curves.followPiece(level, layout.pos(), w.piece());
        if (f == null) return null;
        return new Leave(new RailGeometry.Step(f.end(), f.enteredFrom()), f.pieces(), f.length());
    }
}
