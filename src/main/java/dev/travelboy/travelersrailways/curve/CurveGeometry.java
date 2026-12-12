package dev.travelboy.travelersrailways.curve;

import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;

/**
 * The shape of one curve piece: a cubic Bezier from the centre of one end block to the centre of the other, at
 * rail height, leaving each end in its direction. Keeping each end's control point level makes slopes ease in at
 * the bottom and level out at the top. Positions along the piece are looked up by distance (arc length).
 */
public final class CurveGeometry {
    /** Height of the rail surface above the block's bottom, as in the vanilla rail model. */
    public static final double RAIL_Y = 1.0 / 16.0;
    private static final int SAMPLES = 160;

    public final Vec3 p0, p1, p2, p3;
    private final double[] cumulative = new double[SAMPLES + 1];
    public final double length;

    public CurveGeometry(Vec3 p0, Vec3 p1, Vec3 p2, Vec3 p3) {
        this.p0 = p0;
        this.p1 = p1;
        this.p2 = p2;
        this.p3 = p3;
        Vec3 prev = p0;
        for (int i = 1; i <= SAMPLES; i++) {
            Vec3 p = point((double) i / SAMPLES);
            cumulative[i] = cumulative[i - 1] + p.distanceTo(prev);
            prev = p;
        }
        length = cumulative[SAMPLES];
    }

    public static Vec3 endPoint(BlockPos pos) {
        return new Vec3(pos.getX() + 0.5, pos.getY() + RAIL_Y, pos.getZ() + 0.5);
    }

    /** The piece from {@code a} (leaving in {@code da}) to {@code b} (leaving b in {@code db}, i.e. pointing back into the piece). */
    public static CurveGeometry of(BlockPos a, EndDir da, BlockPos b, EndDir db) {
        return of(endPoint(a), da.vec(), endPoint(b), db.vec());
    }

    /**
     * The piece from point {@code p0} (leaving along the level unit vector {@code da}) to {@code p3} (leaving it
     * along {@code db}, pointing back into the piece).
     */
    public static CurveGeometry of(Vec3 p0, Vec3 da, Vec3 p3, Vec3 db) {
        double h = Math.sqrt(sq(p3.x - p0.x) + sq(p3.z - p0.z));
        // Handle length of a Bezier that best follows a circular arc turning through the angle between the ends
        // (k = 4/3 tan(angle/4) R with chord h = 2R sin(angle/2)); h/3 for straight and S-shaped pieces.
        Vec3 in = da, out = db.scale(-1);
        double angle = Math.acos(Math.max(-1, Math.min(1, in.dot(out))));
        double k = angle < 1.0E-3 ? h / 3 : (4.0 / 3.0) * Math.tan(angle / 4) * h / (2 * Math.sin(angle / 2));
        Vec3 p1 = p0.add(da.scale(k));
        Vec3 p2 = p3.add(db.scale(k));
        return new CurveGeometry(p0, p1, p2, p3);
    }

    /** Exactly the part of this piece between curve parameters {@code t0} and {@code t1} (de Casteljau). */
    public CurveGeometry part(double t0, double t1) {
        Vec3[] a = split(new Vec3[] {p0, p1, p2, p3}, t1)[0];       // 0..t1
        double u = t1 <= 1.0E-9 ? 0 : t0 / t1;
        Vec3[] b = split(a, u)[1];                                     // t0..t1
        return new CurveGeometry(b[0], b[1], b[2], b[3]);
    }

    private static Vec3[][] split(Vec3[] q, double t) {
        Vec3 a = lerp(q[0], q[1], t), b = lerp(q[1], q[2], t), c = lerp(q[2], q[3], t);
        Vec3 d = lerp(a, b, t), e = lerp(b, c, t);
        Vec3 f = lerp(d, e, t);
        return new Vec3[][] {{q[0], a, d, f}, {f, e, c, q[3]}};
    }

    private static Vec3 lerp(Vec3 a, Vec3 b, double t) {
        return a.add(b.subtract(a).scale(t));
    }

    /** The level unit vector along which the piece leaves its start, or {@code fallback} if it is vertical there. */
    public Vec3 startHeading(Vec3 fallback) {
        Vec3 d = derivative(0);
        double h = Math.sqrt(d.x * d.x + d.z * d.z);
        return h < 1.0E-6 ? fallback : new Vec3(d.x / h, 0, d.z / h);
    }

    private static double sq(double v) {
        return v * v;
    }

    public Vec3 point(double t) {
        double u = 1 - t;
        return p0.scale(u * u * u).add(p1.scale(3 * u * u * t)).add(p2.scale(3 * u * t * t)).add(p3.scale(t * t * t));
    }

    public Vec3 derivative(double t) {
        double u = 1 - t;
        return p1.subtract(p0).scale(3 * u * u).add(p2.subtract(p1).scale(6 * u * t)).add(p3.subtract(p2).scale(3 * t * t));
    }

    public Vec3 secondDerivative(double t) {
        double u = 1 - t;
        return p2.subtract(p1.scale(2)).add(p0).scale(6 * u).add(p3.subtract(p2.scale(2)).add(p1).scale(6 * t));
    }

    /** Curve parameter at distance {@code s} from the first end (clamped to the piece). */
    public double tAt(double s) {
        if (s <= 0) return 0;
        if (s >= length) return 1;
        int lo = 0, hi = SAMPLES;
        while (hi - lo > 1) {
            int mid = (lo + hi) >>> 1;
            if (cumulative[mid] < s) lo = mid;
            else hi = mid;
        }
        double seg = cumulative[hi] - cumulative[lo];
        double f = seg <= 0 ? 0 : (s - cumulative[lo]) / seg;
        return (lo + f) / SAMPLES;
    }

    public Vec3 pointAt(double s) {
        return point(tAt(s));
    }

    /** Unit tangent (direction of travel from the first end towards the second) at distance {@code s}. */
    public Vec3 tangentAt(double s) {
        Vec3 d = derivative(tAt(s));
        double len = d.length();
        return len < 1.0E-9 ? p3.subtract(p0).normalize() : d.scale(1 / len);
    }

    /** Smallest horizontal radius of the piece (infinite for a straight piece). */
    public double minRadius() {
        double min = Double.POSITIVE_INFINITY;
        for (int i = 0; i <= SAMPLES; i++) {
            double t = (double) i / SAMPLES;
            Vec3 d = derivative(t), dd = secondDerivative(t);
            double speed2 = d.x * d.x + d.z * d.z;
            if (speed2 < 1.0E-9) continue;
            double cross = Math.abs(d.x * dd.z - d.z * dd.x);
            if (cross < 1.0E-9) continue;
            min = Math.min(min, Math.pow(speed2, 1.5) / cross);
        }
        return min;
    }

    /** Steepest gradient along the piece (height change per horizontal block). */
    public double maxSlope() {
        double max = 0;
        Vec3 prev = p0;
        for (int i = 1; i <= SAMPLES; i++) {
            Vec3 p = point((double) i / SAMPLES);
            double h = Math.sqrt(sq(p.x - prev.x) + sq(p.z - prev.z));
            if (h > 1.0E-6) max = Math.max(max, Math.abs(p.y - prev.y) / h);
            prev = p;
        }
        return max;
    }
}
