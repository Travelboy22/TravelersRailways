package dev.travelboy.travelersrailways.client;

import dev.travelboy.travelersrailways.curve.CurvePlacement;
import dev.travelboy.travelersrailways.curve.CurveSections;
import dev.travelboy.travelersrailways.network.ModNetwork;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Clicks on curve pieces. Pieces have no blocks in their middle, so before the game handles a left or right click
 * this checks whether the crosshair is on a piece in front of whatever block it points at. Left-click breaks the
 * section there out of the piece; right-click with a rail on a broken-out section puts it back.
 */
public final class CurveClicks {
    private CurveClicks() {}

    /** Game time of the last section broken: holding the button breaks one section at a time, like blocks. */
    private static long lastBreak = -1000;
    private static final int BREAK_DELAY = 6;

    public static void onInteractionKey(InputEvent.InteractionKeyMappingTriggered event) {
        Minecraft mc = Minecraft.getInstance();
        var player = mc.player;
        if (player == null || mc.level == null || player.isSpectator() || !player.mayBuild()) return;
        var stack = player.getMainHandItem();
        if (CurvePlacement.isRailItem(stack) && CurvePlacement.selection(stack) != null) return; // laying a curve: its own clicks
        Vec3 eye = player.getEyePosition(1f);
        Vec3 look = player.getViewVector(1f);
        double reach = player.blockInteractionRange();
        // the piece must be in front of the block or entity under the crosshair (it lies just above the ground)
        HitResult hr = mc.hitResult;
        if (hr != null && hr.getType() != HitResult.Type.MISS) reach = Math.min(reach, hr.getLocation().distanceTo(eye) + 0.2);
        if (event.isAttack()) {
            CurveSections.Hit hit = CurveSections.pick(mc.level, eye, look, reach, false);
            if (hit == null) return;
            long now = mc.level.getGameTime();
            if (now >= lastBreak && now - lastBreak < BREAK_DELAY) {
                // still held from the last section: don't start mining the block under the track either
                event.setSwingHand(false);
                event.setCanceled(true);
                return;
            }
            lastBreak = now;
            PacketDistributor.sendToServer(new ModNetwork.CurveSection(hit.owner(), hit.other(), hit.section(), false));
            event.setSwingHand(true);
            event.setCanceled(true);
        } else if (event.isUseItem() && event.getHand() == net.minecraft.world.InteractionHand.MAIN_HAND
            && dev.travelboy.travelersrailways.api.RailTypes.byItem(stack) != null) {
            CurveSections.Hit hit = CurveSections.pick(mc.level, eye, look, reach, true);
            if (hit == null) return;
            PacketDistributor.sendToServer(new ModNetwork.CurveSection(hit.owner(), hit.other(), hit.section(), true));
            event.setSwingHand(true);
            event.setCanceled(true);
        }
    }
}
