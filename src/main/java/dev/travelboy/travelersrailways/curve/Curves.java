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
        if (g.minRadius() < type.minRadius() * RADIUS_TOLERANCE - 1.0E-6) return Component.translatable("travelersrailways.curve.too_sharp", (int) Math.ceil(type.minRadius() - 1.0E-6));
        if (!canAnchor(level, a, da)) return Component.translatable("travelersrailways.curve.end_blocked", a.toShortString());
        if (!canAnchor(level, b, db)) return Component.translatable("travelersrailways.curve.end_blocked", b.toShortString());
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

    private static RailShape axisShape(EndDir dir) {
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

    /** An end block was broken: remove its pieces from the other ends, drop their rails, tidy up lone ends. */
    public static void anchorRemoved(ServerLevel level, BlockPos pos, TrackAnchorBlockEntity be) {
        for (Connection c : be.connections()) {
            CurveRiding.pieceRemoved(CurveRiding.PieceKey.of(pos, c.other()));
            CurveGeometry g = c.geometry(pos);
            if (!be.noDrops) {
                Vec3 mid = g.pointAt(g.length / 2);
                Block.popResource(level, BlockPos.containing(mid), new ItemStack(c.type().item(), cost(g, c.type())));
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
        if (drop) Block.popResource(level, BlockPos.containing(g.pointAt(g.length / 2)), new ItemStack(c.type().item(), cost(g, c.type())));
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
