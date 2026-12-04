package dev.travelboy.vanillarailways.book;

import dev.travelboy.vanillarailways.VanillaRailways;
import net.minecraft.advancements.CriterionTrigger;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Registrations for The Railway Handbook (its item is in ModItems). */
public final class BookRegistry {
    private BookRegistry() {}

    public static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, VanillaRailways.MODID);
    public static final DeferredRegister<RecipeSerializer<?>> SERIALIZERS = DeferredRegister.create(Registries.RECIPE_SERIALIZER, VanillaRailways.MODID);
    public static final DeferredRegister<CriterionTrigger<?>> TRIGGERS = DeferredRegister.create(Registries.TRIGGER_TYPE, VanillaRailways.MODID);

    public static final DeferredHolder<MenuType<?>, MenuType<HandbookMenu>> HANDBOOK_MENU = MENUS.register("railway_handbook",
        () -> IMenuTypeExtension.create(HandbookMenu::new));
    public static final DeferredHolder<RecipeSerializer<?>, KeepCatalystRecipe.Serializer> KEEP_CATALYST_SERIALIZER =
        SERIALIZERS.register("crafting_shapeless_keep_catalyst", KeepCatalystRecipe.Serializer::new);
    public static final DeferredHolder<CriterionTrigger<?>, RailwayTrigger> RAILWAY_TRIGGER = TRIGGERS.register("railway", RailwayTrigger::new);

    public static void register(IEventBus modBus) {
        MENUS.register(modBus);
        SERIALIZERS.register(modBus);
        TRIGGERS.register(modBus);
        new HandbookMod(modBus);
    }
}
