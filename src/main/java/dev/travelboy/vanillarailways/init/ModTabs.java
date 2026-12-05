package dev.travelboy.vanillarailways.init;

import dev.travelboy.vanillarailways.VanillaRailways;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * The Vanilla Railways creative tab, which lists every sign and signal in every wood type.
 */
public final class ModTabs {
    private ModTabs() {}

    public static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, VanillaRailways.MODID);

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> MAIN = TABS.register("main", () -> CreativeModeTab.builder()
        .title(Component.translatable("itemGroup.vanillarailways"))
        .withTabsBefore(CreativeModeTabs.SPAWN_EGGS)
        .icon(() -> ModItems.STATION_SIGN.get().getDefaultInstance())
        .displayItems((params, out) -> {
            // every sign in every wood, the default wood first
            for (var item : java.util.List.of(ModItems.STATION_SIGN, ModItems.SIGNAL_SIGN, ModItems.PATH_SIGNAL, ModItems.ONEWAY_PATH_SIGNAL,
                    ModItems.ENTRY_SIGNAL, ModItems.EXIT_SIGNAL, ModItems.COMBO_SIGNAL, ModItems.JUNCTION_SIGN)) {
                out.accept(item.get());
                for (var wood : dev.travelboy.vanillarailways.block.SignWood.values()) {
                    if (wood != dev.travelboy.vanillarailways.block.SignWood.DEFAULT)
                        out.accept(dev.travelboy.vanillarailways.item.RailSignItem.withWood(new net.minecraft.world.item.ItemStack(item.get()), wood));
                }
            }
            out.accept(ModItems.SCHEDULE.get());
            out.accept(dev.travelboy.vanillarailways.board.BoardRegistry.BOARD_ITEM.get());
            out.accept(dev.travelboy.vanillarailways.stock.StockRegistry.STEAM_LOCOMOTIVE.get());
            for (int st = 1; st < 4; st++)
                out.accept(dev.travelboy.vanillarailways.stock.StockStyle.set(new net.minecraft.world.item.ItemStack(dev.travelboy.vanillarailways.stock.StockRegistry.STEAM_LOCOMOTIVE.get()), st));
            out.accept(dev.travelboy.vanillarailways.stock.StockRegistry.COAL_TENDER.get());
            out.accept(dev.travelboy.vanillarailways.stock.StockRegistry.CARGO_WAGON.get());
            out.accept(dev.travelboy.vanillarailways.stock.StockRegistry.PASSENGER_COACH.get());
            out.accept(dev.travelboy.vanillarailways.stock.StockRegistry.COUPLER.get());
            out.accept(dev.travelboy.vanillarailways.stock.StockRegistry.TRAIN_FRAME.get());
            out.accept(dev.travelboy.vanillarailways.stock.StockRegistry.TRAIN_CONTROLS_ITEM.get());
        })
        .build());
}
