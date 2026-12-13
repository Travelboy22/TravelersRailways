package dev.travelboy.travelersrailways.compat.kubejs;

import dev.latvian.mods.kubejs.event.EventGroupRegistry;
import dev.latvian.mods.kubejs.plugin.KubeJSPlugin;
import dev.latvian.mods.kubejs.script.BindingRegistry;
import dev.travelboy.travelersrailways.api.RailEvents;
import dev.travelboy.travelersrailways.api.RailSettings;
import dev.travelboy.travelersrailways.api.TravelersRailwaysAPI;

/**
 * KubeJS integration (loaded by KubeJS through kubejs.plugins.txt, only when KubeJS is installed).
 * <ul>
 *   <li>Binding {@code TravelersRailways}: schedules, stations, settings (see TravelersRailwaysAPI).</li>
 *   <li>Block type {@code travelersrailways:rail} for startup scripts: new kinds of rail (see RailBlockBuilder).</li>
 *   <li>Item type {@code travelersrailways:rolling_stock} for startup scripts: the modpack's own locomotives, tenders,
 *       wagons and coaches (see StockItemBuilder).</li>
 *   <li>Server events in {@code TravelersRailwaysEvents}: trainArrived, trainDeparted, junctionRoute and
 *       customCondition (targeted by the condition id).</li>
 * </ul>
 */
public class TravelersRailwaysKubeJSPlugin implements KubeJSPlugin {
    private static boolean listenerRegistered;

    @Override
    public void init() {
        if (!listenerRegistered) {
            listenerRegistered = true;
            RailEvents.register(new KubeJSRailListener());
        }
    }

    @Override
    public void registerBuilderTypes(dev.latvian.mods.kubejs.registry.BuilderTypeRegistry registry) {
        registry.of(net.minecraft.core.registries.Registries.BLOCK, reg -> reg.add(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("travelersrailways", "rail"), RailBlockBuilder.class, RailBlockBuilder::new));
        registry.of(net.minecraft.core.registries.Registries.ITEM, reg -> reg.add(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("travelersrailways", "rolling_stock"), StockItemBuilder.class, StockItemBuilder::new));
    }

    /**
     * Recipe schemas, so scripts can write {@code event.recipes.travelersrailways.<type>(...)}:
     * crafting_wood_sign(result, ingredients) is shapeless and takes the wood from its ingredients;
     * crafting_shapeless_keep_catalyst(book, ingredients, catalyst) makes a Patchouli book and leaves the catalyst;
     * crafting_special_sign_rewood() and crafting_special_stock_restyle() take no arguments (they are always on).
     */
    @Override
    public void registerRecipeSchemas(dev.latvian.mods.kubejs.recipe.schema.RecipeSchemaRegistry registry) {
        var book = dev.latvian.mods.kubejs.recipe.component.StringComponent.ID.otherKey("book");
        var ingredients = dev.latvian.mods.kubejs.recipe.component.IngredientComponent.INGREDIENT.instance().asList().inputKey("ingredients");
        var catalyst = dev.latvian.mods.kubejs.recipe.component.IngredientComponent.INGREDIENT.inputKey("catalyst");
        registry.namespace("travelersrailways")
            .shapeless("crafting_wood_sign")
            .register("crafting_shapeless_keep_catalyst", new dev.latvian.mods.kubejs.recipe.schema.RecipeSchema(book, ingredients, catalyst))
            .special("crafting_special_sign_rewood")
            .special("crafting_special_stock_restyle");
    }

    @Override
    public void registerEvents(EventGroupRegistry registry) {
        registry.register(TravelersRailwaysJSEvents.GROUP);
    }

    @Override
    public void registerBindings(BindingRegistry bindings) {
        bindings.add("TravelersRailways", TravelersRailwaysAPI.class);
    }

    @Override
    public void beforeScriptsLoaded(dev.latvian.mods.kubejs.script.ScriptManager manager) {
        // server scripts set their overrides again on every (re)load
        if (manager.scriptType == dev.latvian.mods.kubejs.script.ScriptType.SERVER) {
            RailSettings.resetAll();
            dev.travelboy.travelersrailways.api.RailTypes.restoreDefaults();
        }
    }
}
