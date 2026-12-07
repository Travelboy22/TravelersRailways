package dev.travelboy.travelersrailways.stock;

import dev.travelboy.travelersrailways.TravelersRailways;
import dev.travelboy.travelersrailways.init.ModBlocks;
import dev.travelboy.travelersrailways.init.ModItems;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/** Registrations of the trains: the car entity, the ready-made rolling stock, and the blocks to build trains with. */
public final class StockRegistry {
    private StockRegistry() {}

    public static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, TravelersRailways.MODID);

    public static final RegistryObject<EntityType<TrainCar>> TRAIN_CAR = ENTITIES.register("train_car",
        () -> EntityType.Builder.<TrainCar>of(TrainCar::new, MobCategory.MISC).sized(0.98F, 1.95F).clientTrackingRange(10).updateInterval(1)
            .build("train_car"));

    public static final RegistryObject<StockItem> STEAM_LOCOMOTIVE = ModItems.ITEMS.register("steam_locomotive",
        () -> new StockItem(new Item.Properties().stacksTo(1), StockKind.STEAM_LOCOMOTIVE));
    public static final RegistryObject<StockItem> COAL_TENDER = ModItems.ITEMS.register("coal_tender",
        () -> new StockItem(new Item.Properties().stacksTo(1), StockKind.COAL_TENDER));
    public static final RegistryObject<StockItem> CARGO_WAGON = ModItems.ITEMS.register("cargo_wagon",
        () -> new StockItem(new Item.Properties().stacksTo(1), StockKind.CARGO_WAGON));
    public static final RegistryObject<StockItem> PASSENGER_COACH = ModItems.ITEMS.register("passenger_coach",
        () -> new StockItem(new Item.Properties().stacksTo(1), StockKind.PASSENGER_COACH));
    public static final RegistryObject<CouplerItem> COUPLER = ModItems.ITEMS.register("coupler",
        () -> new CouplerItem(new Item.Properties().stacksTo(1)));

    public static final RegistryObject<FramedRailBlock> FRAMED_RAIL = ModBlocks.BLOCKS.register("framed_rail",
        () -> new FramedRailBlock(BlockBehaviour.Properties.copy(Blocks.RAIL)));
    public static final RegistryObject<TrainFrameItem> TRAIN_FRAME = ModItems.ITEMS.register("train_frame",
        () -> new TrainFrameItem(new Item.Properties()));
    public static final RegistryObject<TrainControlsBlock> TRAIN_CONTROLS = ModBlocks.BLOCKS.register("train_controls",
        () -> new TrainControlsBlock(BlockBehaviour.Properties.copy(Blocks.IRON_BLOCK).strength(2.0F).noOcclusion()));
    public static final RegistryObject<BlockItem> TRAIN_CONTROLS_ITEM = ModItems.ITEMS.register("train_controls",
        () -> new BlockItem(TRAIN_CONTROLS.get(), new Item.Properties()));

    public static void register(IEventBus modBus) {
        ENTITIES.register(modBus);
    }
}
