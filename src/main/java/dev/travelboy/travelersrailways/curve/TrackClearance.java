package dev.travelboy.travelersrailways.curve;

import dev.travelboy.travelersrailways.block.TrackAnchorBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.TriState;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import org.jetbrains.annotations.Nullable;

/**
 * Curve pieces have no blocks in their middle, so nothing stops a player putting a block, or a plain rail, right
 * where a piece runs. This keeps the blocks a piece runs through clear: placing a block there is refused. Where
 * sections are broken out the blocks are free again.
 */
public final class TrackClearance {
    private TrackClearance() {}

    /** True if the track of a curve piece runs through this block (broken-out sections leave their blocks free). */
    public static boolean trackThrough(Level level, BlockPos pos) {
        return trackThrough(level, pos, null, null);
    }

    /** As {@link #trackThrough(Level, BlockPos)}, leaving out the piece between {@code skipOwner} and {@code skipOther}. */
    public static boolean trackThrough(Level level, BlockPos pos, @Nullable BlockPos skipOwner, @Nullable BlockPos skipOther) {
        Vec3 at = Vec3.atCenterOf(pos);
        for (TrackAnchorBlockEntity be : CurveSections.anchorsNear(level, at, CurvePlacement.range())) {
            if (be.isRemoved()) continue;
            BlockPos owner = be.getBlockPos();
            for (Connection c : be.owned()) {
                if (owner.equals(skipOwner) && c.other().equals(skipOther)) continue;
                if (!new AABB(owner).minmax(new AABB(c.other())).inflate(3).contains(at)) continue;
                CurveGeometry g = c.geometry(owner);
                int n = Curves.segments(c, owner);
                for (int i = 0; i < n; i++) {
                    if (c.hasGap(i)) continue;
                    double[] r = Curves.sectionRange(owner, c, i);
                    for (double s = r[0] + 0.125; s < r[1]; s += 0.25) {
                        Vec3 p = g.pointAt(s);
                        if (BlockPos.containing(p.x, p.y + 0.05, p.z).equals(pos)) return true;
                    }
                }
            }
        }
        return false;
    }

    /**
     * Right-clicking with a block that would go where a curve runs: the block isn't placed (the clicked block can still
     * be used). Broken-out sections leave their blocks free.
     */
    public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        ItemStack stack = event.getItemStack();
        if (!(stack.getItem() instanceof BlockItem)) return;
        Player player = event.getEntity();
        Level level = event.getLevel();
        // laying a curve, or starting one from a rail end, is the curve tools' business
        if (CurvePlacement.isRailItem(stack) && (CurvePlacement.selection(stack) != null || CurvePlacement.startFrom(level, event.getPos(), player) != null)) return;
        // holding rails, right-clicking the gap between two cut-short ends: join them up again
        var railType = dev.travelboy.travelersrailways.api.RailTypes.byItem(stack);
        if (railType != null && railType.curves) {
            Curves.Join join = Curves.joinNear(level, event.getHitVec().getLocation(), railType);
            if (join != null) {
                event.setCanceled(true);
                event.setCancellationResult(net.minecraft.world.InteractionResult.sidedSuccess(level.isClientSide));
                if (level instanceof net.minecraft.server.level.ServerLevel server) Curves.join(server, join, player, railType);
                return;
            }
        }
        BlockPlaceContext ctx = new BlockPlaceContext(new UseOnContext(player, event.getHand(), event.getHitVec()));
        if (!trackThrough(level, ctx.getClickedPos())) return;
        if (railType != null && straightOnFromEnd(level, ctx.getClickedPos())) return; // the straight track out of a switch
        event.setUseItem(TriState.FALSE);
        if (!level.isClientSide) player.displayClientMessage(Component.translatable("travelersrailways.curve.in_the_way"), true);
    }

    /** Anything else that places a block for a player (a mod's tool, say): undone if a curve runs there. */
    public static void onPlace(BlockEvent.EntityPlaceEvent event) {
        if (!(event.getEntity() instanceof Player) || !(event.getLevel() instanceof Level level)) return;
        if (event.getPlacedBlock().getBlock() instanceof net.minecraft.world.level.block.BaseRailBlock && straightOnFromEnd(level, event.getPos())) return;
        if (trackThrough(level, event.getPos())) event.setCanceled(true);
    }

    /** How far from a curve's end block plain rails may be laid straight on through the curve's first blocks. */
    private static final int SWITCH_REACH = 6;

    /**
     * True if a plain rail at {@code pos} would carry straight on from a curve's rail end block, in a row of rails
     * along that block's track: the straight track out of a switch, where a curve leaves a line of rails and runs
     * over its first few blocks (as the rails of a real turnout lie side by side).
     */
    public static boolean straightOnFromEnd(Level level, BlockPos pos) {
        for (net.minecraft.core.Direction d : net.minecraft.core.Direction.Plane.HORIZONTAL) {
            for (int i = 1; i <= SWITCH_REACH; i++) {
                BlockPos p = pos.relative(d, i);
                net.minecraft.world.level.block.state.BlockState s = level.getBlockState(p);
                if (s.getBlock() instanceof dev.travelboy.travelersrailways.block.TrackAnchorBlock && !s.getValue(dev.travelboy.travelersrailways.block.TrackAnchorBlock.DIAGONAL)) {
                    var shape = s.getValue(dev.travelboy.travelersrailways.block.TrackAnchorBlock.SHAPE);
                    boolean inLine = d.getAxis() == net.minecraft.core.Direction.Axis.X
                        ? shape == net.minecraft.world.level.block.state.properties.RailShape.EAST_WEST
                        : shape == net.minecraft.world.level.block.state.properties.RailShape.NORTH_SOUTH;
                    if (!inLine || !(level.getBlockEntity(p) instanceof TrackAnchorBlockEntity be)) break;
                    // a curve leaves the end block this way (towards pos)
                    EndDir towards = EndDir.of(d.getOpposite());
                    for (Connection c : be.connections()) if (c.mine() == towards) return true;
                    break;
                }
                if (!(s.getBlock() instanceof net.minecraft.world.level.block.BaseRailBlock)) break; // the row of rails stops
            }
        }
        return false;
    }
}
