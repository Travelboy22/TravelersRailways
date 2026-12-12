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
        return Math.max(1, (int) Math.ceil((g.length - 1) * type.curveCost - 1.0E-6));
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
        if (!type.curves) return Component.translatable("travelersrailways.curve.not_curvable", type.item().getDescription());
        Component shape = shapeProblem(level, a, da, b, db, type, 1);
        if (shape != null) return shape;
        if (!canAnchor(level, a, da)) return Component.translatable("travelersrailways.curve.end_blocked", a.toShortString());
        if (!canAnchor(level, b, db)) return Component.translatable("travelersrailways.curve.end_blocked", b.toShortString());
        return null;
    }

    /** What is wrong with the shape of a piece (length, slope, sharpness, the way it leaves its ends, blocks in the way), or null. */
    @Nullable
    private static Component shapeProblem(Level level, BlockPos a, EndDir da, BlockPos b, EndDir db, RailType type, double radiusFactor) {
        if (a.equals(b)) return Component.translatable("travelersrailways.curve.same_block");
        Vec3 ab = Vec3.atCenterOf(b).subtract(Vec3.atCenterOf(a));
        Vec3 flat = new Vec3(ab.x, 0, ab.z);
        if (flat.lengthSqr() < 1.0E-6) return Component.translatable("travelersrailways.curve.same_block");
        Vec3 dir = flat.normalize();
        if (dir.dot(da.vec()) < 0.2 || dir.scale(-1).dot(db.vec()) < 0.2) return Component.translatable("travelersrailways.curve.wrong_way");
        CurveGeometry g = CurveGeometry.of(a, da, b, db);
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
        if (s.getBlock() instanceof TrackAnchorBlock) {
            if (level.getBlockEntity(pos) instanceof TrackAnchorBlockEntity be) {
                if (!be.canAdd(dir)) return false;
                boolean diag = s.getValue(TrackAnchorBlock.DIAGONAL);
                if (diag != dir.diagonal()) return false;
                return diag || s.getValue(TrackAnchorBlock.SHAPE) == axisShape(dir);
            }
            return false;
        }
        RailType type = plainType(s);
        if (type != null) {
            return !dir.diagonal() && plainShape(s) == axisShape(dir);
        }
        return s.canBeReplaced();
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
            if (state.getBlock() instanceof TrackAnchorBlock) continue;
            if (!state.getCollisionShape(level, at).isEmpty()) return at;
        }
        return null;
    }

    /** Builds the piece (after {@link #check}). Returns its geometry, or null if it can't be built. */
    @Nullable
    public static CurveGeometry create(Level level, BlockPos a, EndDir da, BlockPos b, EndDir db, RailType type) {
        if (check(level, a, da, b, db, type) != null) return null;
        TrackAnchorBlockEntity ea = makeAnchor(level, a, da, type);
        TrackAnchorBlockEntity eb = makeAnchor(level, b, db, type);
        if (ea == null || eb == null) return null;
        Connection ca = new Connection(b.immutable(), da, db, type);
        ea.add(ca);
        eb.add(ca.reversed(a.immutable()));
        dev.travelboy.travelersrailways.rail.RailNetwork.get(level).invalidate();
        return ca.geometry(a);
    }

    @Nullable
    private static TrackAnchorBlockEntity makeAnchor(Level level, BlockPos pos, EndDir dir, RailType laid) {
        BlockState s = level.getBlockState(pos);
        if (!(s.getBlock() instanceof TrackAnchorBlock)) {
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
        return cost(c.geometry(self), c.type());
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
        double start = fromOwner.mine().diagonal() ? 0 : 0.5, end = g.length - (fromOwner.theirs().diagonal() ? 0 : 0.5);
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
        CurveRiding.PieceKey key = CurveRiding.PieceKey.of(owner, other);
        if (CurveRiding.occupant(key, null, level) != null) {
            player.displayClientMessage(Component.translatable("travelersrailways.curve.train_on_piece"), true);
            return false;
        }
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
        CurveRiding.pieceRemoved(key);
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
        if (CurveRiding.occupant(CurveRiding.PieceKey.of(owner, other), null, level) != null) {
            player.displayClientMessage(Component.translatable("travelersrailways.curve.train_on_piece"), true);
            return false;
        }
        Vec3 mid = c.geometry(owner).pointAt(c.geometry(owner).length / 2);
        level.playSound(null, mid.x, mid.y, mid.z, net.minecraft.sounds.SoundEvents.METAL_BREAK, net.minecraft.sounds.SoundSource.BLOCKS, 1f, 0.8f);
        removePiece(level, owner, c, !player.getAbilities().instabuild);
        return true;
    }

    /** How close (blocks) a split-off part must keep to the old track to be allowed {@link #SPLIT_RADIUS} of the minimum radius. */
    private static final double SPLIT_CLOSE = 0.35;
    private static final double SPLIT_RADIUS = 0.8;

    /** A new end block for one side of a split piece, and the way its free side points (into the gap). */
    public record SplitEnd(BlockPos at, EndDir free) {}

    /**
     * Finds where the part of a piece from {@code fixed} (leaving it {@code fixedDir}, geometry {@code g} measured from
     * there) can end, at or a little before distance {@code edge}: a free block on the old track, facing one of the 8
     * directions close to the way the track runs there, such that the shortened part can be built and follows the
     * old track as closely as possible. Null if there is no such place.
     */
    @Nullable
    private static SplitEnd findEnd(Level level, BlockPos fixed, EndDir fixedDir, CurveGeometry g, double edge, RailType type,
                                    BlockPos farEnd, @Nullable BlockPos avoid, java.util.List<Vec3> old) {
        SplitEnd best = null;
        double bestScore = Double.MAX_VALUE;
        java.util.Set<BlockPos> tried = new java.util.HashSet<>();
        for (double s = edge + 0.5; s >= edge - 2.5; s -= 0.25) {
            if (s < 1.0 || s > g.length - 0.5) continue;
            Vec3 p = g.pointAt(s);
            BlockPos at = BlockPos.containing(p.x, p.y + 0.05, p.z);
            if (at.equals(fixed) || at.equals(farEnd) || at.equals(avoid) || !tried.add(at)) continue;
            Vec3 t = g.tangentAt(s);
            EndDir near = EndDir.nearest(t.x, t.z);
            for (int k = -1; k <= 1; k++) {
                EndDir d = EndDir.values()[(near.ordinal() + k + 8) % 8]; // the way on, into the gap
                if (!canAnchor(level, at, d.opposite())) continue;
                double stray = stray(CurveGeometry.of(fixed, fixedDir, at, d.opposite()), old);
                double radiusFactor = stray <= SPLIT_CLOSE ? SPLIT_RADIUS : 1;
                if (shapeProblem(level, fixed, fixedDir, at, d.opposite(), type, radiusFactor) != null) continue;
                double score = stray + 0.1 * Math.abs(s - edge);
                if (score < bestScore) {
                    bestScore = score;
                    best = new SplitEnd(at.immutable(), d);
                }
            }
        }
        return best;
    }

    private static double stray(CurveGeometry g, java.util.List<Vec3> old) {
        double worst = 0;
        for (double s = 0; s <= g.length; s += 0.5) {
            Vec3 p = g.pointAt(s);
            double near = Double.MAX_VALUE;
            for (Vec3 o : old) near = Math.min(near, o.distanceToSqr(p));
            worst = Math.max(worst, near);
        }
        return Math.sqrt(worst);
    }

    /**
     * Splits a piece in two at a broken-out section (sneak and right-click the end of the track at the gap, holding
     * rails): each side gets an end block of its own beside the gap, so the track has two loose ends there, the way a
     * line of plain rails ends. The end on the side the player clicked ({@code ownerSide}: the owner's side) is then
     * chosen as the start of a new piece, as if the player had right-clicked the end of a plain rail.
     * Rails are neither made nor lost: a new end block on an empty spot costs a rail (from the hand, if it holds this
     * kind of rail; any still missing are left as gaps beside the new ends), and rails left over drop.
     */
    public static boolean splitAt(ServerLevel level, BlockPos owner, BlockPos other, int section, net.minecraft.world.entity.player.Player player,
                                  net.minecraft.world.InteractionHand hand, boolean ownerSide) {
        if (!(level.getBlockEntity(owner) instanceof TrackAnchorBlockEntity a)) return false;
        if (!(level.getBlockEntity(other) instanceof TrackAnchorBlockEntity b)) return false;
        Connection c = a.connectionTo(other);
        if (c == null || !c.ownedBy(owner) || !c.hasGap(section)) return false;
        ItemStack held = player.getItemInHand(hand);
        if (!CurvePlacement.isRailItem(held)) {
            player.displayClientMessage(Component.translatable("travelersrailways.curve.split_needs"), true);
            return false;
        }
        CurveRiding.PieceKey key = CurveRiding.PieceKey.of(owner, other);
        if (CurveRiding.occupant(key, null, level) != null) {
            player.displayClientMessage(Component.translatable("travelersrailways.curve.train_on_piece"), true);
            return false;
        }
        RailType type = c.type();
        CurveGeometry g = c.geometry(owner);
        Connection rev = c.reversed(owner); // the piece seen from the other end
        CurveGeometry gr = rev.geometry(other);
        double[] r = sectionRange(owner, c, section), drawn = drawnRange(owner, c);
        java.util.List<Vec3> old = new java.util.ArrayList<>();
        for (double s = 0; s <= g.length; s += 0.25) old.add(g.pointAt(s));
        // a side shorter than a block is simply taken up
        boolean hasA = r[0] - drawn[0] >= 1.0, hasB = drawn[1] - r[1] >= 1.0;
        SplitEnd ea = hasA ? findEnd(level, owner, c.mine(), g, r[0], type, other, null, old) : null;
        SplitEnd eb = hasB ? findEnd(level, other, c.theirs(), gr, g.length - r[1], type, owner, ea == null ? null : ea.at(), old) : null;
        if ((hasA && ea == null) || (hasB && eb == null)) {
            player.displayClientMessage(Component.translatable("travelersrailways.curve.split_nowhere"), true);
            return false;
        }
        Connection first = hasA ? new Connection(ea.at(), c.mine(), ea.free().opposite(), type) : null;   // seen from owner
        Connection second = hasB ? new Connection(eb.at(), c.theirs(), eb.free().opposite(), type) : null; // seen from other
        // the other broken-out sections stay broken, on whichever side they were
        java.util.List<Integer> gapsA = new java.util.ArrayList<>(), gapsB = new java.util.ArrayList<>();
        for (int gap : c.gaps()) {
            if (gap == section) continue;
            double[] gr2 = sectionRange(owner, c, gap);
            double m = (gr2[0] + gr2[1]) / 2;
            Vec3 p = g.pointAt(m);
            if (m < r[0] && first != null) gapsA.add(nearestSection(owner, first, p)[0]);
            else if (m > r[1] && second != null) gapsB.add(nearestSection(other, second, p)[0]);
        }
        gapsA = new java.util.ArrayList<>(gapsA.stream().distinct().toList());
        gapsB = new java.util.ArrayList<>(gapsB.stream().distinct().toList());
        int nA = first == null ? 0 : segments(first, owner), nB = second == null ? 0 : segments(second, other);
        boolean newA = first != null && isEmptySpot(level, ea.at()), newB = second != null && isEmptySpot(level, eb.at());
        int before = railsLeft(c, owner);
        int after = (nA - gapsA.size()) + (nB - gapsB.size()) + (newA ? 1 : 0) + (newB ? 1 : 0);
        int extra = after - before;
        boolean free = player.getAbilities().instabuild;
        if (extra > 0 && !free) {
            int take = held.is(type.item()) ? Math.min(extra, held.getCount()) : 0;
            held.shrink(take);
            int missing = extra - take;
            // still short: leave the sections beside the new ends out (sections count from each piece's owner end)
            if (first != null) missing = gapsNearEnd(gapsA, nA, !owner(owner, first).equals(owner), missing);
            if (second != null) missing = gapsNearEnd(gapsB, nB, !owner(other, second).equals(other), missing);
        } else if (extra < 0 && !free) {
            Block.popResource(level, BlockPos.containing(g.pointAt((r[0] + r[1]) / 2)), new ItemStack(type.item(), -extra));
        }
        CurveRiding.pieceRemoved(key);
        a.removeTo(other);
        b.removeTo(owner);
        TrackAnchorBlockEntity ma = first == null ? null : makeAnchor(level, ea.at(), ea.free(), type);
        TrackAnchorBlockEntity mb = second == null ? null : makeAnchor(level, eb.at(), eb.free(), type);
        if ((first != null && ma == null) || (second != null && mb == null)) { // put the old piece back
            if (ma != null) tidyLoneEnd(level, ea.at());
            if (mb != null) tidyLoneEnd(level, eb.at());
            a.add(c);
            b.add(rev);
            return false;
        }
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
        Vec3 mid = g.pointAt((r[0] + r[1]) / 2);
        level.playSound(null, mid.x, mid.y, mid.z, net.minecraft.sounds.SoundEvents.METAL_PLACE, net.minecraft.sounds.SoundSource.BLOCKS, 1f, 1f);
        // start a new piece from the clicked side's end, as from the end of a plain rail
        CurvePlacement.End start = null;
        if (ownerSide) start = first != null ? new CurvePlacement.End(ea.at(), ea.free()) : CurvePlacement.startFrom(level, owner, player);
        else start = second != null ? new CurvePlacement.End(eb.at(), eb.free()) : CurvePlacement.startFrom(level, other, player);
        if (start != null && CurvePlacement.isRailItem(held)) {
            CurvePlacement.select(held, start, level.getGameTime());
            player.displayClientMessage(Component.translatable("travelersrailways.curve.split_started"), true);
        } else {
            player.displayClientMessage(Component.translatable("travelersrailways.curve.split_done"), true);
        }
        return true;
    }

    private static boolean isEmptySpot(Level level, BlockPos pos) {
        BlockState s = level.getBlockState(pos);
        return !(s.getBlock() instanceof TrackAnchorBlock) && plainType(s) == null;
    }

    /** Adds up to {@code missing} gaps to a piece of {@code n} sections, starting beside its new end; returns how many are still missing. */
    private static int gapsNearEnd(java.util.List<Integer> gaps, int n, boolean newEndIsOwner, int missing) {
        for (int i = 0; missing > 0 && i < n && gaps.size() < n - 1; i++) {
            int s = newEndIsOwner ? i : n - 1 - i;
            if (!gaps.contains(s)) { gaps.add(s); missing--; }
        }
        return missing;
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
        int dx = b.getX() - a.getX(), dz = b.getZ() - a.getZ();
        int steps = Math.abs(dx) + Math.abs(dz);
        if (steps < 1 || dx * d.getStepZ() != 0 || dz * d.getStepX() != 0) return null;
        if (dx * d.getStepX() + dz * d.getStepZ() != steps) return null; // target lies the other way
        if (!(type.block() instanceof net.minecraft.world.level.block.BaseRailBlock)) return null;
        java.util.List<BlockPos> out = new java.util.ArrayList<>();
        for (int i = 1; i <= steps; i++) {
            BlockPos p = a.relative(d, i);
            BlockState s = level.getBlockState(p);
            if (i == steps && (plainType(s) != null || s.getBlock() instanceof TrackAnchorBlock)) break; // ends on existing track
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
        if (!(s.getBlock() instanceof TrackAnchorBlock)) return;
        RailType base = level.getBlockEntity(pos) instanceof TrackAnchorBlockEntity be ? be.baseType() : RailTypes.RAIL;
        if (level.getBlockEntity(pos) instanceof TrackAnchorBlockEntity be) be.noDrops = true;
        if (s.getValue(TrackAnchorBlock.DIAGONAL)) level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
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
     * to the first end block where normal rails take over. Null if there is no piece that way, or the track stops
     * at a joint.
     */
    @Nullable
    public static Followed follow(net.minecraft.world.level.BlockGetter level, BlockPos pos, EndDir dir) {
        double length = 0;
        java.util.List<CurveRiding.PieceKey> pieces = new java.util.ArrayList<>();
        BlockPos at = pos;
        EndDir d = dir;
        for (int guard = 0; guard < 64; guard++) {
            if (!(level.getBlockEntity(at) instanceof TrackAnchorBlockEntity be)) return null;
            Connection c = be.connection(d);
            if (c == null) return null;
            length += c.geometry(at).length;
            pieces.add(CurveRiding.PieceKey.of(at, c.other()));
            BlockPos end = c.other();
            EndDir onward = c.theirs().opposite();
            BlockState s = level.getBlockState(end);
            boolean joint = s.getBlock() instanceof TrackAnchorBlock && s.getValue(TrackAnchorBlock.DIAGONAL);
            if (!joint && c.theirs().cardinal() != null) {
                // a normal end block: rail movement (and anything beyond) takes over from here
                return new Followed(end, c.theirs().cardinal(), length, pieces);
            }
            at = end;
            d = onward;
        }
        return null;
    }
}
