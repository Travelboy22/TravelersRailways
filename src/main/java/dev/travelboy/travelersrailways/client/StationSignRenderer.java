package dev.travelboy.travelersrailways.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.travelboy.travelersrailways.block.StationBlockEntity;
import dev.travelboy.travelersrailways.block.StationRailBlock;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;

/** Draws the station name on the outer face of the plaque standing at the rail's edge. */
public class StationSignRenderer implements BlockEntityRenderer<StationBlockEntity> {
    private static final float PLAQUE_WIDTH = 11f / 16f;
    private static final float PLAQUE_CENTER_Y = 8.5f / 16f;
    private final Font font;

    public StationSignRenderer(BlockEntityRendererProvider.Context ctx) {
        this.font = ctx.getFont();
    }

    @Override
    public void render(StationBlockEntity be, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        String name = be.getStationName();
        if (name.isEmpty()) return;
        BlockState state = be.getBlockState();
        if (!state.hasProperty(StationRailBlock.SIGN)) return;
        Direction side = state.getValue(StationRailBlock.SIGN);
        int width = font.width(name);
        float scale = Math.min(1f / 96f, PLAQUE_WIDTH / Math.max(1, width));

        // Only the outer face (the platform side): the plaque is one pixel thick, so text on the
        // inner face would show through mirrored.
        {
            pose.pushPose();
            pose.translate(0.5, PLAQUE_CENTER_Y, 0.5);
            // The plaque model is built on the north edge and rotated like the blockstate does.
            pose.mulPose(Axis.YP.rotationDegrees(180f - side.toYRot()));
            pose.translate(0, 0, -0.5 - 0.002);
            pose.mulPose(Axis.YP.rotationDegrees(180f));
            pose.scale(scale, -scale, scale);
            font.drawInBatch(name, -width / 2f, -font.lineHeight / 2f, 0xFFFFFFFF, false, pose.last().pose(), buffers,
                Font.DisplayMode.POLYGON_OFFSET, 0, light);
            pose.popPose();
        }
    }
}
