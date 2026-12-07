package dev.travelboy.travelersrailways.book;

import dev.travelboy.travelersrailways.TravelersRailways;
import net.minecraft.advancements.CriteriaTriggers;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/** Registrations for The Railway Handbook (a Patchouli book): its recipe type and the tutorial criterion. */
public final class BookRegistry {
    private BookRegistry() {}

    /** The Patchouli book id. */
    public static final String BOOK_ID = "travelersrailways:railway_handbook";

    public static final DeferredRegister<RecipeSerializer<?>> SERIALIZERS = DeferredRegister.create(ForgeRegistries.RECIPE_SERIALIZERS, TravelersRailways.MODID);

    public static final RegistryObject<KeepCatalystRecipe.Serializer> KEEP_CATALYST_SERIALIZER =
        SERIALIZERS.register("crafting_shapeless_keep_catalyst", KeepCatalystRecipe.Serializer::new);

    public static void register(IEventBus modBus) {
        SERIALIZERS.register(modBus);
        CriteriaTriggers.register(RailwayTrigger.INSTANCE);
    }
}
