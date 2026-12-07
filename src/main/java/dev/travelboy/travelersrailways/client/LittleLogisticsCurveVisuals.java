package dev.travelboy.travelersrailways.client;

import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.vehicle.AbstractMinecart;

import java.util.Map;
import java.util.WeakHashMap;

/**
 * Little Logistics works out its cars' facing on the client by itself: on vanilla rails from the rail shape, and
 * elsewhere it keeps a direction snapped to the compass, so on a curve piece the car would hold one heading and then
 * jump. Its renderer also tilts cars the opposite way to vanilla's for the same pitch. While one of its cars is off
 * a rail block (riding a curve piece), this sets the car's heading and tilt from how it actually moves each tick,
 * in Little Logistics' own angle convention, carrying on smoothly from the heading it had on the rails.
 */
public final class LittleLogisticsCurveVisuals {
    private LittleLogisticsCurveVisuals() {}

    private record Pose(float yaw, float pitch) {}

    private static final Map<Entity, Pose> LAST = new WeakHashMap<>();

    static boolean isLittleLogistics(Entity e) {
        return e.getClass().getName().startsWith("dev.murad.shipping.");
    }

    public static void onClientTick() {
        var level = Minecraft.getInstance().level;
        if (level == null) {
            LAST.clear();
            return;
        }
        for (Entity e : level.entitiesForRendering()) {
            if (!(e instanceof AbstractMinecart cart) || !isLittleLogistics(cart)) continue;
            if (cart.getPos(cart.getX(), cart.getY(), cart.getZ()) != null) {
                LAST.remove(cart); // on a rail block: Little Logistics draws it from the rail itself
                continue;
            }
            Pose prev = LAST.get(cart);
            float prevYaw = prev != null ? prev.yaw : cart.yRotO;
            float prevPitch = prev != null ? prev.pitch : cart.xRotO;
            double dx = cart.getX() - cart.xo, dy = cart.getY() - cart.yo, dz = cart.getZ() - cart.zo;
            double h = Math.sqrt(dx * dx + dz * dz);
            float yaw = prevYaw, pitch = prevPitch;
            if (h > 1.0E-3) {
                // Little Logistics' heading for a car moving along (dx, dz): atan2(-dz, -dx) + 90 degrees
                float moving = (float) (Math.atan2(-dz, -dx) * 180.0 / Math.PI) + 90f;
                boolean forwards = Math.abs(Mth.wrapDegrees(moving - prevYaw)) <= 90f;
                float target = forwards ? moving : moving + 180f;
                yaw = prevYaw + Mth.wrapDegrees(target - prevYaw);
                // its renderer tilts by -pitch where vanilla's tilts by +pitch: nose up when climbing forwards
                pitch = (float) (-Math.atan2(dy, h) * 180.0 / Math.PI) * (forwards ? 1 : -1);
            }
            cart.yRotO = prevYaw;
            cart.setYRot(yaw);
            cart.xRotO = prevPitch;
            cart.setXRot(pitch);
            LAST.put(cart, new Pose(yaw, pitch));
        }
    }
}
