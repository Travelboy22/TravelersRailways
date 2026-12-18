package dev.travelboy.travelersrailways.rail;

import dev.travelboy.travelersrailways.block.JunctionRailBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.vehicle.AbstractMinecart;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.BaseRailBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.RailShape;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/** Pure helpers about vanilla rail shapes: where each shape connects and how to step from one rail to the next. */
public final class RailGeometry {
    private RailGeometry() {}

    /** One end of a rail shape: the horizontal side it leaves through, and whether that end is raised by one block. */
    public record Exit(Direction side, boolean up) {}

    public static Exit[] exits(RailShape shape) {
        return switch (shape) {
            case NORTH_SOUTH -> new Exit[]{new Exit(Direction.NORTH, false), new Exit(Direction.SOUTH, false)};
            case EAST_WEST -> new Exit[]{new Exit(Direction.EAST, false), new Exit(Direction.WEST, false)};
            case ASCENDING_EAST -> new Exit[]{new Exit(Direction.WEST, false), new Exit(Direction.EAST, true)};
            case ASCENDING_WEST -> new Exit[]{new Exit(Direction.EAST, false), new Exit(Direction.WEST, true)};
            case ASCENDING_NORTH -> new Exit[]{new Exit(Direction.SOUTH, false), new Exit(Direction.NORTH, true)};
            case ASCENDING_SOUTH -> new Exit[]{new Exit(Direction.NORTH, false), new Exit(Direction.SOUTH, true)};
            case SOUTH_EAST -> new Exit[]{new Exit(Direction.SOUTH, false), new Exit(Direction.EAST, false)};
            case SOUTH_WEST -> new Exit[]{new Exit(Direction.SOUTH, false), new Exit(Direction.WEST, false)};
            case NORTH_WEST -> new Exit[]{new Exit(Direction.NORTH, false), new Exit(Direction.WEST, false)};
            case NORTH_EAST -> new Exit[]{new Exit(Direction.NORTH, false), new Exit(Direction.EAST, false)};
        };
    }

    public static boolean hasSide(RailShape shape, Direction side) {
        for (Exit e : exits(shape)) if (e.side() == side) return true;
        return false;
    }

    /** The flat shape that joins two different horizontal sides (straight or curve). */
    @Nullable
    public static RailShape shapeBetween(Direction a, Direction b) {
        if (a == b || a.getAxis().isVertical() || b.getAxis().isVertical()) return null;
        if (a.getAxis() == b.getAxis()) return a.getAxis() == Direction.Axis.Z ? RailShape.NORTH_SOUTH : RailShape.EAST_WEST;
        boolean n = a == Direction.NORTH || b == Direction.NORTH;
        boolean e = a == Direction.EAST || b == Direction.EAST;
        if (n) return e ? RailShape.NORTH_EAST : RailShape.NORTH_WEST;
        return e ? RailShape.SOUTH_EAST : RailShape.SOUTH_WEST;
    }

    @Nullable
    public static Direction otherSide(RailShape shape, Direction entered) {
        Exit[] ex = exits(shape);
        if (ex[0].side() == entered) return ex[1].side();
        if (ex[1].side() == entered) return ex[0].side();
        return null;
    }

    public static boolean isRail(BlockState state) {
        return state.getBlock() instanceof BaseRailBlock;
    }

    /** Shape of the rail at pos as a cart without a schedule would see it (junctions report their current shape). */
    @Nullable
    public static RailShape shapeAt(BlockGetter level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof BaseRailBlock rail)) return null;
        return rail.getRailDirection(state, level, pos, null);
    }

    /** A rail position plus the side of that block the cart entered through. */
    public record Step(BlockPos pos, Direction enteredFrom) {}

    /**
     * Where a cart ends up after leaving the rail at {@code from} through {@code side} (raised if {@code up}).
     * Returns null if there is no rail there that connects back.
     */
    @Nullable
    public static Step next(BlockGetter level, BlockPos from, Direction side, boolean up) {
        BlockPos base = from.relative(side);
        if (up) base = base.above();
        Direction back = side.getOpposite();
        for (int i = 0; i < 2; i++) {
            BlockPos candidate = i == 0 ? base : base.below();
            BlockState state = level.getBlockState(candidate);
            if (!isRail(state)) continue;
            if (state.getBlock() instanceof JunctionRailBlock) {
                // Junctions are flat and connect on every side that has a rail.
                if (i == 0) return new Step(candidate, back);
                continue;
            }
            if (RailcraftSwitches.is(state)) {
                // a Railcraft switch track joins every side either of its settings uses, whichever it is set to now
                if (i == 0 && RailcraftSwitches.sides(level, candidate, state).contains(back)) return new Step(candidate, back);
                continue;
            }
            RailShape shape = ((BaseRailBlock) state.getBlock()).getRailDirection(state, level, candidate, null);
            for (Exit e : exits(shape)) {
                if (e.side() != back) continue;
                // Same level: the end facing us must be flat. One lower: its raised end must face us.
                if (e.up() == (i == 1)) return new Step(candidate, back);
            }
        }
        return null;
    }

    /** Sides of a junction (or any rail position) that lead to a connected rail. */
    public static List<Direction> connectedSides(BlockGetter level, BlockPos pos) {
        List<Direction> out = new ArrayList<>(4);
        for (Direction d : Direction.Plane.HORIZONTAL) {
            if (next(level, pos, d, false) != null) out.add(d);
        }
        return out;
    }

    /** Horizontal direction a cart is moving in, or null if it is (almost) standing still. */
    @Nullable
    public static Direction motionDirection(AbstractMinecart cart) {
        return motionDirection(cart.getDeltaMovement());
    }

    @Nullable
    public static Direction motionDirection(Vec3 v) {
        if (Math.abs(v.x) < 1.0E-4 && Math.abs(v.z) < 1.0E-4) return null;
        return Direction.getNearest(v.x, 0, v.z);
    }

    /** Rotate a flat or ascending shape by a number of clockwise quarter turns. */
    public static RailShape rotate(RailShape shape, int quarterTurns) {
        RailShape s = shape;
        for (int i = 0; i < ((quarterTurns % 4) + 4) % 4; i++) {
            s = switch (s) {
                case NORTH_SOUTH -> RailShape.EAST_WEST;
                case EAST_WEST -> RailShape.NORTH_SOUTH;
                case ASCENDING_EAST -> RailShape.ASCENDING_SOUTH;
                case ASCENDING_SOUTH -> RailShape.ASCENDING_WEST;
                case ASCENDING_WEST -> RailShape.ASCENDING_NORTH;
                case ASCENDING_NORTH -> RailShape.ASCENDING_EAST;
                case NORTH_EAST -> RailShape.SOUTH_EAST;
                case SOUTH_EAST -> RailShape.SOUTH_WEST;
                case SOUTH_WEST -> RailShape.NORTH_WEST;
                case NORTH_WEST -> RailShape.NORTH_EAST;
            };
        }
        return s;
    }
}
