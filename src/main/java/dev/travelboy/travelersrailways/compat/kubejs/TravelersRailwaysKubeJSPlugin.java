package dev.travelboy.travelersrailways.compat.kubejs;

import dev.latvian.mods.kubejs.KubeJSPlugin;
import dev.latvian.mods.kubejs.script.BindingsEvent;
import dev.latvian.mods.kubejs.script.ScriptType;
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
 *   <li>Server events in {@code TravelersRailwaysEvents}: trainArrived, trainDeparted, junctionRoute,
 *       trainAssembling, trainCoupling, trainNaming and customCondition (with the condition id as extra id).</li>
 * </ul>
 */
public class TravelersRailwaysKubeJSPlugin extends KubeJSPlugin {
    private static boolean listenerRegistered;

    @Override
    public void init() {
        if (!listenerRegistered) {
            listenerRegistered = true;
            RailEvents.register(new KubeJSRailListener());
        }
        dev.latvian.mods.kubejs.registry.RegistryInfo.BLOCK.addType("travelersrailways:rail", RailBlockBuilder.class, RailBlockBuilder::new);
        dev.latvian.mods.kubejs.registry.RegistryInfo.ITEM.addType("travelersrailways:rolling_stock", StockItemBuilder.class, StockItemBuilder::new);
    }

    /**
     * Recipe schemas, so scripts can write {@code event.recipes.travelersrailways.<type>(...)}:
     * crafting_wood_sign(result, ingredients) is shapeless and takes the wood from its ingredients;
     * crafting_shapeless_keep_catalyst(book, ingredients, catalyst) makes a Patchouli book and leaves the catalyst;
     * crafting_special_sign_rewood() and crafting_special_stock_restyle() take no arguments (they are always on).
     */
    @Override
    public void registerRecipeSchemas(dev.latvian.mods.kubejs.recipe.schema.RegisterRecipeSchemasEvent event) {
        var book = dev.latvian.mods.kubejs.recipe.component.StringComponent.ID.key("book");
        var ingredients = dev.latvian.mods.kubejs.recipe.component.ItemComponents.INPUT_ARRAY.key("ingredients");
        var catalyst = dev.latvian.mods.kubejs.recipe.component.ItemComponents.INPUT.key("catalyst");
        event.namespace("travelersrailways")
            .shapeless("crafting_wood_sign")
            .register("crafting_shapeless_keep_catalyst", new dev.latvian.mods.kubejs.recipe.schema.RecipeSchema(book, ingredients, catalyst))
            .special("crafting_special_sign_rewood")
            .special("crafting_special_stock_restyle");
    }

    @Override
    public void registerEvents() {
        TravelersRailwaysJSEvents.GROUP.register();
    }

    @Override
    public void registerBindings(BindingsEvent event) {
        // server scripts set their overrides again on every (re)load
        if (event.getType() == ScriptType.SERVER) {
            RailSettings.resetAll();
            dev.travelboy.travelersrailways.api.RailTypes.restoreDefaults();
        }
        event.add("TravelersRailways", TravelersRailwaysAPI.class);
    }
}
