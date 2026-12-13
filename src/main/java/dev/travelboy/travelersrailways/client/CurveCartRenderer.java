package dev.travelboy.travelersrailways.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import dev.travelboy.travelersrailways.block.TrackAnchorBlock;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MinecartRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.vehicle.AbstractMinecart;
import net.minecraft.world.level.block.BaseRailBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.Map;
import java.util.WeakHashMap;

/**
 * Vanilla's minecart renderer, with two changes so a cart never flips round on curves (seen on a furnace minecart,
 * whose furnace front shows which way it faces):
 * <ul>
 * <li>Over a rail block, vanilla turns the cart by the rail's shape, whichever way the cart goes or faces. A curve's
 * end block or joint is a rail block, but the cart there rides the curve: it is turned by its own heading instead.</li>
 * <li>A cart's drawn facing never jumps round: of the two ways along its track, it keeps the one nearer to how it was
 * last drawn (vanilla's rail shapes and a curve's riding can disagree by half a turn where they meet).</li>
 * <li>Between ticks the cart turns the short way round (the game's own blend could spin it a whole turn).</li>
 * </ul>
 */
public class CurveCartRenderer<T extends AbstractMinecart> extends MinecartRenderer<T> {
    private static final Map<AbstractMinecart, Float> LAST_YAW = new WeakHashMap<>();

    public CurveCartRenderer(EntityRendererProvider.Context ctx, ModelLayerLocation layer) {
        super(ctx, layer);
    }

    /** True if the cart is over a curve's end block or joint (the block vanilla would take its rail from). */
    private static boolean overCurveEnd(AbstractMinecart cart, double x, double y, double z) {
        int i = Mth.floor(x), k = Mth.floor(y), j = Mth.floor(z);
        BlockState below = cart.level().getBlockState(new BlockPos(i, k - 1, j));
        if (BaseRailBlock.isRail(below)) return below.getBlock() instanceof TrackAnchorBlock;
        return cart.level().getBlockState(new BlockPos(i, k, j)).getBlock() instanceof TrackAnchorBlock;
    }

    @Override
    public void render(T cart, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int light) {
        if (this.shouldShowName(cart)) this.renderNameTag(cart, cart.getDisplayName(), pose, buffers, light);
        pose.pushPose();
        long seed = (long) cart.getId() * 493286711L;
        seed = seed * seed * 4392167121L + seed * 98761L;
        float jx = (((float) (seed >> 16 & 7L) + 0.5F) / 8.0F - 0.5F) * 0.004F;
        float jy = (((float) (seed >> 20 & 7L) + 0.5F) / 8.0F - 0.5F) * 0.004F;
        float jz = (((float) (seed >> 24 & 7L) + 0.5F) / 8.0F - 0.5F) * 0.004F;
        pose.translate(jx, jy, jz);
        double x = Mth.lerp(partialTick, cart.xOld, cart.getX());
        double y = Mth.lerp(partialTick, cart.yOld, cart.getY());
        double z = Mth.lerp(partialTick, cart.zOld, cart.getZ());
        // the facing between ticks goes the short way round: the game passes a plain average of the last two, and
        // a cart's facing on the client wraps from 360 back to 0 degrees as it goes round (a whole spin in one frame)
        yaw = Mth.rotLerp(partialTick, cart.yRotO, cart.getYRot());
        float pitch = Mth.lerp(partialTick, cart.xRotO, cart.getXRot());
        Vec3 onRail = overCurveEnd(cart, x, y, z) ? null : cart.getPos(x, y, z);
        if (onRail != null) {
            Vec3 ahead = cart.getPosOffs(x, y, z, 0.3F), behind = cart.getPosOffs(x, y, z, -0.3F);
            if (ahead == null) ahead = onRail;
            if (behind == null) behind = onRail;
            pose.translate(onRail.x - x, (ahead.y + behind.y) / 2.0 - y, onRail.z - z);
            Vec3 along = behind.subtract(ahead);
            if (along.length() != 0.0) {
                along = along.normalize();
                yaw = (float) (Math.atan2(along.z, along.x) * 180.0 / Math.PI);
                pitch = (float) (Math.atan(along.y) * 73.0);
            }
        }
        // keep facing the way it was last drawn: turned half round, the tilt goes the other way too
        Float last = LAST_YAW.get(cart);
        if (last != null && Math.abs(Mth.wrapDegrees(yaw - last)) > 90f) {
            yaw += 180f;
            pitch = -pitch;
        }
        LAST_YAW.put(cart, Mth.wrapDegrees(yaw));

        pose.translate(0.0F, 0.375F, 0.0F);
        pose.mulPose(Axis.YP.rotationDegrees(180.0F - yaw));
        pose.mulPose(Axis.ZP.rotationDegrees(-pitch));
        float hurt = (float) cart.getHurtTime() - partialTick;
        float damage = Math.max(0.0F, cart.getDamage() - partialTick);
        if (hurt > 0.0F) pose.mulPose(Axis.XP.rotationDegrees(Mth.sin(hurt) * hurt * damage / 10.0F * (float) cart.getHurtDir()));
        BlockState shown = cart.getDisplayBlockState();
        if (shown.getRenderShape() != RenderShape.INVISIBLE) {
            pose.pushPose();
            pose.scale(0.75F, 0.75F, 0.75F);
            pose.translate(-0.5F, (float) (cart.getDisplayOffset() - 8) / 16.0F, 0.5F);
            pose.mulPose(Axis.YP.rotationDegrees(90.0F));
            this.renderMinecartContents(cart, partialTick, shown, pose, buffers, light);
            pose.popPose();
        }
        pose.scale(-1.0F, -1.0F, 1.0F);
        this.model.setupAnim(cart, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F);
        VertexConsumer vc = buffers.getBuffer(this.model.renderType(this.getTextureLocation(cart)));
        this.model.renderToBuffer(pose, vc, light, OverlayTexture.NO_OVERLAY, 1.0F, 1.0F, 1.0F, 1.0F);
        pose.popPose();
    }
}
