package dev.travelboy.travelersrailways.book;

import dev.travelboy.travelersrailways.TravelersRailways;
import net.minecraft.advancements.CriterionTrigger;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Registrations for The Railway Handbook (a Patchouli book): its recipe type and the tutorial criterion. */
public final class BookRegistry {
    private BookRegistry() {}

    /** The Patchouli book id. */
    public static final String BOOK_ID = "travelersrailways:railway_handbook";

    public static final DeferredRegister<RecipeSerializer<?>> SERIALIZERS = DeferredRegister.create(Registries.RECIPE_SERIALIZER, TravelersRailways.MODID);
    public static final DeferredRegister<CriterionTrigger<?>> TRIGGERS = DeferredRegister.create(Registries.TRIGGER_TYPE, TravelersRailways.MODID);

    public static final DeferredHolder<RecipeSerializer<?>, KeepCatalystRecipe.Serializer> KEEP_CATALYST_SERIALIZER =
        SERIALIZERS.register("crafting_shapeless_keep_catalyst", KeepCatalystRecipe.Serializer::new);
    public static final DeferredHolder<CriterionTrigger<?>, RailwayTrigger> RAILWAY_TRIGGER = TRIGGERS.register("railway", RailwayTrigger::new);

    public static void register(IEventBus modBus) {
        SERIALIZERS.register(modBus);
        TRIGGERS.register(modBus);
    }
}
