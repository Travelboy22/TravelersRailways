package dev.travelboy.travelersrailways.board;

import dev.travelboy.travelersrailways.init.ModBlockEntities;
import dev.travelboy.travelersrailways.init.ModBlocks;
import dev.travelboy.travelersrailways.init.ModItems;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraftforge.registries.RegistryObject;

/** The Station Board block, its item and its block entity. */
public final class BoardRegistry {
    private BoardRegistry() {}

    public static final RegistryObject<StationBoardBlock> BOARD = ModBlocks.BLOCKS.register("station_board",
        () -> new StationBoardBlock(BlockBehaviour.Properties.copy(Blocks.DARK_OAK_PLANKS).strength(1.0F).noOcclusion()));
    public static final RegistryObject<BlockItem> BOARD_ITEM = ModItems.ITEMS.register("station_board",
        () -> new BlockItem(BOARD.get(), new Item.Properties()));
    public static final RegistryObject<BlockEntityType<StationBoardBlockEntity>> BOARD_BE =
        ModBlockEntities.BLOCK_ENTITIES.register("station_board", () -> BlockEntityType.Builder.of(StationBoardBlockEntity::new, BOARD.get()).build(null));

    /** Loads the class so the entries above are registered with the others. */
    public static void init() {}
}
