package dev.travelboy.travelersrailways.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.travelboy.travelersrailways.curve.CurveGeometry;
import dev.travelboy.travelersrailways.curve.CurvePlacement;
import dev.travelboy.travelersrailways.curve.Curves;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.event.TickEvent;
import org.jetbrains.annotations.Nullable;

/** While a curve start is selected: draws the planned curve (green = can build, red = can't) and shows why. */
public final class CurvePreview {
    private CurvePreview() {}

    @Nullable private static CurvePlacement.Plan current;
    private static int ticks;

    @Nullable
    public static CurvePlacement.Plan current() {
        return current;
    }

    @Nullable
    private static CurvePlacement.End selection(LocalPlayer player) {
        ItemStack stack = player.getMainHandItem();
        if (!CurvePlacement.isRailItem(stack)) return null;
        return CurvePlacement.selection(stack);
    }

    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || mc.level == null) {
            current = null;
            return;
        }
        CurvePlacement.End start = selection(player);
        if (start == null) {
            Curves.Join raw = rawJoin(mc.level, player);
            if (raw == null || !raw.equals(dismissed)) dismissed = null; // looked away: the next one shows again
            current = joinAt(mc.level, player);
            if (current != null && ++ticks % 4 == 0)
                player.displayClientMessage(Component.translatable("travelersrailways.curve.preview_join", current.cost()).withStyle(ChatFormatting.GREEN), true);
            return;
        }
        current = CurvePlacement.plan(mc.level, player, start, CurvePlacement.pick(player, 1f));
        if (++ticks % 4 != 0) return;
        Component msg;
        if (current.problem() != null) msg = current.problem().copy().withStyle(ChatFormatting.RED);
        else if (current.target() != null && Curves.isCutEnd(mc.level, current.target()))
            msg = Component.translatable("travelersrailways.curve.preview_join", current.cost()).withStyle(ChatFormatting.GREEN);
        else msg = Component.translatable("travelersrailways.curve.preview",
            String.format(java.util.Locale.ROOT, "%.1f", current.geometry().length), current.cost()).withStyle(ChatFormatting.GREEN);
        player.displayClientMessage(msg, true);
    }

    /**
     * Holding rails (no curve started), aiming at the gap between two cut ends that can be joined: what the
     * right-click would build. Null otherwise.
     */
    @Nullable
    public static CurvePlacement.Plan joinAt(net.minecraft.world.level.Level level, net.minecraft.world.entity.player.Player player) {
        Curves.Join j = rawJoin(level, player);
        if (j == null || j.equals(dismissed)) return null;
        var type = dev.travelboy.travelersrailways.api.RailTypes.byItem(player.getMainHandItem());
        return new CurvePlacement.Plan(new CurvePlacement.End(j.a(), j.da()), new CurvePlacement.End(j.b(), j.db()),
            Curves.geometry(level, j.a(), j.da(), j.b(), j.db()), null, Curves.cost(level, j.a(), j.da(), j.b(), j.db(), type));
    }

    /** The join a left-click put away: not offered again until the player looks away from it. */
    @Nullable private static Curves.Join dismissed;

    /** The two cut ends the player is aiming between, holding rails with no curve started, or null. */
    @Nullable
    public static Curves.Join rawJoin(net.minecraft.world.level.Level level, net.minecraft.world.entity.player.Player player) {
        ItemStack stack = player.getMainHandItem();
        var type = dev.travelboy.travelersrailways.api.RailTypes.byItem(stack);
        if (type == null || !type.curves || player.isShiftKeyDown() || CurvePlacement.selection(stack) != null) return null;
        if (!(Minecraft.getInstance().hitResult instanceof net.minecraft.world.phys.BlockHitResult bh) || bh.getType() != net.minecraft.world.phys.HitResult.Type.BLOCK) return null;
        return Curves.joinNear(level, bh.getLocation(), type);
    }

    /**
     * Left-click: put away the join being offered (and the one that would be offered once a started curve is
     * cancelled). True if there was one showing, so the click does nothing else.
     */
    public static boolean dismiss(net.minecraft.world.level.Level level, net.minecraft.world.entity.player.Player player) {
        boolean showing = current != null && CurvePlacement.selection(player.getMainHandItem()) == null;
        // the join the crosshair is on, worked out as if no curve were started (left-click cancels that too)
        var type = dev.travelboy.travelersrailways.api.RailTypes.byItem(player.getMainHandItem());
        if (type != null && type.curves && Minecraft.getInstance().hitResult instanceof net.minecraft.world.phys.BlockHitResult bh
            && bh.getType() == net.minecraft.world.phys.HitResult.Type.BLOCK) {
            Curves.Join j = Curves.joinNear(level, bh.getLocation(), type);
            if (j != null) dismissed = j;
        }
        if (showing) {
            current = null;
            player.displayClientMessage(Component.empty(), true);
        }
        return showing;
    }

    /** Problems where the shape drawn would only confuse (it points the wrong way, or nowhere): just the ends are shown. */
    private static boolean shapeless(@Nullable Component problem) {
        if (problem == null || !(problem.getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents t)) return false;
        String k = t.getKey();
        return k.endsWith(".wrong_way") || k.endsWith(".same_block") || k.endsWith(".bad_target") || k.endsWith(".no_target");
    }

    public static void onRenderLevel(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) return;
        CurvePlacement.Plan plan = current;
        if (plan == null) return;
        Minecraft mc = Minecraft.getInstance();
        PoseStack pose = event.getPoseStack();
        Vec3 cam = event.getCamera().getPosition();
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        VertexConsumer vc = buffers.getBuffer(RenderType.lines());
        boolean ok = plan.problem() == null;
        float r = ok ? 0.35f : 1f, g = ok ? 1f : 0.3f, b = ok ? 0.45f : 0.3f;
        pose.pushPose();
        pose.translate(-cam.x, -cam.y, -cam.z);
        // the ends: a cut end is marked where it really is, not as a whole block
        end(vc, pose, mc.level, plan.start(), r, g, b);
        CurveGeometry geo = shapeless(plan.problem()) ? null : plan.geometry();
        if (geo != null && plan.target() != null) end(vc, pose, mc.level, plan.target(), r, g, b);
        if (geo != null) {
            for (int side = -1; side <= 1; side += 2) {
                Vec3 prev = null;
                for (double s = 0; s <= geo.length + 1.0E-6; s += 0.25) {
                    Vec3 c = geo.pointAt(s), t = geo.tangentAt(s);
                    Vec3 right = new Vec3(-t.z, 0, t.x).normalize().scale(0.5 * side);
                    Vec3 p = c.add(right).add(0, 0.05, 0);
                    if (prev != null) line(vc, pose, prev, p, r, g, b);
                    prev = p;
                }
            }
        } else if (plan.target() != null) {
            end(vc, pose, mc.level, plan.target(), r, g, b);
        }
        pose.popPose();
        buffers.endBatch(RenderType.lines());
    }

    private static void line(VertexConsumer vc, PoseStack pose, Vec3 a, Vec3 c, float r, float g, float b) {
        Vec3 n = c.subtract(a).normalize();
        vc.vertex(pose.last().pose(), (float) a.x, (float) a.y, (float) a.z).color(r, g, b, 1f).normal(pose.last().normal(), (float) n.x, (float) n.y, (float) n.z).endVertex();
        vc.vertex(pose.last().pose(), (float) c.x, (float) c.y, (float) c.z).color(r, g, b, 1f).normal(pose.last().normal(), (float) n.x, (float) n.y, (float) n.z).endVertex();
    }

    private static void end(VertexConsumer vc, PoseStack pose, net.minecraft.world.level.Level level, CurvePlacement.End e, float r, float g, float b) {
        var port = Curves.port(level, e.pos(), e.dir());
        // an end with a rail block of its own is that block; a diagonal end or a cut end has none, and is marked
        // across the track where it really is, turned the way the track goes
        boolean railBlock = !port.free() && !e.dir().diagonal() && !dev.travelboy.travelersrailways.block.TrackAnchorBlock.isJoint(level.getBlockState(e.pos()));
        if (railBlock) {
            box(vc, pose, Vec3.atLowerCornerOf(e.pos()), r, g, b);
            return;
        }
        // a short bar across the track at the exact end
        Vec3 p = port.point().add(0, 0.05, 0), side = new Vec3(-port.vec().z, 0, port.vec().x).normalize().scale(0.6), along = port.vec().normalize().scale(0.15);
        line(vc, pose, p.add(side), p.subtract(side), r, g, b);
        line(vc, pose, p.add(side).add(along), p.subtract(side).add(along), r, g, b);
    }

    private static void box(VertexConsumer vc, PoseStack pose, Vec3 o, float r, float g, float b) {
        double y = o.y + 0.08;
        Vec3 a = new Vec3(o.x, y, o.z), bb = new Vec3(o.x + 1, y, o.z), c = new Vec3(o.x + 1, y, o.z + 1), d = new Vec3(o.x, y, o.z + 1);
        line(vc, pose, a, bb, r, g, b);
        line(vc, pose, bb, c, r, g, b);
        line(vc, pose, c, d, r, g, b);
        line(vc, pose, d, a, r, g, b);
    }
}
