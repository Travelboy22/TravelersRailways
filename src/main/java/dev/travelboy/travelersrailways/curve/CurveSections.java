package dev.travelboy.travelersrailways.curve;

import dev.travelboy.travelersrailways.block.TrackAnchorBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Finds the section of a curve piece the player is looking at. Curve pieces have no blocks in their middle, so
 * clicks on them are worked out here: the client picks the section under the crosshair (left-click breaks it,
 * right-click with a rail mends a gap) and sends it to the server, which checks the player can reach it.
 */
public final class CurveSections {
    private CurveSections() {}

    /** A section: the piece's owner end, its other end, the section number, where the ray met it and how far away. */
    public record Hit(BlockPos owner, BlockPos other, int section, Vec3 point, double distance, double offset) {
        /**
         * True if this hit is more under the crosshair than {@code o}: the nearer along the ray, unless both lie at
         * about the same distance (side by side on the ground), when it is the one whose middle line the ray lands
         * closer to ({@code offset}, squared, horizontal).
         */
        public boolean before(@Nullable Hit o) {
            if (o == null) return true;
            return Math.abs(distance - o.distance) < 0.3 ? offset < o.offset : distance < o.distance;
        }
    }

    /** Half the width of the track, for picking. */
    private static final double HALF_WIDTH = 0.55;
    private static final double SAMPLE = 0.125;

    /**
     * The nearest section along the ray from {@code eye} in direction {@code look} (unit vector), no further than
     * {@code reach}. {@code gaps} picks broken-out sections (to mend) instead of sections still there (to break).
     */
    @Nullable
    public static Hit pick(Level level, Vec3 eye, Vec3 look, double reach, boolean gaps) {
        Hit best = null;
        if (Math.abs(look.y) < 1.0E-4) return null; // looking dead level: never meets the flat track
        for (TrackAnchorBlockEntity be : anchorsNear(level, eye, reach + 40)) {
            if (be.isRemoved()) continue;
            BlockPos owner = be.getBlockPos();
            if (owner.distToCenterSqr(eye) > (reach + 40) * (reach + 40)) continue;
            for (Connection c : be.owned()) {
                if (!gaps && c.gaps().size() >= Curves.segments(c, owner)) continue;
                if (gaps && c.intact()) continue;
                Hit h = pickPiece(owner, c, eye, look, reach, gaps);
                if (h != null && h.before(best)) best = h;
            }
        }
        return best;
    }

    /** Curve end blocks in the loaded chunks within {@code radius} blocks (a piece is drawn and owned by one of its ends). */
    static java.util.List<TrackAnchorBlockEntity> anchorsNear(Level level, Vec3 at, double radius) {
        java.util.List<TrackAnchorBlockEntity> out = new java.util.ArrayList<>();
        int r = (int) Math.ceil(radius / 16);
        int cx = net.minecraft.core.SectionPos.blockToSectionCoord(at.x), cz = net.minecraft.core.SectionPos.blockToSectionCoord(at.z);
        for (int x = cx - r; x <= cx + r; x++) for (int z = cz - r; z <= cz + r; z++) {
            if (!(level.getChunk(x, z, net.minecraft.world.level.chunk.status.ChunkStatus.FULL, false) instanceof net.minecraft.world.level.chunk.LevelChunk chunk)) continue;
            for (var be : chunk.getBlockEntities().values()) if (be instanceof TrackAnchorBlockEntity a) out.add(a);
        }
        return out;
    }

    @Nullable
    private static Hit pickPiece(BlockPos owner, Connection c, Vec3 eye, Vec3 look, double reach, boolean gaps) {
        CurveGeometry g = c.geometry(owner);
        double[] range = Curves.drawnRange(owner, c);
        int n = Curves.segments(c, owner);
        double sectionLength = (range[1] - range[0]) / n;
        Hit best = null;
        double bestOff = Double.MAX_VALUE;
        for (double s = range[0] + SAMPLE / 2; s < range[1]; s += SAMPLE) {
            Vec3 p = g.pointAt(s);
            // where the ray crosses the (locally flat) track at this point's height
            double t = (p.y - eye.y) / look.y;
            if (t < 0 || t > reach) continue;
            Vec3 at = eye.add(look.scale(t));
            double dx = at.x - p.x, dz = at.z - p.z;
            if (dx * dx + dz * dz > HALF_WIDTH * HALF_WIDTH) continue;
            int section = Math.min(n - 1, (int) Math.floor((s - range[0]) / sectionLength));
            if (c.hasGap(section) != gaps) continue;
            // Every point of the track within half its width of where the ray lands is "hit"; the one the ray lands
            // nearest is the one under the crosshair (taking the nearest along the ray picked a section too early).
            double off = dx * dx + dz * dz;
            if (off < bestOff) {
                bestOff = off;
                best = new Hit(owner, c.other(), section, at, t, off);
            }
        }
        return best;
    }

    /**
     * The section (or, with {@code gaps}, the broken-out section) whose track passes nearest {@code at}, if one passes
     * within {@code max} blocks of it (level distance, about the same height). For a click that landed on the
     * ground right beside or under the track rather than on the track itself.
     */
    @Nullable
    public static Hit nearest(Level level, Vec3 at, double max, boolean gaps) {
        Hit best = null;
        double bestD = max * max;
        for (TrackAnchorBlockEntity be : anchorsNear(level, at, CurvePlacement.range())) {
            if (be.isRemoved()) continue;
            BlockPos owner = be.getBlockPos();
            for (Connection c : be.owned()) {
                if (!new net.minecraft.world.phys.AABB(owner).minmax(new net.minecraft.world.phys.AABB(c.other())).inflate(2).contains(at)) continue;
                CurveGeometry g = c.geometry(owner);
                double[] range = Curves.drawnRange(owner, c);
                int n = Curves.segments(c, owner);
                double len = (range[1] - range[0]) / n;
                for (double s = range[0] + SAMPLE / 2; s < range[1]; s += SAMPLE) {
                    int section = Math.min(n - 1, (int) Math.floor((s - range[0]) / len));
                    if (c.hasGap(section) != gaps) continue;
                    Vec3 p = g.pointAt(s);
                    if (Math.abs(p.y - at.y) > 1.1) continue;
                    double dx = p.x - at.x, dz = p.z - at.z, d = dx * dx + dz * dz;
                    if (d < bestD) { bestD = d; best = new Hit(owner, c.other(), section, p, at.distanceTo(p), d); }
                }
            }
        }
        return best;
    }

    /** The middle of a section, for checking that a player can reach it. */
    @Nullable
    public static Vec3 middle(Level level, BlockPos owner, BlockPos other, int section) {
        if (!(level.getBlockEntity(owner) instanceof TrackAnchorBlockEntity be)) return null;
        Connection c = be.connectionTo(other);
        if (c == null || !c.ownedBy(owner) || section < 0 || section >= Curves.segments(c, owner)) return null;
        double[] r = Curves.sectionRange(owner, c, section);
        return c.geometry(owner).pointAt((r[0] + r[1]) / 2);
    }
}
