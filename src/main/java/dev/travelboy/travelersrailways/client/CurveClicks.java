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
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.event.TickEvent;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.client.event.RenderHighlightEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Clicks on curve pieces. Pieces have no blocks in their middle, so before the game handles a left or right click
 * this checks whether the crosshair is on a piece in front of whatever block it points at:
 * <ul>
 *   <li>holding left-click breaks the section there out of the piece, cracking like a block as it goes (at once in
 *       creative); sneak and hold left-click to break the whole piece;</li>
 *   <li>right-click with a rail on a broken-out section puts it back;</li>
 *   <li>sneak and right-click the end of the track at a gap (or the gap itself) with rails in hand: the track gets
 *       a loose end there, and a new piece is started from it, as from the end of a line of plain rails.</li>
 * </ul>
 * Whatever a click would act on is outlined, the way the game outlines the block under the crosshair.
 */
public final class CurveClicks {
    private CurveClicks() {}

    /** Game time of the last section broken: the next one starts no sooner than this many ticks later, like blocks. */
    private static long lastBreak = -1000;
    private static final int BREAK_DELAY = 5;

    /**
     * What the crosshair is on: a section (or a gap, {@code gap}), whether a left-click acts on the whole piece, and
     * for a sneak and right-click with rails, the gap to split the track at ({@code split}, -1 if none) and whether
     * the new piece starts on the owner's side of it.
     */
    private record Target(CurveSections.Hit hit, boolean gap, boolean wholePiece, int split, boolean ownerSide, int startEnd) {
        Target(CurveSections.Hit hit, boolean gap, boolean wholePiece, int split, boolean ownerSide) {
            this(hit, gap, wholePiece, split, ownerSide, -1);
        }
    }

    @Nullable
    /**
     * What a click would do to a curve. {@code attack}: for a left-click, which always goes to the track still there
     * (never to a broken-out gap, which only a right-click with rails mends; else the click dug the ground under it).
     */
    private static Target target(boolean attack) {
        Minecraft mc = Minecraft.getInstance();
        var player = mc.player;
        if (player == null || mc.level == null || player.isSpectator() || !player.mayBuild()) return null;
        var stack = player.getMainHandItem();
        if (CurvePlacement.isRailItem(stack) && CurvePlacement.selection(stack) != null) return null; // laying a curve: its own clicks
        Vec3 eye = player.getEyePosition(1f);
        Vec3 look = player.getViewVector(1f);
        double reach = player.getBlockReach();
        // the piece must be in front of the block or entity under the crosshair (it lies just above the ground)
        HitResult hr = mc.hitResult;
        // aiming at a rail block (a curve's own end block, say): that rail, not the curve running on from it
        boolean onRail = hr instanceof net.minecraft.world.phys.BlockHitResult rb && rb.getType() == HitResult.Type.BLOCK
            && mc.level.getBlockState(rb.getBlockPos()).getBlock() instanceof net.minecraft.world.level.block.BaseRailBlock;
        if (hr != null && hr.getType() != HitResult.Type.MISS) reach = Math.min(reach, hr.getLocation().distanceTo(eye) + (onRail ? 0 : 0.2));
        // holding rails at the gap between two cut ends: that click joins them (and its preview shows it)
        if (CurvePreview.joinAt(mc.level, player) != null) return null;
        CurveSections.Hit section = CurveSections.pick(mc.level, eye, look, reach, false);
        boolean holdingRail = dev.travelboy.travelersrailways.api.RailTypes.byItem(stack) != null;
        // holding rails, the crosshair on the ground right beside or under the track (or on a cut end, which has no
        // rail block to see): that means the track, not a rail put down on the ground there
        boolean nearby = false;
        if (section == null && holdingRail && !onRail && hr instanceof net.minecraft.world.phys.BlockHitResult bh && bh.getType() == HitResult.Type.BLOCK) {
            section = CurveSections.nearest(mc.level, bh.getLocation(), 0.9, false);
            nearby = true;
        }
        // sneak-right-click with rails starts a branch (or carries on from a cut end); a sneak-left-click still breaks
        boolean splitting = !attack && player.isShiftKeyDown() && CurvePlacement.isRailItem(stack);
        if (holdingRail && !attack) {
            CurveSections.Hit gap = CurveSections.pick(mc.level, eye, look, reach, true);
            if (gap == null && nearby && hr != null) {
                CurveSections.Hit g2 = CurveSections.nearest(mc.level, hr.getLocation(), 0.9, true);
                if (g2 != null && (section == null || g2.offset() < section.offset())) gap = g2;
            }
            if (gap != null && gap.before(section)) {
                if (!splitting) return new Target(gap, true, false, -1, false);
                Connection c = connection(gap);
                if (c == null) return null;
                // the side of the gap the crosshair is on
                double[] r = Curves.sectionRange(gap.owner(), c, gap.section());
                CurveGeometry g = c.geometry(gap.owner());
                boolean ownerSide = gap.point().distanceToSqr(g.pointAt(r[0])) <= gap.point().distanceToSqr(g.pointAt(r[1]));
                return new Target(gap, true, false, gap.section(), ownerSide);
            }
        }
        if (section == null) return null;
        if (splitting) {
            Connection c = connection(section);
            if (c == null) return null;
            int sec = section.section(), n = Curves.segments(c, section.owner());
            // anywhere on a piece with a gap: carry on from the end of the track at the nearest gap, on this side of it
            if (!c.intact()) {
                int best = -1;
                for (int gap : c.gaps()) if (best < 0 || Math.abs(gap - sec) < Math.abs(best - sec)) best = gap;
                return new Target(section, false, false, best, sec < best);
            }
            // anywhere on a piece cut short at a gap: carry on from (or join up) its cut end, the nearer if both are
            boolean ownerFree = openEnd(section.owner(), c.freeMine()), otherFree = openEnd(section.other(), c.freeTheirs());
            if (ownerFree && (!otherFree || sec <= n - 1 - sec))
                return new Target(section, false, false, -1, true, ModNetwork.CurveSection.START_OWNER_END);
            if (otherFree)
                return new Target(section, false, false, -1, false, ModNetwork.CurveSection.START_OTHER_END);
            // an unbroken piece: a branch leaves it here (the piece is split where clicked, keeping its shape)
            return new Target(section, false, false, -1, false, ModNetwork.CurveSection.BRANCH);
        }
        // right-click with rails on the last bit of track before a loose end with no rail block of its own (a diagonal
        // end, or a cut end): carry on from that end, as from the end of a plain rail
        if (CurvePlacement.isRailItem(stack) && !attack) {
            Connection c = connection(section);
            if (c != null) {
                int sec = section.section(), n = Curves.segments(c, section.owner());
                if (sec == 0 && openEnd(section.owner(), c.freeMine()))
                    return new Target(section, false, false, -1, true, ModNetwork.CurveSection.START_OWNER_END);
                if (sec == n - 1 && openEnd(section.other(), c.freeTheirs()))
                    return new Target(section, false, false, -1, false, ModNetwork.CurveSection.START_OTHER_END);
            }
        }
        return new Target(section, false, player.isShiftKeyDown(), -1, false);
    }

    private static boolean onRailBlock(Minecraft mc) {
        return mc.hitResult instanceof net.minecraft.world.phys.BlockHitResult bh && bh.getType() == HitResult.Type.BLOCK
            && mc.level.getBlockState(bh.getBlockPos()).is(net.minecraft.tags.BlockTags.RAILS);
    }

    /** A loose end with no rail block of its own to click (a cut end, or a diagonal end): one to carry on from. */
    private static boolean openEnd(net.minecraft.core.BlockPos end, boolean cut) {
        return loose(end) && (cut || dev.travelboy.travelersrailways.block.TrackAnchorBlock.isJoint(Minecraft.getInstance().level.getBlockState(end)));
    }

    /** When a left-click last put away a join offer (game time). */
    private static long dismissedAt = Long.MIN_VALUE / 2;

    /** {@link Target#startEnd} for a click that only shows how to build on from a curve. */
    private static final int HINT = -2;

    private static boolean loose(net.minecraft.core.BlockPos end) {
        return Minecraft.getInstance().level.getBlockEntity(end) instanceof TrackAnchorBlockEntity be && be.connections().size() == 1;
    }

    @Nullable
    private static Connection connection(CurveSections.Hit hit) {
        Minecraft mc = Minecraft.getInstance();
        if (!(mc.level.getBlockEntity(hit.owner()) instanceof TrackAnchorBlockEntity be)) return null;
        Connection c = be.connectionTo(hit.other());
        return c != null && c.ownedBy(hit.owner()) ? c : null;
    }

    /** When a click last did something to a curve (game time): a held right-click doesn't then put a rail down. */
    private static long lastCurveAction = Long.MIN_VALUE / 2;

    public static void onInteractionKey(InputEvent.InteractionKeyMappingTriggered event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;
        if (event.isUseItem() && event.getHand() == net.minecraft.world.InteractionHand.MAIN_HAND && previewClick(mc, event)) return;
        if (event.isAttack() && breaking != null) {
            // still holding the button on the section being broken: the tick handler does the work (and swings the
            // arm; letting the game swing it would also spray bits of the block under the track)
            event.setSwingHand(false);
            event.setCanceled(true);
            return;
        }
        if (event.isAttack()) {
            long now = mc.level.getGameTime();
            if (CurvePreview.dismiss(mc.level, mc.player)) {
                // left-click puts away the offer to join two cut ends (and doesn't dig the ground under it)
                dismissedAt = now;
                event.setSwingHand(false);
                event.setCanceled(true);
                return;
            }
            if (now >= dismissedAt && now - dismissedAt < 10) { // the same click, still held
                event.setSwingHand(false);
                event.setCanceled(true);
                return;
            }
        }
        Target t = target(event.isAttack());
        if (t == null) return;
        CurveSections.Hit hit = t.hit();
        if (event.isAttack()) {
            if (t.gap()) return;
            event.setSwingHand(false);
            event.setCanceled(true);
            long now = mc.level.getGameTime();
            if (now >= lastBreak && now - lastBreak < BREAK_DELAY) return; // just broke one: don't start mining the block under the track either
            mc.player.swing(net.minecraft.world.InteractionHand.MAIN_HAND);
            if (mc.player.getAbilities().instabuild) {
                lastBreak = now;
                send(hit, hit.section(), t.wholePiece() ? ModNetwork.CurveSection.BREAK_PIECE : ModNetwork.CurveSection.BREAK);
            } else {
                breaking = new Breaking(hit.owner(), hit.other(), hit.section(), t.wholePiece());
                progress = 0;
                breakTicks = 0;
            }
            return;
        }
        if (!event.isUseItem() || event.getHand() != net.minecraft.world.InteractionHand.MAIN_HAND) return;
        if (!t.gap() && t.split() < 0 && t.startEnd() < 0 && dev.travelboy.travelersrailways.curve.CurveVehicles.isVehicleItem(mc.player.getMainHandItem())
            && !onRailBlock(mc)) { // a rail block (a curve's end block, say) takes the cart as any rail does
            // a cart or vehicle put down right here on the curve
            send(hit, hit.section(), ModNetwork.CurveSection.PLACE_VEHICLE);
            event.setSwingHand(true);
            event.setCanceled(true);
            return;
        }
        if (t.split() < 0 && !t.gap() && t.startEnd() < 0 && !mc.player.isShiftKeyDown()
            && dev.travelboy.travelersrailways.api.RailTypes.byItem(mc.player.getMainHandItem()) != null) {
            // right-click on the track with rails: a rail can't go there; say how to build on from it instead
            mc.player.displayClientMessage(net.minecraft.network.chat.Component.translatable("travelersrailways.curve.use_sneak"), true);
            event.setSwingHand(false);
            event.setCanceled(true);
            return;
        }
        if (t.startEnd() == HINT) {
            mc.player.displayClientMessage(net.minecraft.network.chat.Component.translatable("travelersrailways.curve.split_hint"), true);
            event.setSwingHand(false);
            event.setCanceled(true);
            return;
        } else if (t.startEnd() >= 0) {
            send(hit, hit.section(), t.startEnd());
        } else if (t.split() >= 0) {
            send(hit, t.split(), t.ownerSide() ? ModNetwork.CurveSection.SPLIT_OWNER_SIDE : ModNetwork.CurveSection.SPLIT_OTHER_SIDE);
        } else if (t.gap()) {
            send(hit, hit.section(), ModNetwork.CurveSection.MEND);
        } else {
            return;
        }
        event.setSwingHand(true);
        event.setCanceled(true);
    }

    private static void send(CurveSections.Hit hit, int section, int action) {
        lastCurveAction = Minecraft.getInstance().level.getGameTime();
        ModNetwork.CHANNEL.sendToServer(new ModNetwork.CurveSection(hit.owner(), hit.other(), section, action));
    }

    /**
     * A right-click holding rails while a curve preview shows (a curve being laid, or the offer to join two cut ends):
     * the click is the preview's, never a rail put down as a block wherever the crosshair happens to be. Also, for a
     * moment after any curve click, a held right-click repeating doesn't put rails down. True if the click was taken.
     */
    private static boolean previewClick(Minecraft mc, InputEvent.InteractionKeyMappingTriggered event) {
        var player = mc.player;
        var stack = player.getMainHandItem();
        if (dev.travelboy.travelersrailways.api.RailTypes.byItem(stack) == null) return false;
        long now = mc.level.getGameTime();
        CurvePlacement.Plan plan = CurvePreview.current();
        CurvePlacement.End start = CurvePlacement.selection(stack);
        if (plan == null) {
            if (now >= lastCurveAction && now - lastCurveAction < 8) {
                event.setSwingHand(false);
                event.setCanceled(true);
                return true;
            }
            return false;
        }
        // sneak-right-click at the sky cancels a curve being laid: that's the item's own click
        if (start != null && player.isShiftKeyDown() && CurvePlacement.pick(player, 1f) == null) return false;
        event.setCanceled(true);
        lastCurveAction = now;
        if (start != null) {
            event.setSwingHand(true);
            if (!CurvePlacement.settling(stack, mc.level)) ClientHooks.placePreviewedCurve();
        } else if (plan.target() != null && plan.problem() == null) {
            event.setSwingHand(true);
            ModNetwork.CHANNEL.sendToServer(new ModNetwork.CurveSection(plan.start().pos(), plan.target().pos(), 0, ModNetwork.CurveSection.JOIN));
        }
        return true;
    }

    // ------------------------------------------------------------------ breaking over time, like a block

    /** The section (or whole piece) being broken by holding left-click. */
    private record Breaking(BlockPos owner, BlockPos other, int section, boolean wholePiece) {}

    @Nullable private static Breaking breaking;
    private static float progress;
    private static int breakTicks;

    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END || breaking == null) return;
        Minecraft mc = Minecraft.getInstance();
        var player = mc.player;
        if (player == null || mc.level == null || mc.screen != null || !mc.options.keyAttack.isDown()) {
            breaking = null;
            return;
        }
        Target t = target(true);
        if (t == null || t.gap() || !t.hit().owner().equals(breaking.owner()) || !t.hit().other().equals(breaking.other())
            || t.wholePiece() != breaking.wholePiece() || (!t.wholePiece() && t.hit().section() != breaking.section())) {
            breaking = null; // looked away, or let go of sneak: start again
            return;
        }
        // as fast as a rail block breaks with what is in hand; a whole piece takes twice as long
        BlockState rail = Blocks.RAIL.defaultBlockState();
        float speed = rail.getDestroyProgress(player, mc.level, BlockPos.containing(t.hit().point()));
        if (breaking.wholePiece()) speed /= 2;
        progress += speed;
        player.swing(net.minecraft.world.InteractionHand.MAIN_HAND);
        Vec3 hitAt = t.hit().point();
        mc.level.addParticle(new net.minecraft.core.particles.BlockParticleOption(net.minecraft.core.particles.ParticleTypes.BLOCK, rail),
            hitAt.x, hitAt.y + 0.1, hitAt.z, 0, 0, 0);
        if (breakTicks++ % 4 == 0) {
            SoundType sound = rail.getSoundType();
            Vec3 p = hitAt;
            mc.level.playLocalSound(p.x, p.y, p.z, sound.getHitSound(), SoundSource.BLOCKS, (sound.getVolume() + 1) / 8f, sound.getPitch() * 0.5f, false);
        }
        if (progress >= 1) {
            send(t.hit(), breaking.section(), breaking.wholePiece() ? ModNetwork.CurveSection.BREAK_PIECE : ModNetwork.CurveSection.BREAK);
            lastBreak = mc.level.getGameTime();
            breaking = null;
        }
    }

    /** Draws the cracks on the section (or piece) being broken, the way the game cracks a block being mined. */
    private static void renderCracks(RenderLevelStageEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (breaking == null || mc.level == null) return;
        int stage = Math.min(9, (int) (progress * 10));
        if (stage < 0) return;
        var spans = spans(breaking.owner(), breaking.other(), breaking.section(), breaking.wholePiece());
        if (spans.isEmpty()) return;
        PoseStack pose = event.getPoseStack();
        Vec3 cam = event.getCamera().getPosition();
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().crumblingBufferSource();
        RenderType type = RenderType.crumbling(net.minecraft.client.resources.model.ModelBakery.BREAKING_LOCATIONS.get(stage));
        VertexConsumer vc = buffers.getBuffer(type);
        pose.pushPose();
        pose.translate(-cam.x, -cam.y, -cam.z);
        final double step = 0.125;
        for (Span span : spans) {
        CurveGeometry g = span.g();
        double[] r = {span.s0(), span.s1()};
        for (double s = r[0]; s < r[1] - 1.0E-6; s += step) {
            double s1 = Math.min(r[1], s + step);
            Vec3 c0 = g.pointAt(s), c1 = g.pointAt(s1);
            Vec3 t0 = g.tangentAt(s), t1 = g.tangentAt(s1);
            Vec3 r0 = new Vec3(-t0.z, 0, t0.x).normalize().scale(0.5), r1 = new Vec3(-t1.z, 0, t1.x).normalize().scale(0.5);
            float v0 = (float) ((s - r[0]) % 1.0), v1 = v0 + (float) (s1 - s);
            crackVertex(vc, pose, c0.subtract(r0), 0, v0);
            crackVertex(vc, pose, c0.add(r0), 1, v0);
            crackVertex(vc, pose, c1.add(r1), 1, v1);
            crackVertex(vc, pose, c1.subtract(r1), 0, v1);
        }
        }
        pose.popPose();
        buffers.endBatch(type);
    }

    private static void crackVertex(VertexConsumer vc, PoseStack pose, Vec3 p, float u, float v) {
        vc.vertex(pose.last().pose(), (float) p.x, (float) (p.y + 0.002), (float) p.z).color(255, 255, 255, 255).uv(u, v)
            .overlayCoords(net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY).uv2(0xF000F0).normal(pose.last().normal(), 0, 1, 0).endVertex();
    }

    // ------------------------------------------------------------------ outline

    /** A stretch of track to outline or crack. */
    private record Span(CurveGeometry g, double s0, double s1) {}

    /**
     * What a click aims at: one section, or (sneaking: {@code whole}) the whole curve with every curve attached to it
     * through a branch, cut end or diagonal end, as a sneak-left-click breaks.
     */
    private static List<Span> spans(BlockPos owner, BlockPos other, int section, boolean whole) {
        Minecraft mc = Minecraft.getInstance();
        List<Span> out = new java.util.ArrayList<>();
        if (!(mc.level.getBlockEntity(owner) instanceof TrackAnchorBlockEntity be)) return out;
        Connection c = be.connectionTo(other);
        if (c == null || !c.ownedBy(owner)) return out;
        if (!whole) {
            double[] r = Curves.sectionRange(owner, c, section);
            out.add(new Span(c.geometry(owner), r[0], r[1]));
            return out;
        }
        for (Curves.OwnedPiece piece : Curves.attached(mc.level, owner, other)) {
            double[] r = Curves.drawnRange(piece.owner(), piece.c());
            out.add(new Span(piece.c().geometry(piece.owner()), r[0], r[1]));
        }
        return out;
    }

    @Nullable private static Target shown;

    /** Hides the block outline when the crosshair is on a curve section in front of that block. */
    public static void onHighlight(RenderHighlightEvent.Block event) {
        // the curve section under the crosshair is outlined instead; while a curve or join is previewed, its own lines show
        if (shown != null || CurvePreview.current() != null) event.setCanceled(true);
    }

    public static void onRenderLevel(RenderLevelStageEvent event) {
        if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_SKY) {
            shown = target(false); // worked out once a frame, before the block outline is drawn
            return;
        }
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) return;
        renderCracks(event);
        if (shown == null) return;
        Minecraft mc = Minecraft.getInstance();
        CurveSections.Hit hit = shown.hit();
        var spans = spans(hit.owner(), hit.other(), hit.section(), shown.wholePiece());
        if (spans.isEmpty()) return;
        PoseStack pose = event.getPoseStack();
        Vec3 cam = event.getCamera().getPosition();
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        VertexConsumer vc = buffers.getBuffer(RenderType.lines());
        pose.pushPose();
        pose.translate(-cam.x, -cam.y, -cam.z);
        for (Span span : spans) outline(vc, pose, span.g(), span.s0(), span.s1());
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
        vc.vertex(pose.last().pose(), (float) a.x, (float) a.y, (float) a.z).color(0f, 0f, 0f, 0.4f).normal(pose.last().normal(), (float) n.x, (float) n.y, (float) n.z).endVertex();
        vc.vertex(pose.last().pose(), (float) b.x, (float) b.y, (float) b.z).color(0f, 0f, 0f, 0.4f).normal(pose.last().normal(), (float) n.x, (float) n.y, (float) n.z).endVertex();
    }
}
