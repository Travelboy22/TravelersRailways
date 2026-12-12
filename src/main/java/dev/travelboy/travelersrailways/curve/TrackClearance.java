package dev.travelboy.travelersrailways.curve;

import dev.travelboy.travelersrailways.block.TrackAnchorBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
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
 * sections are broken out the blocks are free again, and a rail put there joins the curve.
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
     * be used). A rail put down in a gap in a curve joins the curve instead: the track is rebuilt to run into it.
     */
    public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        ItemStack stack = event.getItemStack();
        if (!(stack.getItem() instanceof BlockItem item)) return;
        Player player = event.getEntity();
        Level level = event.getLevel();
        boolean rail = CurvePlacement.isRailItem(stack);
        // laying a curve, or starting one from a rail end, is the curve tools' business
        if (rail && (CurvePlacement.selection(stack) != null || CurvePlacement.startFrom(level, event.getPos(), player) != null)) return;
        BlockPlaceContext ctx = new BlockPlaceContext(new UseOnContext(player, event.getHand(), event.getHitVec()));
        BlockPos pos = ctx.getClickedPos();
        if (rail && ctx.canPlace()) {
            Curves.GapAt gap = Curves.gapAt(level, pos);
            if (gap != null && !trackThrough(level, pos, gap.owner(), gap.other())) {
                event.setCanceled(true);
                event.setCancellationResult(InteractionResult.sidedSuccess(level.isClientSide));
                if (level instanceof ServerLevel server && !Curves.railIntoGap(server, gap, pos, player, event.getHand())) {
                    // it can't join: if the spot is clear it's just a rail, as anywhere else
                    if (trackThrough(level, pos)) player.displayClientMessage(Component.translatable("travelersrailways.curve.in_the_way"), true);
                    else item.place(ctx);
                }
                return;
            }
        }
        if (!trackThrough(level, pos)) return;
        event.setUseItem(TriState.FALSE);
        if (!level.isClientSide) player.displayClientMessage(Component.translatable("travelersrailways.curve.in_the_way"), true);
    }

    /** Anything else that places a block for a player (a mod's tool, say): undone if a curve runs there. */
    public static void onPlace(BlockEvent.EntityPlaceEvent event) {
        if (!(event.getEntity() instanceof Player) || !(event.getLevel() instanceof Level level)) return;
        if (trackThrough(level, event.getPos())) event.setCanceled(true);
    }
}
