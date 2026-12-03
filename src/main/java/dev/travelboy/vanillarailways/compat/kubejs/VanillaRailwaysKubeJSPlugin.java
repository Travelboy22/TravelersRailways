package dev.travelboy.vanillarailways.compat.kubejs;

import dev.latvian.mods.kubejs.event.EventGroupRegistry;
import dev.latvian.mods.kubejs.plugin.KubeJSPlugin;
import dev.latvian.mods.kubejs.script.BindingRegistry;
import dev.travelboy.vanillarailways.api.RailEvents;
import dev.travelboy.vanillarailways.api.RailSettings;
import dev.travelboy.vanillarailways.api.VanillaRailwaysAPI;

/**
 * KubeJS integration (loaded by KubeJS through kubejs.plugins.txt, only when KubeJS is installed).
 * <ul>
 *   <li>Binding {@code VanillaRailways}: schedules, stations, settings (see VanillaRailwaysAPI).</li>
 *   <li>Block type {@code vanillarailways:rail} for startup scripts: new kinds of rail (see RailBlockBuilder).</li>
 *   <li>Server events in {@code VanillaRailwaysEvents}: trainArrived, trainDeparted, junctionRoute and
 *       customCondition (targeted by the condition id).</li>
 * </ul>
 */
public class VanillaRailwaysKubeJSPlugin implements KubeJSPlugin {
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
        registry.of(net.minecraft.core.registries.Registries.BLOCK, reg -> reg.add(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("vanillarailways", "rail"), RailBlockBuilder.class, RailBlockBuilder::new));
    }

    @Override
    public void registerEvents(EventGroupRegistry registry) {
        registry.register(VanillaRailwaysJSEvents.GROUP);
    }

    @Override
    public void registerBindings(BindingRegistry bindings) {
        bindings.add("VanillaRailways", VanillaRailwaysAPI.class);
    }

    @Override
    public void beforeScriptsLoaded(dev.latvian.mods.kubejs.script.ScriptManager manager) {
        // server scripts set their overrides again on every (re)load
        if (manager.scriptType == dev.latvian.mods.kubejs.script.ScriptType.SERVER) {
            RailSettings.resetAll();
            dev.travelboy.vanillarailways.api.RailTypes.restoreDefaults();
        }
    }
}
