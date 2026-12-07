package dev.travelboy.travelersrailways.book;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.advancements.critereon.ContextAwarePredicate;
import net.minecraft.advancements.critereon.EntityPredicate;
import net.minecraft.advancements.critereon.SimpleCriterionTrigger;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;

import java.util.Optional;

/**
 * Advancement criterion {@code travelersrailways:railway} with an {@code event} name, fired when a player builds part
 * of a railway or watches it work. Used by the tutorials in The Railway Handbook. Events: station_built,
 * junction_built, signal_built, path_signal_built, presignal_built, schedule_applied, train_arrived, train_routed,
 * train_held, curve_built, slope_built.
 */
public class RailwayTrigger extends SimpleCriterionTrigger<RailwayTrigger.Instance> {
    /** How far from a station, junction or signal a player may be to see its event. */
    private static final double NEARBY = 48;

    public record Instance(Optional<ContextAwarePredicate> player, String event) implements SimpleInstance {
        public static final Codec<Instance> CODEC = RecordCodecBuilder.create(i -> i.group(
            EntityPredicate.ADVANCEMENT_CODEC.optionalFieldOf("player").forGetter(Instance::player),
            Codec.STRING.fieldOf("event").forGetter(Instance::event)
        ).apply(i, Instance::new));
    }

    @Override
    public Codec<Instance> codec() {
        return Instance.CODEC;
    }

    public void trigger(ServerPlayer player, String event) {
        trigger(player, inst -> inst.event().equals(event));
    }

    /** Fires {@code event} for a player who caused it (ignored for fake or absent players). */
    public static void fire(Player player, String event) {
        if (player instanceof ServerPlayer sp && !(sp instanceof net.neoforged.neoforge.common.util.FakePlayer)) BookRegistry.RAILWAY_TRIGGER.get().trigger(sp, event);
    }

    /** Fires {@code event} for every player near {@code pos}. */
    public static void fireNear(ServerLevel level, BlockPos pos, String event) {
        for (ServerPlayer p : level.getEntitiesOfClass(ServerPlayer.class, new AABB(pos).inflate(NEARBY))) fire(p, event);
    }
}
