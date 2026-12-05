package dev.travelboy.vanillarailways.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.travelboy.vanillarailways.board.StationBoardBlock;
import dev.travelboy.vanillarailways.board.StationBoardBlockEntity;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;

import java.util.ArrayList;
import java.util.List;

/** Writes a Station Board's lines in chalk across the whole joined board (drawn by its top-left block). */
public class StationBoardRenderer implements BlockEntityRenderer<StationBoardBlockEntity> {
    private static final int CHALK = 0xFFF2EEE4, TITLE = 0xFFF5D372, HEAD = 0xFFB9C4C8, COMING = 0xFF9FE28C;
    private final Font font;

    public StationBoardRenderer(BlockEntityRendererProvider.Context ctx) {
        this.font = ctx.getFont();
    }

    @Override
    public void render(StationBoardBlockEntity be, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        Level level = be.getLevel();
        if (level == null || be.lines().isEmpty()) return;
        BlockPos pos = be.getBlockPos();
        Direction facing = be.getBlockState().getValue(StationBoardBlock.FACING);
        if (!StationBoardBlock.master(level, pos, facing).equals(pos)) return;
        Direction right = StationBoardBlock.right(facing);
        int w = 1, h = 1;
        while (w < StationBoardBlock.MAX && StationBoardBlock.isBoard(level, pos.relative(right, w), facing)) w++;
        while (h < StationBoardBlock.MAX && StationBoardBlock.isBoard(level, pos.below(h), facing)) h++;

        pose.pushPose();
        pose.translate(0.5, 0.5, 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(-facing.toYRot()));
        // now the front faces +z, right is +x, up is +y; the board's face is 1.6 pixels off the back
        float margin = 1.5f / 16;
        pose.translate(-0.5 + margin, 0.5 - margin, -0.5 + 1.62 / 16);
        float scale = 1 / 64f;
        pose.scale(scale, -scale, scale);
        int maxWidth = (int) ((w - 2 * margin) / scale);
        int maxRows = (int) ((h - 2 * margin) / scale / (font.lineHeight + 1));

        List<Object[]> rows = new ArrayList<>(); // {text, colour, size}
        for (String line : be.lines()) {
            if (line.startsWith("#")) rows.add(new Object[]{line.substring(1), TITLE, 1.4f});
            else if (line.startsWith(">")) rows.add(new Object[]{line.substring(1), HEAD, 1f});
            else if (line.startsWith("+")) rows.add(new Object[]{line.substring(1), COMING, 1f});
            else rows.add(new Object[]{line, CHALK, 1f});
        }
        float y = 0;
        int used = 0;
        for (Object[] r : rows) {
            float size = (float) r[2];
            List<FormattedCharSequence> parts = font.split(Component.literal((String) r[0]), (int) (maxWidth / size));
            for (FormattedCharSequence part : parts) {
                if (used >= maxRows) break;
                pose.pushPose();
                pose.translate(0, y, 0);
                pose.scale(size, size, size);
                font.drawInBatch(part, 0, 0, (int) r[1], false, pose.last().pose(), buffers, Font.DisplayMode.POLYGON_OFFSET, 0, LightTexture.FULL_BRIGHT);
                pose.popPose();
                y += (font.lineHeight + 1) * size;
                used += size > 1 ? 2 : 1;
            }
            if (size > 1) y += 2;
        }
        pose.popPose();
    }

    @Override
    public boolean shouldRenderOffScreen(StationBoardBlockEntity be) {
        return true;
    }

    @Override
    public AABB getRenderBoundingBox(StationBoardBlockEntity be) {
        return new AABB(be.getBlockPos()).inflate(StationBoardBlock.MAX);
    }
}
