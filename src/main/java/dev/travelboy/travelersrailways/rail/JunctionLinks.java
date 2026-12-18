package dev.travelboy.travelersrailways.rail;

import dev.travelboy.travelersrailways.block.JunctionRailBlock;
import dev.travelboy.travelersrailways.block.SignalRailBlock;
import dev.travelboy.travelersrailways.block.StationRailBlock;
import dev.travelboy.travelersrailways.block.TrackAnchorBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseRailBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.level.block.state.properties.RailShape;

/**
 * A junction only counts a rail beside it as a way out if that rail points into it. Vanilla rails don't always do
 * that: a rail laid next to a junction keeps its own shape (the junction already looks "full" to vanilla), and a
 * branch rail laid before the junction may have curved off another way. Here every loose plain rail beside a junction
 * is turned to point into it: one with a free end turns that end towards the junction, one with no neighbours at all
 * lines up with it. Rails already part of another line (joined at both ends) are left as they are.
 */
public final class JunctionLinks {
    private JunctionLinks() {}

    public static void linkNeighbours(Level level, BlockPos junction) {
        if (level.isClientSide) return;
        for (Direction d : Direction.Plane.HORIZONTAL) link(level, junction, d);
    }

    private static void link(Level level, BlockPos junction, Direction d) {
        BlockPos n = junction.relative(d);
        BlockState s = level.getBlockState(n);
        if (!(s.getBlock() instanceof BaseRailBlock rail) || special(s)) return;
        RailShape shape = rail.getRailDirection(s, level, n, null);
        if (shape.isAscending()) return;
        Direction back = d.getOpposite();
        if (RailGeometry.hasSide(shape, back)) return; // already points into the junction
        Direction joined = null;
        int count = 0;
        for (RailGeometry.Exit e : RailGeometry.exits(shape)) {
            if (RailGeometry.next(level, n, e.side(), e.up()) != null) {
                count++;
                joined = e.side();
            }
        }
        if (count >= 2) return; // part of another line
        RailShape want = count == 1 ? RailGeometry.shapeBetween(joined, back) : RailGeometry.shapeBetween(d, back);
        if (want == null) return;
        @SuppressWarnings("unchecked")
        Property<RailShape> prop = (Property<RailShape>) rail.getShapeProperty();
        if (!prop.getPossibleValues().contains(want) || !rail.isValidRailShape(want)) return; // a straight-only rail can't turn
        level.setBlock(n, s.setValue(prop, want), Block.UPDATE_CLIENTS);
    }

    /** Rails of this mod (and train frames) keep their own shape. */
    private static boolean special(BlockState s) {
        Block b = s.getBlock();
        return b instanceof JunctionRailBlock || b instanceof SignalRailBlock || b instanceof StationRailBlock
            || b instanceof TrackAnchorBlock || b instanceof dev.travelboy.travelersrailways.stock.FramedRailBlock;
    }
}
