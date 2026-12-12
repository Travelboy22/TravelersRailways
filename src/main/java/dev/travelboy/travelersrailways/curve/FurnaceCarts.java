package dev.travelboy.travelersrailways.curve;

import net.minecraft.world.entity.vehicle.MinecartFurnace;
import net.minecraft.world.phys.Vec3;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;

/**
 * A furnace minecart on a curve: the curve moves it, so its own engine (fuel burning down, pushing the way it was
 * started) is run here instead, as vanilla runs it on rails. Its fuel and fuel flag are private: found by type, which
 * works under any mappings (it has one int field and one boolean setter of its own).
 */
final class FurnaceCarts {
    private FurnaceCarts() {}

    /** Vanilla's top speed for a furnace minecart, and how its engine settles towards it. */
    private static final double TOP_SPEED = 0.2, KEEP = 0.8;

    private static Field fuel;
    private static Method setHasFuel;
    private static boolean looked;

    private static void find() {
        if (looked) return;
        looked = true;
        for (Field f : MinecartFurnace.class.getDeclaredFields()) {
            if (f.getType() == int.class && !Modifier.isStatic(f.getModifiers())) { f.setAccessible(true); fuel = f; }
        }
        for (Method m : MinecartFurnace.class.getDeclaredMethods()) {
            if (m.getParameterCount() == 1 && m.getParameterTypes()[0] == boolean.class && m.getReturnType() == void.class) { m.setAccessible(true); setHasFuel = m; }
        }
    }

    /**
     * Burns a tick's fuel and drives the cart along the track the way it was started (towards where the player who
     * fed it coal was facing it from). Returns the new speed along the track.
     */
    static double drive(MinecartFurnace cart, Vec3 tangent, double speed) {
        find();
        int left = 0;
        try {
            if (fuel != null) {
                left = fuel.getInt(cart);
                if (left > 0) fuel.setInt(cart, --left);
            }
            if (setHasFuel != null) setHasFuel.invoke(cart, left > 0);
        } catch (ReflectiveOperationException e) {
            left = 0;
        }
        if (left <= 0) {
            cart.xPush = 0;
            cart.zPush = 0;
            return speed * 0.98;
        }
        Vec3 push = new Vec3(cart.xPush, 0, cart.zPush);
        Vec3 flat = new Vec3(tangent.x, 0, tangent.z);
        if (push.lengthSqr() < 1.0E-7 || flat.lengthSqr() < 1.0E-7) return speed * 0.98;
        double way = Math.signum(push.dot(flat));
        double s = speed * KEEP + way * TOP_SPEED;
        s = Math.max(-TOP_SPEED, Math.min(TOP_SPEED, s));
        // the engine keeps pushing the way the cart now goes, round the curve
        Vec3 travel = flat.normalize().scale(Math.signum(s == 0 ? way : s));
        cart.xPush = travel.x;
        cart.zPush = travel.z;
        return s;
    }
}
