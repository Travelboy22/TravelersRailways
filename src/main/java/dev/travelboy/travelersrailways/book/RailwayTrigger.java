package dev.travelboy.travelersrailways.book;

import com.google.gson.JsonObject;
import dev.travelboy.travelersrailways.TravelersRailways;
import net.minecraft.advancements.critereon.AbstractCriterionTriggerInstance;
import net.minecraft.advancements.critereon.ContextAwarePredicate;
import net.minecraft.advancements.critereon.DeserializationContext;
import net.minecraft.advancements.critereon.SerializationContext;
import net.minecraft.advancements.critereon.SimpleCriterionTrigger;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;

/**
 * Advancement criterion {@code travelersrailways:railway} with an {@code event} name, fired when a player builds part
 * of a railway or watches it work. Used by the tutorials in The Railway Handbook. Events: station_built,
 * junction_built, signal_built, path_signal_built, presignal_built, schedule_applied, train_arrived, train_routed,
 * train_held, curve_built, slope_built.
 */
public class RailwayTrigger extends SimpleCriterionTrigger<RailwayTrigger.Instance> {
    public static final ResourceLocation ID = new ResourceLocation(TravelersRailways.MODID, "railway");
    public static final RailwayTrigger INSTANCE = new RailwayTrigger();
    /** How far from a station, junction or signal a player may be to see its event. */
    private static final double NEARBY = 48;

    public static class Instance extends AbstractCriterionTriggerInstance {
        private final String event;

        public Instance(ContextAwarePredicate player, String event) {
            super(ID, player);
            this.event = event;
        }

        @Override
        public JsonObject serializeToJson(SerializationContext ctx) {
            JsonObject json = super.serializeToJson(ctx);
            json.addProperty("event", event);
            return json;
        }
    }

    @Override
    public ResourceLocation getId() {
        return ID;
    }

    @Override
    protected Instance createInstance(JsonObject json, ContextAwarePredicate player, DeserializationContext ctx) {
        return new Instance(player, GsonHelper.getAsString(json, "event"));
    }

    public void trigger(ServerPlayer player, String event) {
        trigger(player, inst -> inst.event.equals(event));
    }

    /** Fires {@code event} for a player who caused it (ignored for fake or absent players). */
    public static void fire(Player player, String event) {
        if (player instanceof ServerPlayer sp && !(sp instanceof net.minecraftforge.common.util.FakePlayer)) INSTANCE.trigger(sp, event);
    }

    /** Fires {@code event} for every player near {@code pos}. */
    public static void fireNear(ServerLevel level, BlockPos pos, String event) {
        for (ServerPlayer p : level.getEntitiesOfClass(ServerPlayer.class, new AABB(pos).inflate(NEARBY))) fire(p, event);
    }
}
