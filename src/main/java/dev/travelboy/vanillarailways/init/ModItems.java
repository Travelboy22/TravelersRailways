package dev.travelboy.vanillarailways.init;

import dev.travelboy.vanillarailways.VanillaRailways;
import dev.travelboy.vanillarailways.item.RailSignItem;
import dev.travelboy.vanillarailways.item.ScheduleItem;
import net.minecraft.world.item.Item;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModItems {
    private ModItems() {}

    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, VanillaRailways.MODID);

    public static final RegistryObject<RailSignItem> STATION_SIGN = ITEMS.register("station_sign",
        () -> new RailSignItem(new Item.Properties(), RailSignItem.Kind.STATION));
    public static final RegistryObject<RailSignItem> SIGNAL_SIGN = ITEMS.register("signal_sign",
        () -> new RailSignItem(new Item.Properties(), RailSignItem.Kind.SIGNAL));
    public static final RegistryObject<RailSignItem> JUNCTION_SIGN = ITEMS.register("junction_sign",
        () -> new RailSignItem(new Item.Properties(), RailSignItem.Kind.JUNCTION));
    public static final RegistryObject<ScheduleItem> SCHEDULE = ITEMS.register("schedule", () -> new ScheduleItem(new Item.Properties().stacksTo(1)));
}
