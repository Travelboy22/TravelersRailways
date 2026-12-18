package dev.travelboy.travelersrailways.rail;

import dev.travelboy.travelersrailways.block.JunctionRailBlock;
import dev.travelboy.travelersrailways.block.TrackAnchorBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * The places where track splits, as routing, signal sections and trains looking ahead see them: Junction Rails, curve
 * switches ({@link Switches}) and Railcraft switch tracks ({@link RailcraftSwitches}). Each has ways out labelled by
 * direction; a train arriving along one way may leave along certain others.
 */
public final class Nodes {
    private Nodes() {}

    public static boolean isNode(BlockGetter level, BlockPos pos) {
        BlockState s = level.getBlockState(pos);
        if (s.getBlock() instanceof JunctionRailBlock) return true;
        if (RailcraftSwitches.is(s)) return true;
        return level.getBlockEntity(pos) instanceof TrackAnchorBlockEntity && Switches.layout(level, pos) != null;
    }

    /** The ways a train arriving along {@code entered} may leave the node at {@code pos} by. */
    public static List<Direction> exits(BlockGetter level, BlockPos pos, Direction entered) {
        BlockState s = level.getBlockState(pos);
        if (RailcraftSwitches.is(s)) return RailcraftSwitches.exits(level, pos, s, entered);
        if (!(s.getBlock() instanceof JunctionRailBlock)) {
            Switches.Layout sw = Switches.layout(level, pos);
            if (sw != null) return sw.exits(entered);
        }
        List<Direction> out = new ArrayList<>(RailGeometry.connectedSides(level, pos));
        out.remove(entered);
        return out;
    }

    /** Every way out of the node (for flooding a signal section). */
    public static List<Direction> ways(BlockGetter level, BlockPos pos) {
        BlockState s = level.getBlockState(pos);
        if (RailcraftSwitches.is(s)) return RailcraftSwitches.sides(level, pos, s);
        if (!(s.getBlock() instanceof JunctionRailBlock)) {
            Switches.Layout sw = Switches.layout(level, pos);
            if (sw != null) return sw.labels();
        }
        return RailGeometry.connectedSides(level, pos);
    }

    /** Leaves the node along way {@code label}: where the train gets to (and any curve pieces on the way), or null. */
    @Nullable
    public static Switches.Leave leave(BlockGetter level, BlockPos pos, Direction label) {
        BlockState s = level.getBlockState(pos);
        if (!(s.getBlock() instanceof JunctionRailBlock) && !RailcraftSwitches.is(s)) {
            Switches.Layout sw = Switches.layout(level, pos);
            if (sw != null) return Switches.leave(level, sw, label);
        }
        RailGeometry.Step step = RailGeometry.next(level, pos, label, false);
        return step == null ? null : new Switches.Leave(step, List.of(), 0);
    }

    /** True if a cart (without a schedule) would turn here: a powered junction, or a powered switch. */
    public static boolean powered(net.minecraft.world.level.Level level, BlockPos pos) {
        BlockState s = level.getBlockState(pos);
        if (s.hasProperty(JunctionRailBlock.POWERED) && s.getBlock() instanceof JunctionRailBlock) return s.getValue(JunctionRailBlock.POWERED);
        return level.hasNeighborSignal(pos);
    }
}
