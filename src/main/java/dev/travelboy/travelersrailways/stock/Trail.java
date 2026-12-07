package dev.travelboy.travelersrailways.stock;

import dev.travelboy.travelersrailways.curve.CurveRiding;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * The path a train's leading car has travelled, newest point first. The cars behind the leader are placed on this
 * path at fixed distances, so they always stay on the track the leader used and can never drift apart or bunch up.
 */
public final class Trail {
    /** One point of the path, and the curve piece the leader was riding there (if any). */
    public record Point(Vec3 pos, @Nullable CurveRiding.PieceKey piece) {}

    private static final double MIN_STEP = 0.05;

    private final List<Point> points = new ArrayList<>();

    public boolean isEmpty() {
        return points.isEmpty();
    }

    public int size() {
        return points.size();
    }

    public Point get(int i) {
        return points.get(i);
    }

    /** Adds the leader's new position at the front. A leader that was pushed back (centred on a station) trims the path. */
    public void push(Vec3 pos, @Nullable CurveRiding.PieceKey piece) {
        if (points.isEmpty()) {
            points.add(new Point(pos, piece));
            return;
        }
        // moved backwards along the path: drop the points it has gone back past
        while (points.size() >= 2) {
            Vec3 p0 = points.get(0).pos(), p1 = points.get(1).pos();
            Vec3 seg = p0.subtract(p1);
            if (seg.lengthSqr() < 1.0E-9 || pos.subtract(p0).dot(seg) >= 0) break;
            points.remove(0);
        }
        Vec3 first = points.get(0).pos();
        if (first.distanceToSqr(pos) < MIN_STEP * MIN_STEP) {
            points.set(0, new Point(pos, piece));
            if (points.size() >= 2 && points.get(1).pos().distanceToSqr(pos) < MIN_STEP * MIN_STEP) points.remove(0);
            return;
        }
        points.add(0, new Point(pos, piece));
    }

    /** Total length of the path. */
    public double length() {
        double l = 0;
        for (int i = 1; i < points.size(); i++) l += points.get(i - 1).pos().distanceTo(points.get(i).pos());
        return l;
    }

    /** Drops the part of the path further than {@code max} behind the front. */
    public void trim(double max) {
        double l = 0;
        for (int i = 1; i < points.size(); i++) {
            l += points.get(i - 1).pos().distanceTo(points.get(i).pos());
            if (l > max) {
                while (points.size() > i + 1) points.remove(points.size() - 1);
                return;
            }
        }
    }

    /**
     * The point {@code d} behind the front. Before the front, or past the end, the path is extended in a straight
     * line ({@code fallback} gives the forward direction for a path of a single point).
     */
    public Vec3 at(double d, Vec3 fallback) {
        if (points.isEmpty()) return Vec3.ZERO;
        if (points.size() == 1) return points.get(0).pos().subtract(fallback.scale(d));
        if (d <= 0) {
            Vec3 p0 = points.get(0).pos(), p1 = points.get(1).pos();
            Vec3 dir = p0.subtract(p1);
            if (dir.lengthSqr() < 1.0E-9) return p0.subtract(fallback.scale(d));
            return p0.add(dir.normalize().scale(-d));
        }
        double l = 0;
        for (int i = 1; i < points.size(); i++) {
            Vec3 a = points.get(i - 1).pos(), b = points.get(i).pos();
            double seg = a.distanceTo(b);
            if (l + seg >= d) {
                double t = seg < 1.0E-9 ? 0 : (d - l) / seg;
                return a.add(b.subtract(a).scale(t));
            }
            l += seg;
        }
        Vec3 last = points.get(points.size() - 1).pos(), before = points.get(points.size() - 2).pos();
        Vec3 dir = last.subtract(before);
        if (dir.lengthSqr() < 1.0E-9) return last.subtract(fallback.scale(d - l));
        return last.add(dir.normalize().scale(d - l));
    }

    /** The curve piece at distance {@code d}, or null when that part of the path is ordinary rail. */
    @Nullable
    public CurveRiding.PieceKey pieceAt(double d) {
        if (points.isEmpty()) return null;
        double l = 0;
        for (int i = 1; i < points.size(); i++) {
            Vec3 a = points.get(i - 1).pos(), b = points.get(i).pos();
            double seg = a.distanceTo(b);
            if (l + seg >= d) return (d - l) < seg / 2 ? points.get(i - 1).piece() : points.get(i).piece();
            l += seg;
        }
        return null;
    }

    /** A new path starting {@code from} behind the front of this one. */
    public Trail from(double from, Vec3 fallback) {
        Trail t = new Trail();
        t.points.add(new Point(at(from, fallback), pieceAt(from)));
        double l = 0;
        for (int i = 1; i < points.size(); i++) {
            l += points.get(i - 1).pos().distanceTo(points.get(i).pos());
            if (l > from + 1.0E-6) t.points.add(points.get(i));
        }
        return t;
    }

    /** The first {@code length} of this path, the other way round (its far end becomes the front). */
    public Trail reversed(double length, Vec3 fallback) {
        Trail t = new Trail();
        List<Point> keep = new ArrayList<>();
        keep.add(points.isEmpty() ? new Point(Vec3.ZERO, null) : points.get(0));
        double l = 0;
        for (int i = 1; i < points.size(); i++) {
            double seg = points.get(i - 1).pos().distanceTo(points.get(i).pos());
            if (l + seg >= length) break;
            l += seg;
            keep.add(points.get(i));
        }
        keep.add(new Point(at(length, fallback), pieceAt(length)));
        for (int i = keep.size() - 1; i >= 0; i--) t.points.add(keep.get(i));
        return t;
    }

    /** The part of this path between {@code from} and {@code to} behind the front, in the same order. */
    public Trail slice(double from, double to, Vec3 fallback) {
        Trail t = new Trail();
        t.points.add(new Point(at(from, fallback), pieceAt(from)));
        double l = 0;
        for (int i = 1; i < points.size(); i++) {
            l += points.get(i - 1).pos().distanceTo(points.get(i).pos());
            if (l > from + 1.0E-6 && l < to - 1.0E-6) t.points.add(points.get(i));
        }
        Vec3 end = at(to, fallback);
        if (to > from + 1.0E-6) t.points.add(new Point(end, pieceAt(to)));
        return t;
    }

    /** Builds a path through the given positions, front first. */
    public static Trail through(List<Vec3> positions) {
        Trail t = new Trail();
        for (Vec3 p : positions) {
            if (!t.points.isEmpty() && t.points.get(t.points.size() - 1).pos().distanceToSqr(p) < 1.0E-6) continue;
            t.points.add(new Point(p, null));
        }
        return t;
    }

    public Trail copy() {
        Trail t = new Trail();
        t.points.addAll(points);
        return t;
    }

    /** Appends another path behind this one (joined by a straight line). */
    public void append(Trail other) {
        for (Point p : other.points) {
            if (!points.isEmpty() && points.get(points.size() - 1).pos().distanceToSqr(p.pos()) < 1.0E-6) continue;
            points.add(p);
        }
    }

    public ListTag save() {
        ListTag list = new ListTag();
        for (Point p : points) {
            CompoundTag t = new CompoundTag();
            t.putDouble("x", p.pos().x);
            t.putDouble("y", p.pos().y);
            t.putDouble("z", p.pos().z);
            if (p.piece() != null) {
                t.putLong("a", p.piece().a());
                t.putLong("b", p.piece().b());
            }
            list.add(t);
        }
        return list;
    }

    public static Trail load(ListTag list) {
        Trail t = new Trail();
        for (Tag e : list) {
            CompoundTag c = (CompoundTag) e;
            CurveRiding.PieceKey k = c.contains("a") ? new CurveRiding.PieceKey(c.getLong("a"), c.getLong("b")) : null;
            t.points.add(new Point(new Vec3(c.getDouble("x"), c.getDouble("y"), c.getDouble("z")), k));
        }
        return t;
    }
}
