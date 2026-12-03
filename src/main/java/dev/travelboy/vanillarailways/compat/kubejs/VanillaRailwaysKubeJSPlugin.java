package dev.travelboy.vanillarailways.compat.kubejs;

import dev.latvian.mods.kubejs.KubeJSPlugin;
import dev.latvian.mods.kubejs.script.BindingsEvent;
import dev.latvian.mods.kubejs.script.ScriptType;
import dev.travelboy.vanillarailways.api.RailEvents;
import dev.travelboy.vanillarailways.api.RailSettings;
import dev.travelboy.vanillarailways.api.VanillaRailwaysAPI;

/**
 * KubeJS integration (loaded by KubeJS through kubejs.plugins.txt, only when KubeJS is installed).
 * <ul>
 *   <li>Binding {@code VanillaRailways}: schedules, stations, settings (see VanillaRailwaysAPI).</li>
 *   <li>Server events in {@code VanillaRailwaysEvents}: trainArrived, trainDeparted, junctionRoute and
 *       customCondition (with the condition id as extra id).</li>
 * </ul>
 */
public class VanillaRailwaysKubeJSPlugin extends KubeJSPlugin {
    private static boolean listenerRegistered;

    @Override
    public void init() {
        if (!listenerRegistered) {
            listenerRegistered = true;
            RailEvents.register(new KubeJSRailListener());
        }
    }

    @Override
    public void registerEvents() {
        VanillaRailwaysJSEvents.GROUP.register();
    }

    @Override
    public void registerBindings(BindingsEvent event) {
        // server scripts set their overrides again on every (re)load
        if (event.getType() == ScriptType.SERVER) RailSettings.resetAll();
        event.add("VanillaRailways", VanillaRailwaysAPI.class);
    }
}
