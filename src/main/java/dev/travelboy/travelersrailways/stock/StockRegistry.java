package dev.travelboy.travelersrailways.stock;

import dev.travelboy.travelersrailways.TravelersRailways;
import dev.travelboy.travelersrailways.init.ModBlocks;
import dev.travelboy.travelersrailways.init.ModItems;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.items.wrapper.InvWrapper;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Registrations of the trains: the car entity, the ready-made rolling stock, and the blocks to build trains with. */
public final class StockRegistry {
    private StockRegistry() {}

    public static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(Registries.ENTITY_TYPE, TravelersRailways.MODID);

    public static final DeferredHolder<EntityType<?>, EntityType<TrainCar>> TRAIN_CAR = ENTITIES.register("train_car",
        () -> EntityType.Builder.<TrainCar>of(TrainCar::new, MobCategory.MISC).sized(0.98F, 1.95F).clientTrackingRange(10).updateInterval(1)
            .build("train_car"));

    public static final DeferredItem<StockItem> STEAM_LOCOMOTIVE = ModItems.ITEMS.register("steam_locomotive",
        () -> new StockItem(new Item.Properties().stacksTo(1), StockKind.STEAM_LOCOMOTIVE));
    public static final DeferredItem<StockItem> COAL_TENDER = ModItems.ITEMS.register("coal_tender",
        () -> new StockItem(new Item.Properties().stacksTo(1), StockKind.COAL_TENDER));
    public static final DeferredItem<StockItem> CARGO_WAGON = ModItems.ITEMS.register("cargo_wagon",
        () -> new StockItem(new Item.Properties().stacksTo(1), StockKind.CARGO_WAGON));
    public static final DeferredItem<StockItem> PASSENGER_COACH = ModItems.ITEMS.register("passenger_coach",
        () -> new StockItem(new Item.Properties().stacksTo(1), StockKind.PASSENGER_COACH));
    public static final DeferredItem<CouplerItem> COUPLER = ModItems.ITEMS.register("coupler",
        () -> new CouplerItem(new Item.Properties().stacksTo(1)));

    public static final DeferredBlock<FramedRailBlock> FRAMED_RAIL = ModBlocks.BLOCKS.register("framed_rail",
        () -> new FramedRailBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.RAIL)));
    public static final DeferredItem<TrainFrameItem> TRAIN_FRAME = ModItems.ITEMS.register("train_frame",
        () -> new TrainFrameItem(new Item.Properties()));
    public static final DeferredBlock<TrainControlsBlock> TRAIN_CONTROLS = ModBlocks.BLOCKS.register("train_controls",
        () -> new TrainControlsBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.IRON_BLOCK).strength(2.0F).noOcclusion()));
    public static final DeferredItem<BlockItem> TRAIN_CONTROLS_ITEM = ModItems.ITEMS.registerSimpleBlockItem(TRAIN_CONTROLS);

    public static void register(IEventBus modBus) {
        ENTITIES.register(modBus);
        modBus.addListener(StockRegistry::capabilities);
    }

    private static void capabilities(RegisterCapabilitiesEvent event) {
        event.registerEntity(Capabilities.ItemHandler.ENTITY, TRAIN_CAR.get(), (car, ctx) -> car.getContainerSize() == 0 ? null : new InvWrapper(car));
        event.registerEntity(Capabilities.ItemHandler.ENTITY_AUTOMATION, TRAIN_CAR.get(), (car, ctx) -> car.getContainerSize() == 0 ? null : new InvWrapper(car));
    }
}
