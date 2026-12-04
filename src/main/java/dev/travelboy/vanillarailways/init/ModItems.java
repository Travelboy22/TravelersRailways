package dev.travelboy.vanillarailways.init;

import dev.travelboy.vanillarailways.VanillaRailways;
import dev.travelboy.vanillarailways.item.RailSignItem;
import dev.travelboy.vanillarailways.item.ScheduleItem;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModItems {
    private ModItems() {}

    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(VanillaRailways.MODID);

    public static final DeferredItem<dev.travelboy.vanillarailways.book.HandbookItem> RAILWAY_HANDBOOK = ITEMS.register("railway_handbook",
        () -> new dev.travelboy.vanillarailways.book.HandbookItem(new Item.Properties().stacksTo(1)));
    public static final DeferredItem<RailSignItem> STATION_SIGN = ITEMS.register("station_sign",
        () -> new RailSignItem(new Item.Properties(), RailSignItem.Kind.STATION));
    public static final DeferredItem<RailSignItem> SIGNAL_SIGN = ITEMS.register("signal_sign",
        () -> new RailSignItem(new Item.Properties(), RailSignItem.Kind.SIGNAL));
    public static final DeferredItem<RailSignItem> PATH_SIGNAL = ITEMS.register("path_signal",
        () -> new RailSignItem(new Item.Properties(), RailSignItem.Kind.SIGNAL, dev.travelboy.vanillarailways.block.SignalType.PATH));
    public static final DeferredItem<RailSignItem> ONEWAY_PATH_SIGNAL = ITEMS.register("oneway_path_signal",
        () -> new RailSignItem(new Item.Properties(), RailSignItem.Kind.SIGNAL, dev.travelboy.vanillarailways.block.SignalType.PATH_ONEWAY));
    public static final DeferredItem<RailSignItem> ENTRY_SIGNAL = ITEMS.register("entry_signal",
        () -> new RailSignItem(new Item.Properties(), RailSignItem.Kind.SIGNAL, dev.travelboy.vanillarailways.block.SignalType.ENTRY));
    public static final DeferredItem<RailSignItem> EXIT_SIGNAL = ITEMS.register("exit_signal",
        () -> new RailSignItem(new Item.Properties(), RailSignItem.Kind.SIGNAL, dev.travelboy.vanillarailways.block.SignalType.EXIT));
    public static final DeferredItem<RailSignItem> COMBO_SIGNAL = ITEMS.register("combo_signal",
        () -> new RailSignItem(new Item.Properties(), RailSignItem.Kind.SIGNAL, dev.travelboy.vanillarailways.block.SignalType.COMBO));
    public static final DeferredItem<RailSignItem> JUNCTION_SIGN = ITEMS.register("junction_sign",
        () -> new RailSignItem(new Item.Properties(), RailSignItem.Kind.JUNCTION));
    public static final DeferredItem<ScheduleItem> SCHEDULE = ITEMS.register("schedule", () -> new ScheduleItem(new Item.Properties().stacksTo(1)));
}
