package dev.travelboy.travelersrailways.init;

import dev.travelboy.travelersrailways.TravelersRailways;
import dev.travelboy.travelersrailways.item.RailSignItem;
import dev.travelboy.travelersrailways.item.ScheduleItem;
import net.minecraft.world.item.Item;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/**
 * All items: block items, the Schedule, Coupler, Railway Handbook and the ready-made vehicles.
 */
public final class ModItems {
    private ModItems() {}

    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, TravelersRailways.MODID);

    public static final RegistryObject<RailSignItem> STATION_SIGN = ITEMS.register("station_sign",
        () -> new RailSignItem(new Item.Properties(), RailSignItem.Kind.STATION));
    public static final RegistryObject<RailSignItem> SIGNAL_SIGN = ITEMS.register("signal_sign",
        () -> new RailSignItem(new Item.Properties(), RailSignItem.Kind.SIGNAL));
    public static final RegistryObject<RailSignItem> PATH_SIGNAL = ITEMS.register("path_signal",
        () -> new RailSignItem(new Item.Properties(), RailSignItem.Kind.SIGNAL, dev.travelboy.travelersrailways.block.SignalType.PATH));
    public static final RegistryObject<RailSignItem> ONEWAY_PATH_SIGNAL = ITEMS.register("oneway_path_signal",
        () -> new RailSignItem(new Item.Properties(), RailSignItem.Kind.SIGNAL, dev.travelboy.travelersrailways.block.SignalType.PATH_ONEWAY));
    public static final RegistryObject<RailSignItem> ENTRY_SIGNAL = ITEMS.register("entry_signal",
        () -> new RailSignItem(new Item.Properties(), RailSignItem.Kind.SIGNAL, dev.travelboy.travelersrailways.block.SignalType.ENTRY));
    public static final RegistryObject<RailSignItem> EXIT_SIGNAL = ITEMS.register("exit_signal",
        () -> new RailSignItem(new Item.Properties(), RailSignItem.Kind.SIGNAL, dev.travelboy.travelersrailways.block.SignalType.EXIT));
    public static final RegistryObject<RailSignItem> COMBO_SIGNAL = ITEMS.register("combo_signal",
        () -> new RailSignItem(new Item.Properties(), RailSignItem.Kind.SIGNAL, dev.travelboy.travelersrailways.block.SignalType.COMBO));
    public static final RegistryObject<RailSignItem> JUNCTION_SIGN = ITEMS.register("junction_sign",
        () -> new RailSignItem(new Item.Properties(), RailSignItem.Kind.JUNCTION));
    public static final RegistryObject<ScheduleItem> SCHEDULE = ITEMS.register("schedule", () -> new ScheduleItem(new Item.Properties().stacksTo(1)));
}
