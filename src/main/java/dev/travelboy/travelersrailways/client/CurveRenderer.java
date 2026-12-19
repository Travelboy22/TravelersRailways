package dev.travelboy.travelersrailways.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.travelboy.travelersrailways.block.TrackAnchorBlockEntity;
import dev.travelboy.travelersrailways.curve.Connection;
import dev.travelboy.travelersrailways.curve.CurveGeometry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * Draws curve pieces as vanilla rail bent along the curve: a strip one block wide carrying the game's own rail
 * texture, the sleepers spaced by distance travelled so it matches straight vanilla rail.
 */
public class CurveRenderer implements BlockEntityRenderer<TrackAnchorBlockEntity> {
    private static final double STEP = 1.0 / 8.0;

    public CurveRenderer(BlockEntityRendererProvider.Context ctx) {
    }

    // ------------------------------------------------------------------ a junction sign on a switch's end block

    private static net.minecraft.client.resources.model.ModelResourceLocation model(String path) {
        return net.minecraft.client.resources.model.ModelResourceLocation.standalone(
            ResourceLocation.fromNamespaceAndPath(dev.travelboy.travelersrailways.TravelersRailways.MODID, "block/" + path));
    }

    private static final java.util.Map<String, String[]> FACES = java.util.Map.of(
        // the plate's route picture for each shape, as the junction rail's block states pick it for a sign on each edge
        // (north, east, south, west); the order of shapes: north_south, east_west, north_east, north_west, south_east, south_west
        "north", new String[] {"north_south", "east_west", "north_east", "north_west", "south_east", "south_west"},
        "east", new String[] {"east_west", "north_south", "north_west", "south_west", "north_east", "south_east"},
        "south", new String[] {"north_south", "east_west", "south_west", "south_east", "north_west", "north_east"},
        "west", new String[] {"east_west", "north_south", "south_east", "north_east", "south_west", "north_west"});

    private static int shapeIndex(net.minecraft.world.level.block.state.properties.RailShape s) {
        return switch (s) {
            case EAST_WEST -> 1;
            case NORTH_EAST -> 2;
            case NORTH_WEST -> 3;
            case SOUTH_EAST -> 4;
            case SOUTH_WEST -> 5;
            default -> 0;
        };
    }

    public static void registerModels(net.neoforged.neoforge.client.event.ModelEvent.RegisterAdditional event) {
        for (var wood : dev.travelboy.travelersrailways.block.SignWood.values()) event.register(model("junction_sign_" + wood.getSerializedName()));
        for (String f : FACES.get("north")) event.register(model("junction_face_" + f));
    }

    /** The Junction Sign standing on a switch's rail end block, its plate showing the way the switch is set. */
    private static void drawSign(TrackAnchorBlockEntity be, PoseStack pose, MultiBufferSource buffers, int light) {
        net.minecraft.core.Direction side = be.signSide();
        if (side == null) return;
        String name = side.getSerializedName();
        pose.pushPose();
        double[] beside = besideJoint(be, side);
        if (beside != null) {
            // a joint where a branch leaves a curve: the track runs through the block at any angle, so the post stands
            // just off it, on the side away from the branch, its plate facing across the track
            pose.translate(beside[0], 0, beside[1]);
            pose.mulPose(com.mojang.math.Axis.YP.rotation((float) beside[2]));
            pose.translate(-0.5, 0, -0.75 / 16);
        } else {
            pose.translate(0.5, 0, 0.5);
            pose.mulPose(com.mojang.math.Axis.YP.rotationDegrees(-side.get2DDataValue() * 90 + 180));
            pose.translate(-0.5, 0, -0.5);
        }
        var renderer = Minecraft.getInstance().getBlockRenderer().getModelRenderer();
        var models = Minecraft.getInstance().getModelManager();
        VertexConsumer vc = buffers.getBuffer(net.minecraft.client.renderer.Sheets.cutoutBlockSheet());
        for (var id : new net.minecraft.client.resources.model.ModelResourceLocation[] {model("junction_sign_" + be.signWood().getSerializedName()),
            model("junction_face_" + FACES.get(name)[shapeIndex(be.signRoute())])}) {
            renderer.renderModel(pose.last(), vc, null, models.getModel(id), 1f, 1f, 1f, light, OverlayTexture.NO_OVERLAY,
                net.neoforged.neoforge.client.model.data.ModelData.EMPTY, null);
        }
        pose.popPose();
    }

    /** How far from the middle of the track a sign's post stands at a joint (the rails are 0.4 out). */
    private static final double SIGN_OFFSET = 0.8;

    /**
     * For a sign on a joint block: where its post stands (x, z within the block) and the turn (radians) that faces
     * its plate out from the track, towards {@code side}; null for a rail end block, which uses the block's edge.
     */
    @org.jetbrains.annotations.Nullable
    private static double[] besideJoint(TrackAnchorBlockEntity be, net.minecraft.core.Direction side) {
        if (!(be.getBlockState().getBlock() instanceof dev.travelboy.travelersrailways.block.TrackJointBlock)) return null;
        BlockPos o = be.getBlockPos();
        for (Connection c : be.connections()) {
            CurveGeometry g = c.geometry(o);
            Vec3 p = g.pointAt(0), q = g.pointAt(Math.min(0.5, g.length));
            double tx = q.x - p.x, tz = q.z - p.z, len = Math.sqrt(tx * tx + tz * tz);
            if (len < 1.0E-4) continue;
            tx /= len; tz /= len;
            double nx = -tz, nz = tx; // square to the track; the one on the sign's side
            if (nx * side.getStepX() + nz * side.getStepZ() < 0) { nx = -nx; nz = -nz; }
            return new double[] {p.x - o.getX() + nx * SIGN_OFFSET, p.z - o.getZ() + nz * SIGN_OFFSET, Math.atan2(-nx, -nz)};
        }
        return null;
    }

    @Override
    public void render(TrackAnchorBlockEntity be, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        if (be.signSide() != null) drawSign(be, pose, buffers, light);
        List<Connection> owned = be.owned();
        var state = be.getBlockState();
        boolean customEnd = state.hasProperty(dev.travelboy.travelersrailways.block.TrackAnchorBlock.CUSTOM)
            && state.getValue(dev.travelboy.travelersrailways.block.TrackAnchorBlock.CUSTOM) && !state.getValue(dev.travelboy.travelersrailways.block.TrackAnchorBlock.DIAGONAL);
        if (owned.isEmpty() && !customEnd) return;
        List<CurveGeometry> geos = be.ownedGeometry();
        VertexConsumer vc = buffers.getBuffer(RenderType.entityCutoutNoCull(TextureAtlas.LOCATION_BLOCKS));
        BlockPos origin = be.getBlockPos();
        if (customEnd) drawEnd(be, state.getValue(dev.travelboy.travelersrailways.block.TrackAnchorBlock.SHAPE), sprite(be.baseType().texture), pose, vc);
        for (int i = 0; i < geos.size() && i < owned.size(); i++) {
            TextureAtlasSprite sprite = sprite(owned.get(i).type().texture);
            Connection c = owned.get(i);
            drawPiece(be, geos.get(i), c, origin, sprite, pose, vc, branchLift(be, c));
        }
    }

    /**
     * How far a piece is raised above the other track. Where the track splits, the branch runs over the straight way
     * (or the plain rails) for a few blocks before they part; drawn at the same height the two flicker, so the branch
     * lies a hair higher, as a turnout's rails sit on top of the line's.
     */
    private static final double BRANCH_LIFT = 0.008;

    private static double branchLift(TrackAnchorBlockEntity be, Connection c) {
        if (be.getLevel() == null) return 0;
        BlockPos self = be.getBlockPos();
        return isBranch(be.getLevel(), self, c.other()) || isBranch(be.getLevel(), c.other(), self) ? BRANCH_LIFT : 0;
    }

    /** Whether the piece from the switch at {@code at} to {@code far} is that switch's branch (not trunk or straight). */
    private static boolean isBranch(net.minecraft.world.level.BlockGetter level, BlockPos at, BlockPos far) {
        dev.travelboy.travelersrailways.rail.Switches.Layout l = dev.travelboy.travelersrailways.rail.Switches.layout(level, at);
        if (l == null) return false;
        net.minecraft.core.Direction label = l.labelTo(far);
        return label != null && label != l.trunk() && label != l.straight();
    }

    private static TextureAtlasSprite sprite(ResourceLocation texture) {
        return Minecraft.getInstance().getTextureAtlas(TextureAtlas.LOCATION_BLOCKS).apply(texture);
    }

    /** The end block itself, as a straight rail of its own kind (its block model is hidden). */
    private static void drawEnd(TrackAnchorBlockEntity be, net.minecraft.world.level.block.state.properties.RailShape shape, TextureAtlasSprite sprite,
                                PoseStack pose, VertexConsumer vc) {
        BlockPos o = be.getBlockPos();
        boolean ns = shape == net.minecraft.world.level.block.state.properties.RailShape.NORTH_SOUTH;
        Vec3 a = ns ? new Vec3(o.getX() + 0.5, o.getY() + CurveGeometry.RAIL_Y, o.getZ()) : new Vec3(o.getX(), o.getY() + CurveGeometry.RAIL_Y, o.getZ() + 0.5);
        Vec3 b = ns ? a.add(0, 0, 1) : a.add(1, 0, 0);
        CurveGeometry straight = new CurveGeometry(a, a.lerp(b, 1 / 3.0), a.lerp(b, 2 / 3.0), b);
        quad(be, straight, 0, 1, 0, 1, o, sprite, pose, vc, 0);
    }

    private static void drawPiece(TrackAnchorBlockEntity be, CurveGeometry g, Connection c, BlockPos origin,
                                  TextureAtlasSprite sprite, PoseStack pose, VertexConsumer vc, double lift) {
        // Skip the half block at a straight end: that end block draws its own vanilla rail there.
        // A diagonal joint draws nothing itself, so the piece runs right up to its centre.
        double[] range = dev.travelboy.travelersrailways.curve.Curves.drawnRange(origin, c);
        double start = range[0], end = range[1];
        if (end <= start) return;
        // broken-out sections are left undrawn
        int n = c.intact() ? 1 : dev.travelboy.travelersrailways.curve.Curves.segments(c, origin);
        double section = (end - start) / n;
        // The rail texture repeats every quarter block (a sleeper every 4 pixels). Stretch it a hair so the piece
        // holds a whole number of repeats: then the sleepers meet the end blocks' own rails at both ends.
        double k = Math.max(1, Math.round((end - start) * 4)) / 4.0 / (end - start);
        double s = start;
        while (s < end - 1.0E-6) {
            double v = (s - start) * k;
            double next = Math.min(end, Math.min(s + STEP, start + (Math.floor(v + 1.0E-9) + 1) / k));
            if (!c.intact()) {
                // never draw across a section boundary, so a gap ends cleanly
                int idx = (int) Math.floor((s - start) / section + 1.0E-9);
                next = Math.min(next, start + (idx + 1) * section);
                if (c.hasGap(Math.min(n - 1, idx))) {
                    s = next;
                    continue;
                }
            }
            double v0 = v - Math.floor(v + 1.0E-9);
            double v1 = v0 + (next - s) * k;
            quad(be, g, s, next, v0, v1, origin, sprite, pose, vc, lift);
            s = next;
        }
    }

    private static void quad(TrackAnchorBlockEntity be, CurveGeometry g, double s0, double s1, double v0, double v1, BlockPos origin,
                             TextureAtlasSprite sprite, PoseStack pose, VertexConsumer vc, double lift) {
        Vec3 c0 = g.pointAt(s0), c1 = g.pointAt(s1);
        Vec3 t0 = g.tangentAt(s0), t1 = g.tangentAt(s1);
        Vec3 r0 = side(t0), r1 = side(t1);
        int light = be.getLevel() == null ? 0xF000F0
            : LevelRenderer.getLightColor(be.getLevel(), BlockPos.containing(c0.x, c0.y + 0.2, c0.z));
        Vec3 l0 = c0.subtract(r0.scale(0.5)), q0 = c0.add(r0.scale(0.5));
        Vec3 l1 = c1.subtract(r1.scale(0.5)), q1 = c1.add(r1.scale(0.5));
        Vec3 n = r0.cross(t0).normalize();
        if (n.y < 0) n = n.scale(-1);
        // texture runs along v (as the vanilla rail model does from north to south), across u
        vertex(vc, pose, l0, origin, sprite.getU(0), sprite.getV((float) v0), light, n, lift);
        vertex(vc, pose, q0, origin, sprite.getU(1), sprite.getV((float) v0), light, n, lift);
        vertex(vc, pose, q1, origin, sprite.getU(1), sprite.getV((float) v1), light, n, lift);
        vertex(vc, pose, l1, origin, sprite.getU(0), sprite.getV((float) v1), light, n, lift);
    }

    /** Horizontal unit vector pointing to the right of the direction of travel. */
    private static Vec3 side(Vec3 tangent) {
        Vec3 r = new Vec3(-tangent.z, 0, tangent.x);
        double len = r.length();
        return len < 1.0E-6 ? new Vec3(1, 0, 0) : r.scale(1 / len);
    }

    private static void vertex(VertexConsumer vc, PoseStack pose, Vec3 p, BlockPos origin, float u, float v, int light, Vec3 n, double lift) {
        vc.addVertex(pose.last(), (float) (p.x - origin.getX()), (float) (p.y - origin.getY() + 0.001 + lift), (float) (p.z - origin.getZ()))
            .setColor(255, 255, 255, 255).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light)
            .setNormal(pose.last(), (float) n.x, (float) n.y, (float) n.z);
    }

    @Override
    public boolean shouldRenderOffScreen(TrackAnchorBlockEntity be) {
        return true;
    }

    @Override
    public int getViewDistance() {
        return 128;
    }

    @Override
    public AABB getRenderBoundingBox(TrackAnchorBlockEntity be) {
        AABB box = new AABB(be.getBlockPos());
        for (Connection c : be.owned()) box = box.minmax(new AABB(c.other())).inflate(2);
        return box;
    }
}
