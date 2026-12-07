package dev.travelboy.travelersrailways.board;

import dev.travelboy.travelersrailways.init.ModBlockEntities;
import dev.travelboy.travelersrailways.init.ModBlocks;
import dev.travelboy.travelersrailways.init.ModItems;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;

/** The Station Board block, its item and its block entity. */
public final class BoardRegistry {
    private BoardRegistry() {}

    public static final DeferredBlock<StationBoardBlock> BOARD = ModBlocks.BLOCKS.register("station_board",
        () -> new StationBoardBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.DARK_OAK_PLANKS).strength(1.0F).noOcclusion()));
    public static final DeferredItem<BlockItem> BOARD_ITEM = ModItems.ITEMS.registerSimpleBlockItem(BOARD);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<StationBoardBlockEntity>> BOARD_BE =
        ModBlockEntities.BLOCK_ENTITIES.register("station_board", () -> BlockEntityType.Builder.of(StationBoardBlockEntity::new, BOARD.get()).build(null));

    /** Loads the class so the entries above are registered with the others. */
    public static void init() {}
}
