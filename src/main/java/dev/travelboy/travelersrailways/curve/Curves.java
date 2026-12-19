package dev.travelboy.travelersrailways.curve;

import dev.travelboy.travelersrailways.api.RailSettings;
import dev.travelboy.travelersrailways.api.RailType;
import dev.travelboy.travelersrailways.api.RailTypes;
import dev.travelboy.travelersrailways.block.TrackAnchorBlock;
import dev.travelboy.travelersrailways.block.TrackAnchorBlockEntity;
import dev.travelboy.travelersrailways.init.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RailBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.RailShape;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** Creating, checking and removing curve pieces. */
public final class Curves {
    private Curves() {}

    /**
     * A curve piece is a cubic Bezier, whose tightest point is about 0.8% tighter than the circular arc it follows:
     * allow that much, so a quarter circle of exactly the minimum radius can be built.
     */
    private static final double RADIUS_TOLERANCE = 0.99;

    /** Rails a piece of vanilla rail costs (and drops when removed). */
    public static int cost(CurveGeometry g) {
        return cost(g, RailTypes.RAIL);
    }

    /** Rails a piece of this kind costs (and drops when removed). */
    public static int cost(CurveGeometry g, RailType type) {
        return cost(g, type, 0);
    }

    /**
     * Rails a piece costs, with {@code freeEnds} of its ends exact spots rather than end blocks: an end block holds
     * half a block of the track (as a rail of its own), an exact end doesn't.
     */
    public static int cost(CurveGeometry g, RailType type, int freeEnds) {
        return Math.max(1, (int) Math.ceil((g.length - 1 + 0.5 * freeEnds) * type.curveCost - 1.0E-6));
    }

    /** Where a piece leaving an end starts, the level unit vector it leaves along, and whether that is an exact end. */
    public record Port(Vec3 point, Vec3 vec, boolean free) {}

    /**
     * The start of a piece leaving {@code pos} in {@code dir}: the middle of the block, facing {@code dir}; or, at the
     * exact end of a piece cut short at a gap, that exact spot, carrying straight on from that piece.
     */
    public static Port port(net.minecraft.world.level.BlockGetter level, BlockPos pos, EndDir dir) {
        if (level.getBlockEntity(pos) instanceof TrackAnchorBlockEntity be) {
            for (Connection c : be.connections()) {
                if (!c.freeMine() || c.mine() != dir.opposite()) continue;
                CurveGeometry g = c.geometry(pos);
                return new Port(g.p0, g.startHeading(c.mine().vec()).scale(-1), true);
            }
        }
        return new Port(CurveGeometry.endPoint(pos), dir.vec(), false);
    }

    /** The shape a new piece from {@code a} (leaving in {@code da}) to {@code b} (leaving b in {@code db}) would have. */
    public static CurveGeometry geometry(net.minecraft.world.level.BlockGetter level, BlockPos a, EndDir da, BlockPos b, EndDir db) {
        Port pa = port(level, a, da), pb = port(level, b, db);
        return CurveGeometry.of(pa.point(), pa.vec(), pb.point(), pb.vec());
    }

    /** Rails a new piece between these ends would cost. */
    public static int cost(net.minecraft.world.level.BlockGetter level, BlockPos a, EndDir da, BlockPos b, EndDir db, RailType type) {
        int free = (port(level, a, da).free() ? 1 : 0) + (port(level, b, db).free() ? 1 : 0);
        return cost(geometry(level, a, da, b, db), type, free);
    }

    @Nullable
    public static Component check(Level level, BlockPos a, EndDir da, BlockPos b, EndDir db) {
        return check(level, a, da, b, db, RailTypes.RAIL);
    }

    /**
     * Why a piece from {@code a} (leaving in {@code da}) to {@code b} (leaving b in {@code db}) can't be built,
     * or null if it can.
     */
    @Nullable
    public static Component check(Level level, BlockPos a, EndDir da, BlockPos b, EndDir db, RailType type) {
        return check(level, a, da, b, db, type, true);
    }

    /** As {@link #check}; {@code chainRule} false for joining up two cut ends again (a repair, not a new curve). */
    @Nullable
    private static Component check(Level level, BlockPos a, EndDir da, BlockPos b, EndDir db, RailType type, boolean chainRule) {
        if (!type.curves) return Component.translatable("travelersrailways.curve.not_curvable", type.item().getDescription());
        Component shape = shapeProblem(level, a, da, b, db, type, 1);
        if (shape != null) return shape;
        if (!canAnchor(level, a, da)) return Component.translatable("travelersrailways.curve.end_blocked", a.toShortString());
        if (!canAnchor(level, b, db)) return Component.translatable("travelersrailways.curve.end_blocked", b.toShortString());
        if (chainRule && 1 + curvesBeyond(level, a, da.vec(), null, 0) + curvesBeyond(level, b, db.vec(), null, 0) > MAX_CURVES_IN_A_ROW)
            return Component.translatable("travelersrailways.curve.chain_limit");
        return null;
    }

    // ------------------------------------------------------------------ curves following on from curves

    /**
     * At most this many curves may follow on from one another (a curve on a curve) where they meet with no rail block
     * between: at a branch, a cut end or a diagonal end. A curve's own end block is a rail like any other, so a new
     * curve may always start there.
     */
    public static final int MAX_CURVES_IN_A_ROW = 2;

    /**
     * How many curves follow on, one after another, from track leaving {@code pos} in {@code heading}: through blocks
     * with no rail of their own, along the ways a train could run (straight through, not from one leg of a branch to
     * the other). {@code along}: the piece arriving there (seen from {@code pos}), or null for a new piece.
     */
    static int curvesBeyond(net.minecraft.world.level.BlockGetter level, BlockPos pos, Vec3 heading, @Nullable Connection along, int depth) {
        if (depth > 8 || !TrackAnchorBlock.isJoint(level.getBlockState(pos)) || !(level.getBlockEntity(pos) instanceof TrackAnchorBlockEntity be)) return 0;
        int best = 0;
        for (Connection next : be.connections()) {
            if (along != null && next.other().equals(along.other())) continue;
            if (next.mine().vec().dot(heading) > -0.5) continue; // not the way on from there
            int more = along != null && sameCurve(pos, along, next) ? 0 : 1;
            Connection back = next.reversed(pos);
            best = Math.max(best, more + curvesBeyond(level, next.other(), back.mine().vec(), back, depth + 1));
        }
        return best;
    }

    /**
     * Two pieces meeting at a joint are one curve when they bend alike right there: one curve split in two (where a
     * branch leaves it), not one curve carrying on from another.
     */
    static boolean sameCurve(BlockPos joint, Connection a, Connection b) {
        return Math.abs(startCurvature(a, joint) + startCurvature(b, joint)) < 1.0E-3;
    }

    /** How sharply a piece bends (signed, level) where it leaves {@code self}. */
    private static double startCurvature(Connection c, BlockPos self) {
        CurveGeometry g = c.geometry(self);
        Vec3 d1 = g.derivative(0), d2 = g.secondDerivative(0);
        double speed = Math.sqrt(d1.x * d1.x + d1.z * d1.z);
        if (speed < 1.0E-9) return 0;
        return (d1.x * d2.z - d1.z * d2.x) / (speed * speed * speed);
    }

    /** A piece seen from its owner end. */
    public record OwnedPiece(BlockPos owner, Connection c) {}

    /**
     * The piece from {@code owner} to {@code other} and every piece joined to it through blocks with no rail of their
     * own (branches, cut ends, diagonal ends): one curve and anything attached to it. Rail end blocks bound it.
     */
    public static java.util.List<OwnedPiece> attached(net.minecraft.world.level.BlockGetter level, BlockPos owner, BlockPos other) {
        java.util.List<OwnedPiece> out = new java.util.ArrayList<>();
        java.util.Set<java.util.List<Long>> seen = new java.util.HashSet<>();
        java.util.Set<BlockPos> visited = new java.util.HashSet<>();
        java.util.ArrayDeque<BlockPos> todo = new java.util.ArrayDeque<>();
        if (!(level.getBlockEntity(owner) instanceof TrackAnchorBlockEntity a) || a.connectionTo(other) == null) return out;
        Connection first = a.connectionTo(other);
        boolean own = first.ownedBy(owner);
        BlockPos lo0 = own ? owner : other, hi0 = own ? other : owner;
        seen.add(java.util.List.of(lo0.asLong(), hi0.asLong()));
        out.add(new OwnedPiece(lo0, own ? first : first.reversed(owner)));
        for (BlockPos end : new BlockPos[] {owner, other}) if (TrackAnchorBlock.isJoint(level.getBlockState(end))) todo.add(end);
        while (!todo.isEmpty() && out.size() < 64) {
            BlockPos pos = todo.poll();
            if (!visited.add(pos) || !(level.getBlockEntity(pos) instanceof TrackAnchorBlockEntity be)) continue;
            for (Connection c : be.connections()) {
                boolean mineOwns = c.ownedBy(pos);
                BlockPos lo = mineOwns ? pos : c.other(), hi = mineOwns ? c.other() : pos;
                if (!seen.add(java.util.List.of(lo.asLong(), hi.asLong()))) continue;
                out.add(new OwnedPiece(lo, mineOwns ? c : c.reversed(pos)));
                if (TrackAnchorBlock.isJoint(level.getBlockState(c.other()))) todo.add(c.other());
            }
        }
        return out;
    }

    /**
     * Sneak and left-click a curve: it comes up whole, with every curve attached to it through a branch, cut end or
     * diagonal end (the rail end blocks stay, as plain rails if nothing else uses them).
     */
    public static boolean breakAttached(ServerLevel level, BlockPos owner, BlockPos other, net.minecraft.world.entity.player.Player player) {
        if (!(level.getBlockEntity(owner) instanceof TrackAnchorBlockEntity a)) return false;
        Connection c = a.connectionTo(other);
        if (c == null || !c.ownedBy(owner)) return false;
        Vec3 mid = c.geometry(owner).pointAt(c.geometry(owner).length / 2);
        level.playSound(null, mid.x, mid.y, mid.z, net.minecraft.sounds.SoundEvents.METAL_BREAK, net.minecraft.sounds.SoundSource.BLOCKS, 1f, 0.8f);
        for (OwnedPiece piece : attached(level, owner, other)) removePiece(level, piece.owner(), piece.c(), !player.getAbilities().instabuild);
        return true;
    }

    /** What is wrong with the shape of a piece (length, slope, sharpness, the way it leaves its ends, blocks in the way), or null. */
    @Nullable
    private static Component shapeProblem(Level level, BlockPos a, EndDir da, BlockPos b, EndDir db, RailType type, double radiusFactor) {
        if (a.equals(b)) return Component.translatable("travelersrailways.curve.same_block");
        Port pa = port(level, a, da), pb = port(level, b, db);
        Vec3 ab = pb.point().subtract(pa.point());
        Vec3 flat = new Vec3(ab.x, 0, ab.z);
        if (flat.lengthSqr() < 1.0E-6) return Component.translatable("travelersrailways.curve.same_block");
        Vec3 dir = flat.normalize();
        if (dir.dot(pa.vec()) < 0.2 || dir.scale(-1).dot(pb.vec()) < 0.2) return Component.translatable("travelersrailways.curve.wrong_way");
        CurveGeometry g = CurveGeometry.of(pa.point(), pa.vec(), pb.point(), pb.vec());
        if (g.length > type.maxLength()) return Component.translatable("travelersrailways.curve.too_long", type.maxLength());
        if (g.maxSlope() > type.maxSlope() + 1.0E-6) {
            return type.maxSlope() <= 1.0E-6 ? Component.translatable("travelersrailways.curve.no_slopes", type.item().getDescription())
                : Component.translatable("travelersrailways.curve.too_steep");
        }
        if (g.minRadius() < type.minRadius() * RADIUS_TOLERANCE * radiusFactor - 1.0E-6) return Component.translatable("travelersrailways.curve.too_sharp", (int) Math.ceil(type.minRadius() - 1.0E-6));
        BlockPos blocked = firstBlocked(level, g, a, b);
        if (blocked != null) return Component.translatable("travelersrailways.curve.blocked", blocked.toShortString());
        return null;
    }

    /** True if a piece may start at {@code pos} leaving in {@code dir}. */
    public static boolean canAnchor(Level level, BlockPos pos, EndDir dir) {
        BlockState s = level.getBlockState(pos);
        if (TrackAnchorBlock.isTrackEnd(s)) {
            if (level.getBlockEntity(pos) instanceof TrackAnchorBlockEntity be) {
                if (!be.canAdd(dir)) return false;
                if (be.free()) return true; // the exact end of a cut-short piece: carries straight on
                boolean diag = TrackAnchorBlock.isJoint(s);
                if (diag != dir.diagonal()) return false;
                return diag || s.getValue(TrackAnchorBlock.SHAPE) == axisShape(dir);
            }
            return false;
        }
        RailType type = plainType(s);
        if (type != null) {
            return !dir.diagonal() && plainShape(s) == axisShape(dir);
        }
        // a new end block: not where another curve's track already runs
        return s.canBeReplaced() && !TrackClearance.trackThrough(level, pos);
    }

    static RailShape axisShape(EndDir dir) {
        return dir == EndDir.E || dir == EndDir.W ? RailShape.EAST_WEST : RailShape.NORTH_SOUTH;
    }

    @Nullable
    private static BlockPos firstBlocked(Level level, CurveGeometry g, BlockPos a, BlockPos b) {
        for (double s = 0.5; s < g.length - 0.5; s += 0.25) {
            Vec3 p = g.pointAt(s);
            BlockPos at = BlockPos.containing(p.x, p.y + 0.05, p.z);
            if (at.equals(a) || at.equals(b)) continue;
            BlockState state = level.getBlockState(at);
            if (TrackAnchorBlock.isTrackEnd(state)) continue;
            if (!state.getCollisionShape(level, at).isEmpty()) return at;
        }
        return null;
    }

    /** Builds the piece (after {@link #check}). Returns its geometry, or null if it can't be built. */
    @Nullable
    public static CurveGeometry create(Level level, BlockPos a, EndDir da, BlockPos b, EndDir db, RailType type) {
        return create(level, a, da, b, db, type, true);
    }

    @Nullable
    private static CurveGeometry create(Level level, BlockPos a, EndDir da, BlockPos b, EndDir db, RailType type, boolean chainRule) {
        if (check(level, a, da, b, db, type, chainRule) != null) return null;
        Port pa = port(level, a, da), pb = port(level, b, db);
        CurveGeometry exact = CurveGeometry.of(pa.point(), pa.vec(), pb.point(), pb.vec());
        TrackAnchorBlockEntity ea = makeAnchor(level, a, da, type);
        TrackAnchorBlockEntity eb = makeAnchor(level, b, db, type);
        if (ea == null || eb == null) return null;
        Connection ca = pa.free() || pb.free() ? Connection.exact(b.immutable(), da, db, type, exact, pa.free(), pb.free())
            : new Connection(b.immutable(), da, db, type);
        ea.add(ca);
        eb.add(ca.reversed(a.immutable()));
        dev.travelboy.travelersrailways.rail.RailNetwork.get(level).invalidate();
        return ca.geometry(a);
    }

    @Nullable
    private static TrackAnchorBlockEntity makeAnchor(Level level, BlockPos pos, EndDir dir, RailType laid) {
        BlockState s = level.getBlockState(pos);
        if (!TrackAnchorBlock.isTrackEnd(s)) {
            if (dir.diagonal()) return makeJoint(level, pos, laid == RailTypes.POWERED_RAIL || laid.block() == Blocks.AIR ? RailTypes.RAIL : laid);
            // an end on an existing rail keeps that rail; an end on an empty spot is made of the rail being laid
            RailType base = plainType(s);
            if (base == null) base = laid == RailTypes.POWERED_RAIL || laid.block() == Blocks.AIR ? RailTypes.RAIL : laid;
            boolean custom = !dir.diagonal() && !base.isVanillaRail();
            BlockState anchor = ModBlocks.TRACK_ANCHOR.get().defaultBlockState()
                .setValue(TrackAnchorBlock.SHAPE, axisShape(dir)).setValue(TrackAnchorBlock.DIAGONAL, dir.diagonal())
                .setValue(TrackAnchorBlock.CUSTOM, custom);
            level.setBlock(pos, anchor, Block.UPDATE_ALL);
            if (level.getBlockEntity(pos) instanceof TrackAnchorBlockEntity be) be.setBaseType(base);
        }
        return level.getBlockEntity(pos) instanceof TrackAnchorBlockEntity be ? be : null;
    }

    // ------------------------------------------------------------------ sections

    /** How many sections a piece has: one per rail it cost. */
    public static int segments(Connection c, BlockPos self) {
        return cost(c.geometry(self), c.type(), (c.freeMine() ? 1 : 0) + (c.freeTheirs() ? 1 : 0));
    }

    /** Rails still in the piece (what breaking it drops): its cost less the sections already broken out. */
    public static int railsLeft(Connection c, BlockPos self) {
        return Math.max(0, segments(c, self) - c.gaps().size());
    }

    /** The owner end of a piece seen from {@code self}. */
    public static BlockPos owner(BlockPos self, Connection c) {
        return c.ownedBy(self) ? self : c.other();
    }

    /** The part of the piece that is drawn (and split into sections), as distances along it from the owner end. */
    public static double[] drawnRange(BlockPos owner, Connection fromOwner) {
        CurveGeometry g = fromOwner.geometry(owner);
        // an end block draws the last half block of the track itself (as a straight rail); a joint or an exact end doesn't
        double start = fromOwner.mine().diagonal() || fromOwner.freeMine() ? 0 : 0.5;
        double end = g.length - (fromOwner.theirs().diagonal() || fromOwner.freeTheirs() ? 0 : 0.5);
        if (end <= start) { start = 0; end = g.length; }
        return new double[] {start, end};
    }

    /** Distances along the piece (from the owner end) where section {@code i} starts and ends. */
    public static double[] sectionRange(BlockPos owner, Connection fromOwner, int i) {
        double[] r = drawnRange(owner, fromOwner);
        int n = segments(fromOwner, owner);
        double len = (r[1] - r[0]) / n;
        return new double[] {r[0] + i * len, r[0] + (i + 1) * len};
    }

    /**
     * Breaks one section out of a piece (left-click on the track): it drops one rail and leaves a gap that carts
     * treat as the end of the line. Breaking the last section left removes the piece. Refused while a train is on it.
     */
    public static boolean breakSection(ServerLevel level, BlockPos owner, BlockPos other, int section, net.minecraft.world.entity.player.Player player) {
        if (!(level.getBlockEntity(owner) instanceof TrackAnchorBlockEntity a)) return false;
        Connection c = a.connectionTo(other);
        if (c == null || !c.ownedBy(owner)) return false;
        int n = segments(c, owner);
        if (section < 0 || section >= n || c.hasGap(section)) return false;
        // the track under them is going: trains on that section break (the rest of the piece stays, and carts on it
        // stop at the gap); breaking the last section left takes the whole piece, and every train on it
        if (c.gaps().size() + 1 < n) CurveRiding.wreckSection(level, owner, c, section);
        double[] r = sectionRange(owner, c, section);
        Vec3 mid = c.geometry(owner).pointAt((r[0] + r[1]) / 2);
        if (!player.getAbilities().instabuild) Block.popResource(level, BlockPos.containing(mid), new ItemStack(c.type().item()));
        level.playSound(null, mid.x, mid.y, mid.z, net.minecraft.sounds.SoundEvents.METAL_BREAK, net.minecraft.sounds.SoundSource.BLOCKS, 1f, 1f);
        java.util.List<Integer> gaps = new java.util.ArrayList<>(c.gaps());
        gaps.add(section);
        if (gaps.size() >= n) {
            removePiece(level, owner, c, false);
            return true;
        }
        a.setGaps(other, gaps);
        if (level.getBlockEntity(other) instanceof TrackAnchorBlockEntity b) b.setGaps(owner, gaps);
        dev.travelboy.travelersrailways.rail.RailNetwork.get(level).invalidate();
        return true;
    }

    /** Puts a broken-out section back (right-click on the gap with that kind of rail), using up one rail. */
    public static boolean mendSection(ServerLevel level, BlockPos owner, BlockPos other, int section, net.minecraft.world.entity.player.Player player,
                                      net.minecraft.world.InteractionHand hand) {
        if (!(level.getBlockEntity(owner) instanceof TrackAnchorBlockEntity a)) return false;
        Connection c = a.connectionTo(other);
        if (c == null || !c.ownedBy(owner) || !c.hasGap(section)) return false;
        ItemStack held = player.getItemInHand(hand);
        if (!held.is(c.type().item())) {
            player.displayClientMessage(Component.translatable("travelersrailways.curve.mend_needs", c.type().item().getDescription()), true);
            return false;
        }
        if (!player.getAbilities().instabuild) held.shrink(1);
        java.util.List<Integer> gaps = new java.util.ArrayList<>(c.gaps());
        gaps.remove(Integer.valueOf(section));
        a.setGaps(other, gaps);
        if (level.getBlockEntity(other) instanceof TrackAnchorBlockEntity b) b.setGaps(owner, gaps);
        double[] r = sectionRange(owner, c, section);
        Vec3 mid = c.geometry(owner).pointAt((r[0] + r[1]) / 2);
        level.playSound(null, mid.x, mid.y, mid.z, net.minecraft.sounds.SoundEvents.METAL_PLACE, net.minecraft.sounds.SoundSource.BLOCKS, 1f, 1f);
        dev.travelboy.travelersrailways.rail.RailNetwork.get(level).invalidate();
        return true;
    }

    /** Removes a whole piece at once (sneak and left-click the track), dropping the rails still in it. Refused while a train is on it. */
    public static boolean breakPiece(ServerLevel level, BlockPos owner, BlockPos other, net.minecraft.world.entity.player.Player player) {
        if (!(level.getBlockEntity(owner) instanceof TrackAnchorBlockEntity a)) return false;
        Connection c = a.connectionTo(other);
        if (c == null || !c.ownedBy(owner)) return false;
        Vec3 mid = c.geometry(owner).pointAt(c.geometry(owner).length / 2);
        level.playSound(null, mid.x, mid.y, mid.z, net.minecraft.sounds.SoundEvents.METAL_BREAK, net.minecraft.sounds.SoundSource.BLOCKS, 1f, 0.8f);
        removePiece(level, owner, c, !player.getAbilities().instabuild);
        return true;
    }

    /** How far (blocks) the cut at a gap may move back along the track to find a block that can hold the new end. */
    private static final double CUT_BACK = 2.5;
    /** How far along the track a new branch must leave from a switch already there (the rails next to it are its). */
    private static final double BRANCH_CLEAR = 2.5;
    /** A side shorter than this (blocks) is taken up, its rails given back, rather than kept as a stub. */
    private static final double CUT_STUB = 0.5;

    /** The run of broken-out sections around gap {@code section}: distances from the owner end, and the first and last section. */
    private static double[] gapRun(BlockPos owner, Connection c, int section, int n) {
        int lo = section, hi = section;
        while (lo > 0 && c.hasGap(lo - 1)) lo--;
        while (hi < n - 1 && c.hasGap(hi + 1)) hi++;
        return new double[] {sectionRange(owner, c, lo)[0], sectionRange(owner, c, hi)[1], lo, hi};
    }

    /** Where one side of a split piece is cut: the distance along the old piece, and the block holding the new end. */
    private record Cut(double s, BlockPos block) {}
    private static final Cut NO_ROOM = new Cut(-1, BlockPos.ZERO);

    /**
     * Where the side of the piece ending at distance {@code edge} (running back with {@code step} = -1 towards the owner
     * end, +1 towards the other end) is cut: right at the gap, unless that block can't hold an end, then a little
     * further back. Null if the side is too short to keep; {@link #NO_ROOM} if no block nearby can hold its end.
     */
    @Nullable
    private static Cut cutAt(Level level, CurveGeometry g, double edge, int step, double drawnEnd, BlockPos owner, BlockPos other, @Nullable BlockPos avoid) {
        for (double back = 0; back <= CUT_BACK; back += 0.125) {
            double s = edge + step * back;
            if ((s - drawnEnd) * -step < CUT_STUB) return null; // what is left of this side is too short to keep
            Vec3 p = g.pointAt(s);
            BlockPos at = BlockPos.containing(p.x, p.y + 0.05, p.z);
            if (at.equals(owner) || at.equals(other)) return null;
            if (at.equals(avoid)) continue;
            BlockState state = level.getBlockState(at);
            if (TrackAnchorBlock.isTrackEnd(state) || !state.canBeReplaced()) continue;
            return new Cut(s, at.immutable());
        }
        return NO_ROOM;
    }

    private static EndDir nearest(Vec3 v) {
        return EndDir.nearest(v.x, v.z);
    }

    /**
     * Splits a piece in two at a broken-out section (sneak and right-click the end of the track at the gap, holding
     * rails). Both sides keep exactly the shape they had: each is simply cut off where the gap starts, and gets an end
     * there of its own. The end on the side the player clicked ({@code ownerSide}: the owner's side) is then chosen as
     * the start of a new piece, which carries straight on from that exact spot, as from the end of a plain rail.
     * Rails are neither made nor lost, give or take the rounding of a rail: any the sides need beyond what was left
     * come from the hand, and any left over drop.
     */
    public static boolean splitAt(ServerLevel level, BlockPos owner, BlockPos other, int section, net.minecraft.world.entity.player.Player player,
                                  net.minecraft.world.InteractionHand hand, boolean ownerSide) {
        ItemStack held = player.getItemInHand(hand);
        if (!CurvePlacement.isRailItem(held)) {
            player.displayClientMessage(Component.translatable("travelersrailways.curve.split_needs"), true);
            return false;
        }
        if (!(level.getBlockEntity(owner) instanceof TrackAnchorBlockEntity a)) return false;
        if (!(level.getBlockEntity(other) instanceof TrackAnchorBlockEntity b)) return false;
        Connection c = a.connectionTo(other);
        if (c == null || !c.ownedBy(owner) || !c.hasGap(section)) return false;
        CurveRiding.PieceKey key = CurveRiding.PieceKey.of(owner, other);
        if (CurveRiding.occupant(key, null, level) != null) {
            player.displayClientMessage(Component.translatable("travelersrailways.curve.train_on_piece"), true);
            return false;
        }
        RailType type = c.type();
        CurveGeometry g = c.geometry(owner);
        int n = segments(c, owner);
        double[] run = gapRun(owner, c, section, n), drawn = drawnRange(owner, c);
        int lo = (int) run[2], hi = (int) run[3];
        Cut ca = cutAt(level, g, run[0], -1, drawn[0], owner, other, null);
        Cut cb = cutAt(level, g, run[1], +1, drawn[1], owner, other, ca == null || ca == NO_ROOM ? null : ca.block());
        if (ca == NO_ROOM || cb == NO_ROOM) {
            player.displayClientMessage(Component.translatable("travelersrailways.curve.split_nowhere"), true);
            return false;
        }
        // each side is exactly the part of the old piece up to its cut
        Connection first = null, second = null; // seen from owner / from other
        if (ca != null) {
            CurveGeometry ga = g.part(0, g.tAt(ca.s()));
            EndDir back = nearest(new CurveGeometry(ga.p3, ga.p2, ga.p1, ga.p0).startHeading(c.mine().vec()));
            first = Connection.exact(ca.block(), c.mine(), back, type, ga, c.freeMine(), true);
        }
        if (cb != null) {
            CurveGeometry gb = g.part(g.tAt(cb.s()), 1);
            EndDir back = nearest(gb.startHeading(c.theirs().vec().scale(-1)));
            second = Connection.exact(cb.block(), c.theirs(), back, type, new CurveGeometry(gb.p3, gb.p2, gb.p1, gb.p0), c.freeTheirs(), true);
        }
        // the other broken-out sections stay broken, on whichever side they were
        java.util.List<Integer> gapsA = new java.util.ArrayList<>(), gapsB = new java.util.ArrayList<>();
        for (int gap : c.gaps()) {
            if (gap >= lo && gap <= hi) continue;
            double[] gr = sectionRange(owner, c, gap);
            double m = (gr[0] + gr[1]) / 2;
            Vec3 p = g.pointAt(m);
            if (m < run[0] && first != null) gapsA.add(nearestSection(owner, first, p)[0]);
            else if (m > run[1] && second != null) gapsB.add(nearestSection(other, second, p)[0]);
        }
        gapsA = new java.util.ArrayList<>(gapsA.stream().distinct().toList());
        gapsB = new java.util.ArrayList<>(gapsB.stream().distinct().toList());
        int nA = first == null ? 0 : segments(first, owner), nB = second == null ? 0 : segments(second, other);
        if (first != null && gapsA.size() >= nA) first = null; // nothing of it left
        if (second != null && gapsB.size() >= nB) second = null;
        int before = railsLeft(c, owner);
        int after = (first == null ? 0 : nA - gapsA.size()) + (second == null ? 0 : nB - gapsB.size());
        int extra = after - before;
        boolean free = player.getAbilities().instabuild;
        if (extra > 0 && !free) held.shrink(held.is(type.item()) ? Math.min(extra, held.getCount()) : 0);
        else if (extra < 0 && !free) Block.popResource(level, BlockPos.containing(g.pointAt((run[0] + run[1]) / 2)), new ItemStack(type.item(), -extra));
        CurveRiding.pieceRemoved(key);
        a.removeTo(other);
        b.removeTo(owner);
        TrackAnchorBlockEntity ma = first == null ? null : makeFreeEnd(level, ca.block(), type);
        TrackAnchorBlockEntity mb = second == null ? null : makeFreeEnd(level, cb.block(), type);
        if (first != null) {
            first = first.withGaps(gapsA);
            a.add(first);
            ma.add(first.reversed(owner));
        } else if (a.connections().isEmpty()) tidyLoneEnd(level, owner);
        if (second != null) {
            second = second.withGaps(gapsB);
            b.add(second);
            mb.add(second.reversed(other));
        } else if (b.connections().isEmpty()) tidyLoneEnd(level, other);
        dev.travelboy.travelersrailways.rail.RailNetwork.get(level).invalidate();
        Vec3 at = g.pointAt((run[0] + run[1]) / 2);
        level.playSound(null, at.x, at.y, at.z, net.minecraft.sounds.SoundEvents.METAL_PLACE, net.minecraft.sounds.SoundSource.BLOCKS, 1f, 1f);
        // start a new piece from the clicked side's end, carrying straight on from it
        CurvePlacement.End start;
        if (ownerSide) start = first != null ? new CurvePlacement.End(ca.block(), first.theirs().opposite()) : CurvePlacement.startFrom(level, owner, player);
        else start = second != null ? new CurvePlacement.End(cb.block(), second.theirs().opposite()) : CurvePlacement.startFrom(level, other, player);
        if (start != null && CurvePlacement.isRailItem(held)) {
            CurvePlacement.select(held, start, level.getGameTime());
            player.displayClientMessage(Component.translatable("travelersrailways.curve.split_started"), true);
        } else {
            player.displayClientMessage(Component.translatable("travelersrailways.curve.split_done"), true);
        }
        return true;
    }

    /**
     * A branch leaving an unbroken curve (sneak and right-click it, holding rails): the piece is split where it was
     * clicked into two that meet at a joint there, each keeping exactly the shape it had (the curve doesn't change at
     * all), and a new piece is started from the joint, carrying on along the curve the way the player looks. Once it is
     * built the joint is a switch: the track splits there, as at a turnout, the branch curving away gradually.
     */
    public static boolean branchAt(ServerLevel level, BlockPos owner, BlockPos other, int section, net.minecraft.world.entity.player.Player player,
                                   net.minecraft.world.InteractionHand hand) {
        ItemStack held = player.getItemInHand(hand);
        if (!CurvePlacement.isRailItem(held) || CurvePlacement.selection(held) != null) return false;
        if (!(level.getBlockEntity(owner) instanceof TrackAnchorBlockEntity a)) return false;
        if (!(level.getBlockEntity(other) instanceof TrackAnchorBlockEntity b)) return false;
        Connection c = a.connectionTo(other);
        if (c == null || !c.ownedBy(owner) || !c.intact()) return false;
        CurveRiding.PieceKey key = CurveRiding.PieceKey.of(owner, other);
        if (CurveRiding.occupant(key, null, level) != null) {
            player.displayClientMessage(Component.translatable("travelersrailways.curve.train_on_piece"), true);
            return false;
        }
        RailType type = c.type();
        CurveGeometry g = c.geometry(owner);
        int n = segments(c, owner);
        if (section < 0 || section >= n) return false;
        double[] r = sectionRange(owner, c, section), drawn = drawnRange(owner, c);
        double mid = (r[0] + r[1]) / 2;
        // One branch per spot: where a piece ends at a switch (a branch already leaves there), keep the new split
        // clear of the rails next to it, or the two branches would leave from the same place.
        double clearStart = dev.travelboy.travelersrailways.rail.Switches.isSwitch(level, owner) ? BRANCH_CLEAR : 1;
        double clearEnd = dev.travelboy.travelersrailways.rail.Switches.isSwitch(level, other) ? BRANCH_CLEAR : 1;
        if (clearStart > 1 && mid - drawn[0] < clearStart || clearEnd > 1 && drawn[1] - mid < clearEnd) {
            player.displayClientMessage(Component.translatable("travelersrailways.curve.branch_too_close"), true);
            return false;
        }
        // a free block for the joint, as near the click as can be
        double at = -1;
        BlockPos joint = null;
        search:
        for (double d = 0; d <= CUT_BACK; d += 0.125) {
            for (int sign : new int[] {1, -1}) {
                double s = mid + sign * d;
                if (s - drawn[0] < clearStart || drawn[1] - s < clearEnd) continue; // not right at an end: the branch needs room
                Vec3 p = g.pointAt(s);
                BlockPos pos = BlockPos.containing(p.x, p.y + 0.05, p.z);
                if (pos.equals(owner) || pos.equals(other)) continue;
                BlockState state = level.getBlockState(pos);
                if (TrackAnchorBlock.isTrackEnd(state) || !state.canBeReplaced()) continue;
                at = s;
                joint = pos.immutable();
                break search;
            }
        }
        if (joint == null) {
            player.displayClientMessage(Component.translatable("travelersrailways.curve.split_nowhere"), true);
            return false;
        }
        // the branch leaves the joint the way the player looks along the curve; it is a curve on this curve, so this
        // curve, back the other way, mustn't itself carry on from another curve
        Vec3 look = player.getLookAngle(), tan = g.tangentAt(at);
        boolean forward = look.x * tan.x + look.z * tan.z >= 0;
        int behind = forward ? curvesBeyond(level, owner, c.mine().vec(), c, 0) : curvesBeyond(level, other, c.theirs().vec(), c.reversed(owner), 0);
        if (2 + behind > MAX_CURVES_IN_A_ROW) {
            player.displayClientMessage(Component.translatable("travelersrailways.curve.chain_limit"), true);
            return false;
        }
        double t = g.tAt(at);
        CurveGeometry ga = g.part(0, t), gb = g.part(t, 1);
        EndDir back = nearest(new CurveGeometry(ga.p3, ga.p2, ga.p1, ga.p0).startHeading(c.mine().vec()));
        EndDir on = nearest(gb.startHeading(c.theirs().vec().scale(-1)));
        Connection first = Connection.exact(joint, c.mine(), back, type, ga, c.freeMine(), true); // seen from owner
        Connection second = Connection.exact(other, on, c.theirs(), type, gb, true, c.freeTheirs()); // seen from the joint
        int extra = segments(first, owner) + segments(second, joint) - railsLeft(c, owner);
        boolean free = player.getAbilities().instabuild;
        if (extra > 0 && !free) {
            if (!held.is(type.item()) || held.getCount() < extra) {
                player.displayClientMessage(Component.translatable("travelersrailways.curve.not_enough", extra, type.item().getDescription()), true);
                return false;
            }
            held.shrink(extra);
        } else if (extra < 0 && !free) Block.popResource(level, joint, new ItemStack(type.item(), -extra));
        CurveRiding.pieceRemoved(key);
        a.removeTo(other);
        b.removeTo(owner);
        TrackAnchorBlockEntity mj = makeFreeEnd(level, joint, type);
        a.add(first);
        mj.add(first.reversed(owner));
        mj.add(second);
        b.add(second.reversed(joint));
        dev.travelboy.travelersrailways.rail.RailNetwork.get(level).invalidate();
        Vec3 p = g.pointAt(at);
        level.playSound(null, p.x, p.y, p.z, net.minecraft.sounds.SoundEvents.METAL_PLACE, net.minecraft.sounds.SoundSource.BLOCKS, 1f, 1f);
        EndDir dir = forward ? on : back;
        CurvePlacement.select(held, new CurvePlacement.End(joint, dir), level.getGameTime());
        player.displayClientMessage(Component.translatable("travelersrailways.curve.branch_started"), true);
        return true;
    }

    /**
     * Sneak and right-click the last section before a cut-short end, holding rails: start a new piece from that end
     * (it has no block of its own to click).
     */
    public static boolean startFromEnd(ServerLevel level, BlockPos end, net.minecraft.world.entity.player.Player player, net.minecraft.world.InteractionHand hand) {
        ItemStack held = player.getItemInHand(hand);
        if (!CurvePlacement.isRailItem(held) || CurvePlacement.selection(held) != null) return false;
        CurvePlacement.End start = CurvePlacement.startFrom(level, end, player);
        if (start == null) return false;
        CurvePlacement.select(held, start, level.getGameTime());
        player.displayClientMessage(Component.translatable("travelersrailways.curve.started"), true);
        level.playSound(null, end, net.minecraft.sounds.SoundEvents.METAL_PLACE, net.minecraft.sounds.SoundSource.BLOCKS, 0.6f, 1.4f);
        return true;
    }

    // ------------------------------------------------------------------ joining cut ends again

    /** How far (blocks) from a click two cut ends may be found, and how long the piece joining them may be. */
    private static final double JOIN_REACH = 1.5, JOIN_LONGEST = 8;

    /** Two cut-short ends that a new piece could join up: from {@code a} leaving in {@code da} to {@code b} leaving in {@code db}. */
    public record Join(BlockPos a, EndDir da, BlockPos b, EndDir db) {}

    /** A loose end that is the exact end of a cut-short piece (no rail block of its own), and the way a piece would leave it. */
    @Nullable
    private static EndDir looseFreeEnd(TrackAnchorBlockEntity be) {
        if (be.isRemoved() || be.connections().size() != 1 || !be.free()) return null;
        EndDir d = be.connections().get(0).mine().opposite();
        return be.canAdd(d) ? d : null;
    }

    /** The cut-short loose end nearest {@code at} (within {@code reach}), other than {@code except}, or null. */
    @Nullable
    public static CurvePlacement.End looseEndNear(Level level, Vec3 at, double reach, @Nullable BlockPos except) {
        CurvePlacement.End best = null;
        double bestD = reach * reach;
        for (TrackAnchorBlockEntity be : CurveSections.anchorsNear(level, at, reach + 2)) {
            EndDir d = looseFreeEnd(be);
            if (d == null || be.getBlockPos().equals(except)) continue;
            double dist = port(level, be.getBlockPos(), d).point().distanceToSqr(at);
            if (dist < bestD) { bestD = dist; best = new CurvePlacement.End(be.getBlockPos(), d); }
        }
        return best;
    }

    /**
     * Laying a piece from {@code start}: the cut-short loose end it could join up with, if aiming at {@code at} is
     * anywhere along that joining piece (the gap between them, say). Null if there is none.
     */
    @Nullable
    public static CurvePlacement.End joinTarget(Level level, CurvePlacement.End start, Vec3 at, RailType type) {
        CurvePlacement.End best = null;
        double bestD = JOIN_REACH;
        for (TrackAnchorBlockEntity be : CurveSections.anchorsNear(level, at, JOIN_LONGEST + 2)) {
            EndDir d = looseFreeEnd(be);
            BlockPos pos = be.getBlockPos();
            if (d == null || pos.equals(start.pos()) || Vec3.atCenterOf(pos).distanceTo(at) > JOIN_LONGEST) continue;
            CurveGeometry g = geometry(level, start.pos(), start.dir(), pos, d);
            if (g.length > JOIN_LONGEST * 2 || check(level, start.pos(), start.dir(), pos, d, type) != null) continue;
            for (double s = 0; s <= g.length; s += 0.25) {
                double dist = g.pointAt(s).distanceTo(at);
                if (dist < bestD) { bestD = dist; best = new CurvePlacement.End(pos, d); }
            }
        }
        return best;
    }

    /**
     * Laying a piece from {@code start}, aiming at {@code at} just beside an existing end of track (a curve's loose
     * end, or the open end of a straight plain rail): that end, if the piece can be built to it. Aiming a little off
     * an end means that end; it must not leave a new end block of its own right next to it. Null if there is none.
     */
    @Nullable
    public static CurvePlacement.End endNear(Level level, Vec3 at, CurvePlacement.End start, RailType type) {
        CurvePlacement.End best = null;
        double bestD = 1.6 * 1.6;
        BlockPos c = BlockPos.containing(at);
        for (BlockPos pos : BlockPos.betweenClosed(c.offset(-2, -1, -2), c.offset(2, 1, 2))) {
            if (pos.equals(start.pos())) continue;
            Vec3 mid = CurveGeometry.endPoint(pos);
            double dx = mid.x - at.x, dz = mid.z - at.z, d = dx * dx + dz * dz;
            if (d >= bestD || Math.abs(mid.y - at.y) > 1.1) continue;
            EndDir dir = null;
            BlockState s = level.getBlockState(pos);
            if (TrackAnchorBlock.isTrackEnd(s) && level.getBlockEntity(pos) instanceof TrackAnchorBlockEntity be) {
                if (be.connections().size() == 1) dir = be.connections().get(0).mine().opposite();
            } else if (plainType(s) != null) {
                // the end of a straight line of rails, facing the way the new piece comes in
                Vec3 back = Vec3.atCenterOf(start.pos()).subtract(Vec3.atCenterOf(pos));
                dir = plainShape(s) == RailShape.NORTH_SOUTH ? (back.z < 0 ? EndDir.N : EndDir.S) : (back.x < 0 ? EndDir.W : EndDir.E);
                net.minecraft.core.Direction side = dir.cardinal();
                if (side == null || dev.travelboy.travelersrailways.rail.RailGeometry.next(level, pos, side, false) != null) dir = null; // not an open end
            }
            if (dir == null || check(level, start.pos(), start.dir(), pos, dir, type) != null) continue;
            bestD = d;
            best = new CurvePlacement.End(pos.immutable(), dir);
        }
        return best;
    }

    /** True if {@code end} is the exact end of a cut-short piece (no rail block of its own). */
    public static boolean isCutEnd(net.minecraft.world.level.BlockGetter level, CurvePlacement.End end) {
        return port(level, end.pos(), end.dir()).free();
    }

    /**
     * Two cut-short ends, close to {@code at}, that a piece of {@code type} can join again (right-click the gap
     * between them holding rails): the pair whose joining piece passes nearest the click. Null if there is none.
     */
    @Nullable
    public static Join joinNear(Level level, Vec3 at, RailType type) {
        java.util.List<TrackAnchorBlockEntity> ends = new java.util.ArrayList<>();
        for (TrackAnchorBlockEntity be : CurveSections.anchorsNear(level, at, JOIN_LONGEST + 2)) {
            if (looseFreeEnd(be) != null && Vec3.atCenterOf(be.getBlockPos()).distanceTo(at) <= JOIN_LONGEST) ends.add(be);
        }
        Join best = null;
        double bestD = JOIN_REACH;
        for (int i = 0; i < ends.size(); i++) for (int j = i + 1; j < ends.size(); j++) {
            BlockPos a = ends.get(i).getBlockPos(), b = ends.get(j).getBlockPos();
            EndDir da = looseFreeEnd(ends.get(i)), db = looseFreeEnd(ends.get(j));
            CurveGeometry g = geometry(level, a, da, b, db);
            if (g.length > JOIN_LONGEST || check(level, a, da, b, db, type, false) != null) continue;
            double near = Double.MAX_VALUE;
            for (double s = 0; s <= g.length; s += 0.25) near = Math.min(near, g.pointAt(s).distanceTo(at));
            if (near < bestD) { bestD = near; best = new Join(a, da, b, db); }
        }
        return best;
    }

    /** Joins cut-short ends {@code a} and {@code b} (the join offered to the client), with the rails in the main hand. */
    public static boolean joinEnds(ServerLevel level, BlockPos a, BlockPos b, net.minecraft.world.entity.player.Player player) {
        RailType type = RailTypes.byItem(player.getMainHandItem());
        if (type == null || !type.curves) return false;
        if (!(level.getBlockEntity(a) instanceof TrackAnchorBlockEntity ea) || !(level.getBlockEntity(b) instanceof TrackAnchorBlockEntity eb)) return false;
        EndDir da = looseFreeEnd(ea), db = looseFreeEnd(eb);
        if (da == null || db == null) return false;
        return join(level, new Join(a, da, b, db), player, type);
    }

    /** Joins two cut-short ends with a new piece, paid for with rails of {@code type} from the inventory. */
    public static boolean join(ServerLevel level, Join j, net.minecraft.world.entity.player.Player player, RailType type) {
        if (check(level, j.a(), j.da(), j.b(), j.db(), type, false) != null) return false;
        int cost = cost(level, j.a(), j.da(), j.b(), j.db(), type);
        net.minecraft.world.item.Item item = type.item();
        boolean free = player.getAbilities().instabuild;
        if (!free) {
            int have = player.getInventory().clearOrCountMatchingItems(st -> st.is(item), 0, player.inventoryMenu.getCraftSlots());
            if (have < cost) {
                player.displayClientMessage(Component.translatable("travelersrailways.curve.not_enough", cost, item.getDescription()), true);
                return false;
            }
        }
        if (create(level, j.a(), j.da(), j.b(), j.db(), type, false) == null) return false;
        if (!free) player.getInventory().clearOrCountMatchingItems(st -> st.is(item), cost, player.inventoryMenu.getCraftSlots());
        Vec3 mid = Vec3.atCenterOf(j.a()).add(Vec3.atCenterOf(j.b())).scale(0.5);
        level.playSound(null, mid.x, mid.y, mid.z, net.minecraft.sounds.SoundEvents.METAL_PLACE, net.minecraft.sounds.SoundSource.BLOCKS, 1f, 1f);
        player.displayClientMessage(Component.translatable("travelersrailways.curve.joined", cost), true);
        return true;
    }

    /** An end with no block of its own (a cut-short piece's exact end): an invisible end block holding it. */
    private static TrackAnchorBlockEntity makeFreeEnd(Level level, BlockPos pos, RailType type) {
        return makeJoint(level, pos, type);
    }

    /** A block holding pieces with no rail of its own: a diagonal joint, or a cut-short piece's exact end. */
    private static TrackAnchorBlockEntity makeJoint(Level level, BlockPos pos, RailType type) {
        boolean water = level.getFluidState(pos).is(net.minecraft.tags.FluidTags.WATER);
        level.setBlock(pos, ModBlocks.TRACK_JOINT.get().defaultBlockState().setValue(dev.travelboy.travelersrailways.block.TrackJointBlock.WATERLOGGED, water), Block.UPDATE_ALL);
        TrackAnchorBlockEntity be = (TrackAnchorBlockEntity) level.getBlockEntity(pos);
        be.setBaseType(type);
        return be;
    }

    /** The section of {@code c} (seen from {@code self}) whose middle is nearest {@code p}, and the squared distance. */
    private static int[] nearestSection(BlockPos self, Connection c, Vec3 p) {
        BlockPos owner = owner(self, c);
        Connection fromOwner = owner.equals(self) ? c : c.reversed(self);
        int n = segments(fromOwner, owner);
        CurveGeometry g = fromOwner.geometry(owner);
        int best = 0;
        double bestD = Double.MAX_VALUE;
        for (int i = 0; i < n; i++) {
            double[] r = sectionRange(owner, fromOwner, i);
            double d = g.pointAt((r[0] + r[1]) / 2).distanceToSqr(p);
            if (d < bestD) { bestD = d; best = i; }
        }
        return new int[] {best, (int) Math.min(Integer.MAX_VALUE, bestD * 1000)};
    }

    // ------------------------------------------------------------------ straight runs as plain rails

    /**
     * If a placement from {@code a} to {@code b} is a straight, level line along north/south or east/west with solid
     * ground under every new rail, the positions that get a plain rail block (start excluded, an empty target
     * included). Otherwise null: the placement becomes a curve piece.
     */
    @Nullable
    public static java.util.List<BlockPos> straightRun(Level level, BlockPos a, EndDir da, BlockPos b, EndDir db, RailType type) {
        net.minecraft.core.Direction d = da.cardinal();
        if (d == null || db != da.opposite() || a.getY() != b.getY()) return null;
        if (port(level, a, da).free() || port(level, b, db).free()) return null;
        int dx = b.getX() - a.getX(), dz = b.getZ() - a.getZ();
        int steps = Math.abs(dx) + Math.abs(dz);
        if (steps < 1 || dx * d.getStepZ() != 0 || dz * d.getStepX() != 0) return null;
        if (dx * d.getStepX() + dz * d.getStepZ() != steps) return null; // target lies the other way
        if (!(type.block() instanceof net.minecraft.world.level.block.BaseRailBlock)) return null;
        java.util.List<BlockPos> out = new java.util.ArrayList<>();
        for (int i = 1; i <= steps; i++) {
            BlockPos p = a.relative(d, i);
            BlockState s = level.getBlockState(p);
            if (i == steps && (plainType(s) != null || TrackAnchorBlock.isTrackEnd(s))) break; // ends on existing track
            if (!s.canBeReplaced() || !s.getFluidState().isEmpty()) return null;
            if (!net.minecraft.world.level.block.Block.canSupportRigidBlock(level, p.below())) return null;
            out.add(p);
        }
        return out;
    }

    /** Lays plain rails along a straight run (from {@link #straightRun}). */
    public static void layStraight(Level level, java.util.List<BlockPos> run, EndDir dir, RailType type) {
        BlockState rail = plainRail(type, axisShape(dir));
        for (BlockPos p : run) level.setBlock(p, rail, Block.UPDATE_ALL);
        dev.travelboy.travelersrailways.rail.RailNetwork.get(level).invalidate();
    }

    // ------------------------------------------------------------------ removing

    /** An end block was broken: remove its pieces from the other ends, drop their rails, tidy up lone ends. */
    public static void anchorRemoved(ServerLevel level, BlockPos pos, TrackAnchorBlockEntity be) {
        for (Connection c : be.connections()) {
            CurveRiding.wreckTrains(level, CurveRiding.PieceKey.of(pos, c.other()));
            CurveRiding.pieceRemoved(CurveRiding.PieceKey.of(pos, c.other()));
            CurveGeometry g = c.geometry(pos);
            int rails = railsLeft(c, pos);
            if (!be.noDrops && rails > 0) {
                Vec3 mid = g.pointAt(g.length / 2);
                Block.popResource(level, BlockPos.containing(mid), new ItemStack(c.type().item(), rails));
            }
            if (level.getBlockEntity(c.other()) instanceof TrackAnchorBlockEntity other) {
                other.removeTo(pos);
                if (other.connections().isEmpty()) tidyLoneEnd(level, c.other());
            }
        }
        dev.travelboy.travelersrailways.rail.RailNetwork.get(level).invalidate();
    }

    /** Removes one piece (both ends stay, turning back into plain rails if nothing else uses them). */
    public static void removePiece(ServerLevel level, BlockPos pos, Connection c, boolean drop) {
        CurveRiding.wreckTrains(level, CurveRiding.PieceKey.of(pos, c.other()));
        CurveRiding.pieceRemoved(CurveRiding.PieceKey.of(pos, c.other()));
        CurveGeometry g = c.geometry(pos);
        if (drop && railsLeft(c, pos) > 0)
            Block.popResource(level, BlockPos.containing(g.pointAt(g.length / 2)), new ItemStack(c.type().item(), railsLeft(c, pos)));
        if (level.getBlockEntity(pos) instanceof TrackAnchorBlockEntity a) {
            a.removeTo(c.other());
            if (a.connections().isEmpty()) tidyLoneEnd(level, pos);
        }
        if (level.getBlockEntity(c.other()) instanceof TrackAnchorBlockEntity b) {
            b.removeTo(pos);
            if (b.connections().isEmpty()) tidyLoneEnd(level, c.other());
        }
        dev.travelboy.travelersrailways.rail.RailNetwork.get(level).invalidate();
    }

    /** An end with no pieces left becomes a plain rail again (or disappears, at a diagonal joint). */
    private static void tidyLoneEnd(ServerLevel level, BlockPos pos) {
        BlockState s = level.getBlockState(pos);
        if (!TrackAnchorBlock.isTrackEnd(s)) return;
        RailType base = level.getBlockEntity(pos) instanceof TrackAnchorBlockEntity be ? be.baseType() : RailTypes.RAIL;
        if (level.getBlockEntity(pos) instanceof TrackAnchorBlockEntity be) be.noDrops = true;
        if (TrackAnchorBlock.isJoint(s)) level.setBlock(pos, s.getFluidState().isSource() ? Blocks.WATER.defaultBlockState() : Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        else level.setBlock(pos, plainRail(base, s.getValue(TrackAnchorBlock.SHAPE)), Block.UPDATE_ALL);
    }

    /** The kind of plain (block) rail at this state that curve pieces may start from, or null. */
    @Nullable
    public static RailType plainType(BlockState s) {
        if (!(s.getBlock() instanceof net.minecraft.world.level.block.BaseRailBlock rail) || s.getBlock() instanceof TrackAnchorBlock) return null;
        RailType t = RailTypes.byState(s);
        if (t == null || t == RailTypes.POWERED_RAIL) return null;
        RailShape shape = plainShape(s);
        return shape == RailShape.NORTH_SOUTH || shape == RailShape.EAST_WEST ? t : null;
    }

    @Nullable
    public static RailShape plainShape(BlockState s) {
        if (!(s.getBlock() instanceof net.minecraft.world.level.block.BaseRailBlock rail)) return null;
        var prop = rail.getShapeProperty();
        return s.hasProperty(prop) ? s.getValue(prop) : null;
    }

    /** A plain rail block of this kind lying along {@code shape}. */
    public static BlockState plainRail(RailType type, RailShape shape) {
        Block b = type.block();
        if (b instanceof net.minecraft.world.level.block.BaseRailBlock rail && b.defaultBlockState().hasProperty(rail.getShapeProperty())
            && rail.getShapeProperty().getPossibleValues().contains(shape)) {
            return b.defaultBlockState().setValue(rail.getShapeProperty(), shape);
        }
        return Blocks.RAIL.defaultBlockState().setValue(RailBlock.SHAPE, shape);
    }

    /** Where the track leads when leaving end block {@code pos} along piece(s) starting in {@code dir}. */
    public record Followed(BlockPos end, net.minecraft.core.Direction enteredFrom, double length, java.util.List<CurveRiding.PieceKey> pieces) {}

    /**
     * Follows the piece leaving {@code pos} in {@code dir}, and any pieces continuing straight on through joints,
     * to the first end block where normal rails take over, or to a switch (where the track splits: there the way the
     * track arrives is given as the switch's label for it, see {@link dev.travelboy.travelersrailways.rail.Switches}).
     * Null if there is no piece that way, or the track stops at a joint.
     */
    @Nullable
    public static Followed follow(net.minecraft.world.level.BlockGetter level, BlockPos pos, EndDir dir) {
        if (!(level.getBlockEntity(pos) instanceof TrackAnchorBlockEntity be)) return null;
        Connection c = be.connection(dir);
        return c == null ? null : followPiece(level, pos, c);
    }

    /** As {@link #follow}, starting along the given piece of the end block at {@code pos}. */
    @Nullable
    public static Followed followPiece(net.minecraft.world.level.BlockGetter level, BlockPos pos, Connection first) {
        double length = 0;
        java.util.List<CurveRiding.PieceKey> pieces = new java.util.ArrayList<>();
        BlockPos at = pos;
        Connection c = first;
        for (int guard = 0; guard < 64; guard++) {
            if (c == null || !c.intact()) return null;
            length += c.geometry(at).length;
            pieces.add(CurveRiding.PieceKey.of(at, c.other()));
            BlockPos end = c.other();
            EndDir onward = c.theirs().opposite();
            var sw = dev.travelboy.travelersrailways.rail.Switches.layout(level, end);
            if (sw != null) {
                net.minecraft.core.Direction label = sw.labelTo(at);
                return label == null ? null : new Followed(end, label, length, pieces);
            }
            BlockState s = level.getBlockState(end);
            boolean joint = TrackAnchorBlock.isJoint(s);
            if (!joint && c.theirs().cardinal() != null) {
                // a normal end block: rail movement (and anything beyond) takes over from here
                return new Followed(end, c.theirs().cardinal(), length, pieces);
            }
            if (!(level.getBlockEntity(end) instanceof TrackAnchorBlockEntity next)) return null;
            at = end;
            c = next.connection(onward);
        }
        return null;
    }
}
