package dev.travelboy.travelersrailways.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.travelboy.travelersrailways.board.StationBoardBlock;
import dev.travelboy.travelersrailways.board.StationBoardBlockEntity;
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

/**
 * Writes a Station Board's lines in chalk across the whole joined board (drawn by its top-left block), in the colours
 * and size of {@link BoardStyle}.
 */
public class StationBoardRenderer implements BlockEntityRenderer<StationBoardBlockEntity> {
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
        StationBoardBlock.Region region = StationBoardBlock.region(level, pos, facing);
        if (!region.master().equals(pos)) return;
        int w = region.width(), h = region.height();

        pose.pushPose();
        pose.translate(0.5, 0.5, 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(-facing.toYRot()));
        // now the front faces +z, right is +x, up is +y; the board's face is 1.6 pixels off the back
        float margin = 1.5f / 16;
        pose.translate(-0.5 + margin, 0.5 - margin, -0.5 + 1.62 / 16);
        BoardStyle style = BoardStyle.INSTANCE;
        float scale = (w == 1 ? 1 / 128f : 1 / 88f) * style.size; // smaller writing on a one-block-wide board
        pose.scale(scale, -scale, scale);
        int maxWidth = (int) ((w - 2 * margin) / scale);
        int maxRows = (int) ((h - 2 * margin) / scale / (font.lineHeight + 1));

        List<Object[]> rows = new ArrayList<>(); // {text, colour, size}
        long now = level.getGameTime();
        for (String raw : be.lines()) {
            String line = timers(raw, now);
            if (line.startsWith("#")) rows.add(new Object[]{line.substring(1), style.title, 1.4f});
            else if (line.startsWith(">")) rows.add(new Object[]{line.substring(1), style.heading, 1f});
            else if (line.startsWith("+")) rows.add(new Object[]{line.substring(1), style.coming, 1f});
            else if (line.startsWith("*")) rows.add(new Object[]{"  " + line.substring(1), style.stops, 0.85f});
            else rows.add(new Object[]{line, style.text, 1f});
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

    /** Puts the time left until each "@@t@@" (a game time) into the line: m:ss, or "due" once it has passed. */
    static String timers(String line, long now) {
        int i = line.indexOf("@@");
        if (i < 0) return line;
        StringBuilder out = new StringBuilder();
        int from = 0;
        while (i >= 0) {
            int j = line.indexOf("@@", i + 2);
            if (j < 0) break;
            out.append(line, from, i);
            long at;
            try {
                at = Long.parseLong(line.substring(i + 2, j));
            } catch (NumberFormatException e) {
                at = now;
            }
            long secs = (at - now + 19) / 20;
            if (secs <= 0) out.append(Component.translatable("travelersrailways.board.due").getString());
            else if (secs >= 3600) out.append(String.format("%d:%02d:%02d", secs / 3600, secs / 60 % 60, secs % 60));
            else out.append(String.format("%d:%02d", secs / 60, secs % 60));
            from = j + 2;
            i = line.indexOf("@@", from);
        }
        out.append(line.substring(from));
        return out.toString();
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
