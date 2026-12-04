package dev.travelboy.vanillarailways.init;

import dev.travelboy.vanillarailways.VanillaRailways;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModTabs {
    private ModTabs() {}

    public static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, VanillaRailways.MODID);

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> MAIN = TABS.register("main", () -> CreativeModeTab.builder()
        .title(Component.translatable("itemGroup.vanillarailways"))
        .withTabsBefore(CreativeModeTabs.SPAWN_EGGS)
        .icon(() -> ModItems.STATION_SIGN.get().getDefaultInstance())
        .displayItems((params, out) -> {
            out.accept(ModItems.RAILWAY_HANDBOOK.get());
            out.accept(ModItems.STATION_SIGN.get());
            out.accept(ModItems.SIGNAL_SIGN.get());
            out.accept(ModItems.PATH_SIGNAL.get());
            out.accept(ModItems.ONEWAY_PATH_SIGNAL.get());
            out.accept(ModItems.ENTRY_SIGNAL.get());
            out.accept(ModItems.EXIT_SIGNAL.get());
            out.accept(ModItems.COMBO_SIGNAL.get());
            out.accept(ModItems.JUNCTION_SIGN.get());
            out.accept(ModItems.SCHEDULE.get());
        })
        .build());
}
