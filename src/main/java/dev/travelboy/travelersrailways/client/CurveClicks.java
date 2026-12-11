package dev.travelboy.travelersrailways.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.travelboy.travelersrailways.block.TrackAnchorBlockEntity;
import dev.travelboy.travelersrailways.curve.Connection;
import dev.travelboy.travelersrailways.curve.CurveGeometry;
import dev.travelboy.travelersrailways.curve.CurvePlacement;
import dev.travelboy.travelersrailways.curve.CurveSections;
import dev.travelboy.travelersrailways.curve.Curves;
import dev.travelboy.travelersrailways.network.ModNetwork;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.RenderHighlightEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

/**
 * Clicks on curve pieces. Pieces have no blocks in their middle, so before the game handles a left or right click
 * this checks whether the crosshair is on a piece in front of whatever block it points at:
 * <ul>
 *   <li>left-click breaks the section there out of the piece; sneak and left-click breaks the whole piece;</li>
 *   <li>right-click with a rail on a broken-out section puts it back; sneak and right-click cuts the piece there,
 *       putting an end block in the gap that a new piece can be laid from.</li>
 * </ul>
 * Whatever a click would act on is outlined, the way the game outlines the block under the crosshair.
 */
public final class CurveClicks {
    private CurveClicks() {}

    /** Game time of the last section broken: holding the button breaks one section at a time, like blocks. */
    private static long lastBreak = -1000;
    private static final int BREAK_DELAY = 6;

    /** What the crosshair is on: a section (or a gap, {@code gap}), and whether a click acts on the whole piece. */
    private record Target(CurveSections.Hit hit, boolean gap, boolean wholePiece) {}

    @Nullable
    private static Target target() {
        Minecraft mc = Minecraft.getInstance();
        var player = mc.player;
        if (player == null || mc.level == null || player.isSpectator() || !player.mayBuild()) return null;
        var stack = player.getMainHandItem();
        if (CurvePlacement.isRailItem(stack) && CurvePlacement.selection(stack) != null) return null; // laying a curve: its own clicks
        Vec3 eye = player.getEyePosition(1f);
        Vec3 look = player.getViewVector(1f);
        double reach = player.blockInteractionRange();
        // the piece must be in front of the block or entity under the crosshair (it lies just above the ground)
        HitResult hr = mc.hitResult;
        if (hr != null && hr.getType() != HitResult.Type.MISS) reach = Math.min(reach, hr.getLocation().distanceTo(eye) + 0.2);
        CurveSections.Hit section = CurveSections.pick(mc.level, eye, look, reach, false);
        if (dev.travelboy.travelersrailways.api.RailTypes.byItem(stack) != null) {
            CurveSections.Hit gap = CurveSections.pick(mc.level, eye, look, reach, true);
            if (gap != null && (section == null || gap.distance() < section.distance())) return new Target(gap, true, false);
        }
        return section == null ? null : new Target(section, false, player.isShiftKeyDown());
    }

    public static void onInteractionKey(InputEvent.InteractionKeyMappingTriggered event) {
        Minecraft mc = Minecraft.getInstance();
        Target t = target();
        if (t == null || mc.level == null || mc.player == null) return;
        CurveSections.Hit hit = t.hit();
        int action;
        if (event.isAttack()) {
            if (t.gap()) return;
            long now = mc.level.getGameTime();
            if (now >= lastBreak && now - lastBreak < BREAK_DELAY) {
                // still held from the last section: don't start mining the block under the track either
                event.setSwingHand(false);
                event.setCanceled(true);
                return;
            }
            lastBreak = now;
            action = t.wholePiece() ? ModNetwork.CurveSection.BREAK_PIECE : ModNetwork.CurveSection.BREAK;
        } else if (event.isUseItem() && event.getHand() == net.minecraft.world.InteractionHand.MAIN_HAND && t.gap()) {
            action = mc.player.isShiftKeyDown() ? ModNetwork.CurveSection.CUT : ModNetwork.CurveSection.MEND;
        } else {
            return;
        }
        PacketDistributor.sendToServer(new ModNetwork.CurveSection(hit.owner(), hit.other(), hit.section(), action));
        event.setSwingHand(true);
        event.setCanceled(true);
    }

    // ------------------------------------------------------------------ outline

    @Nullable private static Target shown;

    /** Hides the block outline when the crosshair is on a curve section in front of that block. */
    public static void onHighlight(RenderHighlightEvent.Block event) {
        if (shown != null) event.setCanceled(true);
    }

    public static void onRenderLevel(RenderLevelStageEvent event) {
        if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_SKY) {
            shown = target(); // worked out once a frame, before the block outline is drawn
            return;
        }
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS || shown == null) return;
        Minecraft mc = Minecraft.getInstance();
        CurveSections.Hit hit = shown.hit();
        if (!(mc.level.getBlockEntity(hit.owner()) instanceof TrackAnchorBlockEntity be)) return;
        Connection c = be.connectionTo(hit.other());
        if (c == null || !c.ownedBy(hit.owner())) return;
        double[] r = shown.wholePiece() ? Curves.drawnRange(hit.owner(), c) : Curves.sectionRange(hit.owner(), c, hit.section());
        PoseStack pose = event.getPoseStack();
        Vec3 cam = event.getCamera().getPosition();
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        VertexConsumer vc = buffers.getBuffer(RenderType.lines());
        pose.pushPose();
        pose.translate(-cam.x, -cam.y, -cam.z);
        outline(vc, pose, c.geometry(hit.owner()), r[0], r[1]);
        pose.popPose();
        buffers.endBatch(RenderType.lines());
    }

    /** A box around the track from {@code s0} to {@code s1}, bent along the curve like the track itself. */
    private static void outline(VertexConsumer vc, PoseStack pose, CurveGeometry g, double s0, double s1) {
        final double half = 0.5, low = -0.01, high = 0.135, step = 0.125;
        Vec3[] prev = null;
        for (double s = s0; ; s = Math.min(s1, s + step)) {
            Vec3 p = g.pointAt(s), t = g.tangentAt(s);
            Vec3 right = new Vec3(-t.z, 0, t.x).normalize().scale(half);
            Vec3[] corners = {p.add(right).add(0, low, 0), p.subtract(right).add(0, low, 0), p.subtract(right).add(0, high, 0), p.add(right).add(0, high, 0)};
            if (prev == null || s >= s1) {
                for (int i = 0; i < 4; i++) line(vc, pose, corners[i], corners[(i + 1) % 4]); // the ends
            }
            if (prev != null) for (int i = 0; i < 4; i++) line(vc, pose, prev[i], corners[i]); // the sides
            prev = corners;
            if (s >= s1) break;
        }
    }

    private static void line(VertexConsumer vc, PoseStack pose, Vec3 a, Vec3 b) {
        Vec3 n = b.subtract(a).normalize();
        vc.addVertex(pose.last(), (float) a.x, (float) a.y, (float) a.z).setColor(0f, 0f, 0f, 0.4f).setNormal(pose.last(), (float) n.x, (float) n.y, (float) n.z);
        vc.addVertex(pose.last(), (float) b.x, (float) b.y, (float) b.z).setColor(0f, 0f, 0f, 0.4f).setNormal(pose.last(), (float) n.x, (float) n.y, (float) n.z);
    }
}
