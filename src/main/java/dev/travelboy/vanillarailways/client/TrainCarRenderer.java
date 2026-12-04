package dev.travelboy.vanillarailways.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.travelboy.vanillarailways.VanillaRailways;
import dev.travelboy.vanillarailways.stock.CarPart;
import dev.travelboy.vanillarailways.stock.TrainCar;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.model.data.ModelData;

import java.util.EnumMap;
import java.util.Map;

/**
 * Draws one train car: a ready-made part from its JSON model, or a built car as its frame plus the blocks on it.
 * Cars are turned to face along the track and tilted on slopes; a coupling bar is drawn to the next vehicle.
 */
public class TrainCarRenderer extends EntityRenderer<TrainCar> {
    private static final Map<CarPart, ModelResourceLocation> MODELS = new EnumMap<>(CarPart.class);
    private static final ModelResourceLocation CHASSIS = model("frame_chassis");
    private static final ModelResourceLocation COUPLER = model("coupler_bar");

    static {
        for (CarPart p : CarPart.values()) if (p != CarPart.FRAME) MODELS.put(p, model(p.model));
    }

    private static ModelResourceLocation model(String name) {
        return ModelResourceLocation.standalone(ResourceLocation.fromNamespaceAndPath(VanillaRailways.MODID, "train/" + name));
    }

    public static void registerModels(ModelEvent.RegisterAdditional event) {
        for (ModelResourceLocation m : MODELS.values()) event.register(m);
        event.register(CHASSIS);
        event.register(COUPLER);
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

        pose.mulPose(Axis.YP.rotationDegrees(car.baseYaw()));
        pose.translate(-0.5, 0, -0.5);
        CarPart part = car.part();
        if (part == CarPart.FRAME) {
            draw(CHASSIS, pose, buffers, light);
            pose.translate(0, 1 / 16f, 0);
            block(car.lower(), pose, buffers, light);
            pose.translate(0, 1, 0);
            block(car.upper(), pose, buffers, light);
        } else {
            draw(MODELS.get(part), pose, buffers, light);
        }
        pose.popPose();
        super.render(car, entityYaw, partialTicks, pose, buffers, light);
    }

    private static void draw(ModelResourceLocation id, PoseStack pose, MultiBufferSource buffers, int light) {
        BakedModel model = Minecraft.getInstance().getModelManager().getModel(id);
        Minecraft.getInstance().getBlockRenderer().getModelRenderer().renderModel(pose.last(), buffers.getBuffer(Sheets.cutoutBlockSheet()),
            null, model, 1f, 1f, 1f, light, OverlayTexture.NO_OVERLAY, ModelData.EMPTY, null);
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
