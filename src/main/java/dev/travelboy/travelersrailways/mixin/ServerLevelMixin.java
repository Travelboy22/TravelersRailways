package dev.travelboy.travelersrailways.mixin;

import dev.travelboy.travelersrailways.curve.CurveRiding;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.vehicle.AbstractMinecart;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Carts riding a curve piece are moved by Traveler's Railways instead of their own tick (which for other mods' carts
 * would run their rail logic). Same place NeoForge 1.21.1 lets the entity tick event cancel; Forge 1.20.1 has no
 * such event. Riders are still ticked as usual.
 */
@Mixin(ServerLevel.class)
public abstract class ServerLevelMixin {
    @Redirect(method = "tickNonPassenger", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;tick()V"))
    private void travelersrailways$curveRide(Entity entity) {
        if (entity instanceof AbstractMinecart cart && CurveRiding.tickOverride(cart)) return;
        entity.tick();
    }
}
