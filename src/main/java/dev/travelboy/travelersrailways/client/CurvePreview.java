package dev.travelboy.travelersrailways.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.travelboy.travelersrailways.curve.CurveGeometry;
import dev.travelboy.travelersrailways.curve.CurvePlacement;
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
            current = null;
            return;
        }
        current = CurvePlacement.plan(mc.level, player, start, CurvePlacement.pick(player, 1f));
        if (++ticks % 4 != 0) return;
        Component msg;
        if (current.problem() != null) msg = current.problem().copy().withStyle(ChatFormatting.RED);
        else msg = Component.translatable("travelersrailways.curve.preview",
            String.format(java.util.Locale.ROOT, "%.1f", current.geometry().length), current.cost()).withStyle(ChatFormatting.GREEN);
        player.displayClientMessage(msg, true);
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
        // the start block
        box(vc, pose, Vec3.atLowerCornerOf(plan.start().pos()), r, g, b);
        CurveGeometry geo = plan.geometry();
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
            box(vc, pose, Vec3.atLowerCornerOf(plan.target().pos()), r, g, b);
        }
        pose.popPose();
        buffers.endBatch(RenderType.lines());
    }

    private static void line(VertexConsumer vc, PoseStack pose, Vec3 a, Vec3 c, float r, float g, float b) {
        Vec3 n = c.subtract(a).normalize();
        vc.vertex(pose.last().pose(), (float) a.x, (float) a.y, (float) a.z).color(r, g, b, 1f).normal(pose.last().normal(), (float) n.x, (float) n.y, (float) n.z).endVertex();
        vc.vertex(pose.last().pose(), (float) c.x, (float) c.y, (float) c.z).color(r, g, b, 1f).normal(pose.last().normal(), (float) n.x, (float) n.y, (float) n.z).endVertex();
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
