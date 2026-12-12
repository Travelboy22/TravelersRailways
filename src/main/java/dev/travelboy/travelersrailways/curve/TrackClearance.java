package dev.travelboy.travelersrailways.curve;

import dev.travelboy.travelersrailways.block.TrackAnchorBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.TriState;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;

/**
 * Curve pieces have no blocks in their middle, so nothing stops a player putting a block, or a plain rail, right
 * where a piece runs. This keeps the blocks a piece runs through clear: placing a block there is refused.
 */
public final class TrackClearance {
    private TrackClearance() {}

    /** True if a curve piece (whole or with sections broken out) runs through this block. */
    public static boolean trackThrough(Level level, BlockPos pos) {
        Vec3 at = Vec3.atCenterOf(pos);
        for (TrackAnchorBlockEntity be : CurveSections.anchorsNear(level, at, CurvePlacement.range())) {
            if (be.isRemoved()) continue;
            BlockPos owner = be.getBlockPos();
            for (Connection c : be.owned()) {
                if (!new AABB(owner).minmax(new AABB(c.other())).inflate(3).contains(at)) continue;
                CurveGeometry g = c.geometry(owner);
                double[] r = Curves.drawnRange(owner, c);
                for (double s = r[0] + 0.125; s < r[1]; s += 0.25) {
                    Vec3 p = g.pointAt(s);
                    if (BlockPos.containing(p.x, p.y + 0.05, p.z).equals(pos)) return true;
                }
            }
        }
        return false;
    }

    /** Right-clicking with a block that would go where a curve runs: the block isn't placed (the clicked block can still be used). */
    public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getItemStack().getItem() instanceof BlockItem)) return;
        Player player = event.getEntity();
        BlockPlaceContext ctx = new BlockPlaceContext(new UseOnContext(player, event.getHand(), event.getHitVec()));
        if (!trackThrough(event.getLevel(), ctx.getClickedPos())) return;
        event.setUseItem(TriState.FALSE);
        if (!event.getLevel().isClientSide) player.displayClientMessage(Component.translatable("travelersrailways.curve.in_the_way"), true);
    }

    /** Anything else that places a block for a player (a mod's tool, say): undone if a curve runs there. */
    public static void onPlace(BlockEvent.EntityPlaceEvent event) {
        if (!(event.getEntity() instanceof Player) || !(event.getLevel() instanceof Level level)) return;
        if (trackThrough(level, event.getPos())) event.setCanceled(true);
    }
}
