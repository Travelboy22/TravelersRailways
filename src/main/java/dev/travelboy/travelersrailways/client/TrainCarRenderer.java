package dev.travelboy.travelersrailways.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.travelboy.travelersrailways.TravelersRailways;
import dev.travelboy.travelersrailways.stock.CarPart;
import dev.travelboy.travelersrailways.stock.StockStyle;
import dev.travelboy.travelersrailways.stock.TrainCar;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.resources.ResourceLocation;
import dev.travelboy.travelersrailways.stock.StockVariant;
import dev.travelboy.travelersrailways.stock.StockVariants;
import net.minecraft.util.Mth;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.model.data.ModelData;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Draws one train car: a ready-made part from its JSON model, or a built car as its wooden underframe plus the blocks
 * on it. The wheels are drawn separately and turn with the distance the car has rolled; the locomotive's connecting
 * rods follow its driving wheels. Cars are turned to face along the track and tilted on slopes; a coupling is drawn
 * to the next vehicle.
 */
public class TrainCarRenderer extends EntityRenderer<TrainCar> {
    private static final Map<CarPart, ModelResourceLocation> MODELS = new EnumMap<>(CarPart.class);
    private static final ModelResourceLocation CHASSIS = model("frame_chassis");
    private static final ModelResourceLocation COUPLER = model("coupler_bar");
    private static final ModelResourceLocation WHEEL_LARGE = model("wheel_large");
    private static final ModelResourceLocation WHEEL_SMALL = model("wheel_small");
    /** The same wheels with only their flat layers, for cars more than the client config's wheel detail distance. */
    private static final ModelResourceLocation WHEEL_LARGE_FAR = model("wheel_large_far");
    private static final ModelResourceLocation WHEEL_SMALL_FAR = model("wheel_small_far");
    private static final ModelResourceLocation ROD = model("rod");
    private static final ModelResourceLocation CYLINDER = model("cylinder");
    private static final ModelResourceLocation FIRE_GLOW = model("fire_glow");
    private static final ModelResourceLocation BENCHES = model("coach_benches");
    /** Coach cushions of wool, by dye colour. */
    private static final ModelResourceLocation[] CUSHIONS = new ModelResourceLocation[16];
    /** Locomotive halves by copper stage, and coach bodies by panel wood (index 0: the standard look). */
    private static final ModelResourceLocation[] LOCO_FRONTS = new ModelResourceLocation[4], LOCO_CABS = new ModelResourceLocation[4];
    private static final ModelResourceLocation[] COACHES = new ModelResourceLocation[dev.travelboy.travelersrailways.block.SignWood.values().length + 1];

    /** A pair of wheels (one each side): centre along the car and above the rail, diameter, in pixels. */
    private record Wheel(ModelResourceLocation model, float x, float y, float d, float z) {}

    private static final float SIDE_Z = 1.0f;
    private static final Map<CarPart, List<Wheel>> WHEELS = new EnumMap<>(CarPart.class);

    static {
        for (CarPart p : CarPart.values()) if (p != CarPart.FRAME) MODELS.put(p, model(p.model));
        for (int i = 0; i < 4; i++) {
            String st = StockStyle.STAGES[i].isEmpty() ? "" : "_" + StockStyle.STAGES[i];
            LOCO_FRONTS[i] = model(CarPart.LOCO_FRONT.model + st);
            LOCO_CABS[i] = model(CarPart.LOCO_CAB.model + st);
        }
        COACHES[0] = model(CarPart.COACH.model);
        for (net.minecraft.world.item.DyeColor dye : net.minecraft.world.item.DyeColor.values()) CUSHIONS[dye.getId()] = model("coach_cushions_" + dye.getName());
        for (var w : dev.travelboy.travelersrailways.block.SignWood.values()) COACHES[w.ordinal() + 1] = model(CarPart.COACH.model + "_" + w.getSerializedName());
        // built cars: the wheels run just outside the frame, so the blocks on it never cut into them
        WHEELS.put(CarPart.FRAME, List.of(new Wheel(WHEEL_SMALL, 4, 3, 6, -1.0f), new Wheel(WHEEL_SMALL, 12, 3, 6, -1.0f)));
        WHEELS.put(CarPart.LOCO_FRONT, List.of(new Wheel(WHEEL_LARGE, 7.5f, 7, 14, 1.0f)));
        WHEELS.put(CarPart.LOCO_CAB, List.of(new Wheel(WHEEL_SMALL, 4, 4, 8, SIDE_Z), new Wheel(WHEEL_SMALL, 12, 4, 8, SIDE_Z)));
        List<Wheel> twoAxles = List.of(new Wheel(WHEEL_SMALL, 4, 3f, 6, SIDE_Z), new Wheel(WHEEL_SMALL, 12, 3f, 6, SIDE_Z));
        WHEELS.put(CarPart.TENDER, twoAxles);
        WHEELS.put(CarPart.WAGON, twoAxles);
        WHEELS.put(CarPart.COACH, twoAxles);
    }

    // locomotive valve gear, in pixels: crank radius, connecting rod length, and where the cylinder sits on its axis
    private static final float CRANK = 3f, ROD_LEN = 6.5f, CYL_FROM = 10.5f, CYL_TO = 15f;
    /** The cylinders point up and back from the driving axle (Rocket's were steeply inclined). */
    private static final float AXIS_ANGLE = (float) Math.toRadians(140);

    private static ModelResourceLocation model(String name) {
        return ModelResourceLocation.standalone(ResourceLocation.fromNamespaceAndPath(TravelersRailways.MODID, "train/" + name));
    }

    public static void registerModels(ModelEvent.RegisterAdditional event) {
        for (ModelResourceLocation m : MODELS.values()) event.register(m);
        for (ModelResourceLocation m : List.of(CHASSIS, COUPLER, WHEEL_LARGE, WHEEL_SMALL, WHEEL_LARGE_FAR, WHEEL_SMALL_FAR, ROD, CYLINDER, FIRE_GLOW, BENCHES)) event.register(m);
        for (ModelResourceLocation m : CUSHIONS) event.register(m);
        for (ModelResourceLocation m : LOCO_FRONTS) event.register(m);
        for (ModelResourceLocation m : LOCO_CABS) event.register(m);
        for (ModelResourceLocation m : COACHES) event.register(m);
        // the modpack's own vehicles (see StockVariant)
        for (StockVariant v : StockVariants.all()) for (ResourceLocation m : v.models) if (m != null) event.register(ModelResourceLocation.standalone(m));
    }

    public TrainCarRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
        shadowRadius = 0.5f;
    }

    @Override
    public void render(TrainCar car, float entityYaw, float partialTicks, PoseStack pose, MultiBufferSource buffers, int light) {
        pose.pushPose();
        float yaw = Mth.rotLerp(partialTicks, car.clientYawO, car.clientYaw);
        float pitch = Mth.lerp(partialTicks, car.clientPitchO, car.clientPitch);
        pose.mulPose(Axis.YP.rotationDegrees(-yaw));
        pose.mulPose(Axis.ZP.rotationDegrees(pitch));
        float hurt = car.getHurtTime() - partialTicks;
        float damage = Math.max(0, car.getDamage() - partialTicks);
        if (hurt > 0) pose.mulPose(Axis.XP.rotationDegrees(Mth.sin(hurt) * hurt * damage / 10.0F * car.getHurtDir()));

        float gap = car.gap();
        if (gap > 0) {
            pose.pushPose();
            float len = gap - 1 + 0.25f;
            pose.translate(-0.5 - (gap - 1) - 0.125, 0, -0.5);
            pose.scale(len, 1, 1);
            draw(COUPLER, pose, buffers, light);
            pose.popPose();
        }

        CarPart part = car.part();
        double rolled = Mth.lerp(partialTicks, car.wheelDistO, car.wheelDist);
        double dist2 = entityRenderDispatcher.distanceToSqr(car);
        double nearD = dev.travelboy.travelersrailways.config.RailClientConfig.WHEEL_DETAIL_DISTANCE.get();
        double farD = dev.travelboy.travelersrailways.config.RailClientConfig.WHEEL_HIDE_DISTANCE.get();
        boolean near = dist2 < nearD * nearD;
        // beyond FAR the wheels and rods are a few pixels: leave them out
        boolean far = dist2 > farD * farD;
        if (part == CarPart.FRAME) {
            // The underframe and wheels run along the track whichever way the car was built; only the blocks on top
            // keep the layout they were built in (turned by baseYaw). Drawing the wheels after that turn put them
            // sideways on cars built facing north or south.
            pose.pushPose();
            pose.translate(-0.5, 0, -0.5);
            if (!far) for (Wheel w : WHEELS.getOrDefault(part, List.of())) wheels(w, rolled, near, pose, buffers, light);
            draw(CHASSIS, pose, buffers, light);
            pose.popPose();
        }
        pose.mulPose(Axis.YP.rotationDegrees(car.baseYaw()));
        pose.translate(-0.5, 0, -0.5);
        if (part != CarPart.FRAME && !far) for (Wheel w : WHEELS.getOrDefault(part, List.of())) wheels(w, rolled, near, pose, buffers, light);
        if (part == CarPart.FRAME) {
            pose.translate(0, 1 / 16f + TrainCar.FRAME_RAISE, 0);
            // the car's blocks keep the layout they were built in: side blocks lie along the side it had then
            net.minecraft.core.Direction side = car.side();
            for (int slot = 0; slot < TrainCar.SLOTS; slot++) {
                BlockState state = car.block(slot);
                if (state.isAir()) continue;
                int lat = TrainCar.SLOT_LATERAL[slot];
                pose.pushPose();
                pose.translate(lat * side.getStepX(), TrainCar.SLOT_HEIGHT[slot] - 1, lat * side.getStepZ());
                block(state, pose, buffers, light);
                pose.popPose();
            }
        } else {
            int style = car.style();
            StockVariant variant = car.variant();
            ResourceLocation own = variant == null ? null : variant.model(variant.kind.parts.indexOf(part));
            if (own != null) {
                // a modpack's own body; the wheels, valve gear, fire and (unless it has its own) coach seats as usual
                draw(ModelResourceLocation.standalone(own), pose, buffers, light);
                if (part == CarPart.COACH && variant.benches) {
                    draw(BENCHES, pose, buffers, light);
                    int cushion = StockStyle.cushion(style);
                    if (cushion != StockStyle.NO_CUSHIONS)
                        draw(CUSHIONS[cushion >= 1 && cushion <= 16 ? cushion - 1 : net.minecraft.world.item.DyeColor.RED.getId()], pose, buffers, light);
                }
            } else switch (part) {
                case LOCO_FRONT -> draw(LOCO_FRONTS[StockStyle.copper(style)], pose, buffers, light);
                case LOCO_CAB -> draw(LOCO_CABS[StockStyle.copper(style)], pose, buffers, light);
                case COACH -> {
                    draw(COACHES[Math.min(COACHES.length - 1, StockStyle.wood(style))], pose, buffers, light);
                    draw(BENCHES, pose, buffers, light);
                    int cushion = StockStyle.cushion(style);
                    if (cushion != StockStyle.NO_CUSHIONS)
                        draw(CUSHIONS[cushion >= 1 && cushion <= 16 ? cushion - 1 : net.minecraft.world.item.DyeColor.RED.getId()], pose, buffers, light);
                }
                default -> draw(MODELS.get(part), pose, buffers, light);
            }
            if (part == CarPart.LOCO_FRONT && !far) valveGear(rolled, pose, buffers, light);
            if (part == CarPart.LOCO_CAB && car.lit()) draw(FIRE_GLOW, pose, buffers, LightTexture.FULL_BRIGHT);
        }
        pose.popPose();
        super.render(car, entityYaw, partialTicks, pose, buffers, light);
    }

    /** Wheel turn in radians for a wheel of diameter d pixels after rolling {@code rolled} blocks (forward = clockwise seen from +Z). */
    private static float turn(double rolled, float d) {
        return (float) -(rolled * 16.0 / (d / 2.0));
    }

    private static void wheels(Wheel w, double rolled, boolean near, PoseStack pose, MultiBufferSource buffers, int light) {
        float angle = turn(rolled, w.d);
        for (int side = 0; side < 2; side++) {
            float z = side == 0 ? w.z : 16 - w.z;
            pose.pushPose();
            pose.translate(w.x / 16f, w.y / 16f, z / 16f);
            // the far side's crank is a quarter turn ahead (only the driving wheels show their crank pin)
            pose.mulPose(Axis.ZP.rotation(angle + (side == 1 && w.model == WHEEL_LARGE ? Mth.HALF_PI : 0)));
            pose.scale(w.d / 16f, w.d / 16f, 1);
            pose.translate(-0.5, -0.5, -0.5);
            draw(near ? w.model : w.model == WHEEL_LARGE ? WHEEL_LARGE_FAR : WHEEL_SMALL_FAR, pose, buffers, light);
            pose.popPose();
        }
    }

    /**
     * Rocket-style drive: an inclined cylinder each side, its piston driving the front wheels through a connecting
     * rod. The two sides are a quarter turn apart, like a real locomotive's cranks.
     */
    private static void valveGear(double rolled, PoseStack pose, MultiBufferSource buffers, int light) {
        Wheel w = WHEELS.get(CarPart.LOCO_FRONT).get(0);
        float wheel = turn(rolled, w.d);
        float ax = Mth.cos(AXIS_ANGLE), ay = Mth.sin(AXIS_ANGLE);
        for (int side = 0; side < 2; side++) {
            float z = side == 0 ? -0.35f : 16.35f;
            float crank = wheel + (side == 0 ? 0 : Mth.HALF_PI);
            float px = w.x + CRANK * Mth.cos(crank), py = w.y + CRANK * Mth.sin(crank);
            // crosshead: on the cylinder axis, one rod length from the crank pin
            float along = (px - w.x) * ax + (py - w.y) * ay;
            float off = (px - w.x) * -ay + (py - w.y) * ax;
            float s = along + Mth.sqrt(Math.max(0, ROD_LEN * ROD_LEN - off * off));
            float cx = w.x + ax * s, cy = w.y + ay * s;
            bar(CYLINDER, w.x + ax * CYL_FROM, w.y + ay * CYL_FROM, w.x + ax * CYL_TO, w.y + ay * CYL_TO, z, 2.5f, pose, buffers, light);
            bar(ROD, cx, cy, w.x + ax * CYL_FROM, w.y + ay * CYL_FROM, z, 0.7f, pose, buffers, light);
            bar(ROD, px, py, cx, cy, z - (side == 0 ? 0.5f : -0.5f), 1f, pose, buffers, light);
        }
    }

    /** Draws a unit bar model stretched from (x1,y1) to (x2,y2) at depth z, all in pixels, with the given thickness. */
    private static void bar(ModelResourceLocation model, float x1, float y1, float x2, float y2, float z, float thick,
                            PoseStack pose, MultiBufferSource buffers, int light) {
        float dx = x2 - x1, dy = y2 - y1;
        float len = Mth.sqrt(dx * dx + dy * dy);
        if (len < 0.01f) return;
        pose.pushPose();
        pose.translate(x1 / 16f, y1 / 16f, z / 16f);
        pose.mulPose(Axis.ZP.rotation((float) Math.atan2(dy, dx)));
        pose.scale(len / 16f, thick / 16f, thick / 16f);
        pose.translate(0, -0.5, -0.5);
        draw(model, pose, buffers, light);
        pose.popPose();
    }

    private static void draw(ModelResourceLocation id, PoseStack pose, MultiBufferSource buffers, int light) {
        draw(id, pose, buffers, light, 0xFFFFFF);
    }

    /** Draws a model; faces with a tint index take {@code rgb}. */
    private static void draw(ModelResourceLocation id, PoseStack pose, MultiBufferSource buffers, int light, int rgb) {
        BakedModel model = Minecraft.getInstance().getModelManager().getModel(id);
        Minecraft.getInstance().getBlockRenderer().getModelRenderer().renderModel(pose.last(), buffers.getBuffer(Sheets.cutoutBlockSheet()),
            null, model, ((rgb >> 16) & 255) / 255f, ((rgb >> 8) & 255) / 255f, (rgb & 255) / 255f, light, OverlayTexture.NO_OVERLAY, ModelData.EMPTY, null);
    }

    private static void block(BlockState state, PoseStack pose, MultiBufferSource buffers, int light) {
        if (state.isAir()) return;
        Minecraft.getInstance().getBlockRenderer().renderSingleBlock(state, pose, buffers, light, OverlayTexture.NO_OVERLAY, ModelData.EMPTY, null);
    }

    @Override
    public ResourceLocation getTextureLocation(TrainCar car) {
        return InventoryMenu.BLOCK_ATLAS;
    }
}
