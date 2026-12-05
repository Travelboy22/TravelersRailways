package dev.travelboy.vanillarailways.init;

import dev.travelboy.vanillarailways.VanillaRailways;
import dev.travelboy.vanillarailways.block.JunctionRailBlock;
import dev.travelboy.vanillarailways.block.SignalRailBlock;
import dev.travelboy.vanillarailways.block.StationRailBlock;
import dev.travelboy.vanillarailways.block.TrackAnchorBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/**
 * The core rail blocks: station, junction and signal rails and the track anchor. Signs and signals,
 * rolling stock blocks (stock/StockRegistry) and the Station Board (board/BoardRegistry) register themselves.
 */
public final class ModBlocks {
    private ModBlocks() {}

    public static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(ForgeRegistries.BLOCKS, VanillaRailways.MODID);

    public static final RegistryObject<StationRailBlock> STATION_RAIL = BLOCKS.register("station_rail",
        () -> new StationRailBlock(BlockBehaviour.Properties.copy(Blocks.DETECTOR_RAIL)));
    public static final RegistryObject<JunctionRailBlock> JUNCTION_RAIL = BLOCKS.register("junction_rail",
        () -> new JunctionRailBlock(BlockBehaviour.Properties.copy(Blocks.RAIL)));
    public static final RegistryObject<SignalRailBlock> SIGNAL_RAIL = BLOCKS.register("signal_rail",
        () -> new SignalRailBlock(BlockBehaviour.Properties.copy(Blocks.DETECTOR_RAIL).lightLevel(s -> 3)));
    public static final RegistryObject<TrackAnchorBlock> TRACK_ANCHOR = BLOCKS.register("track_anchor",
        () -> new TrackAnchorBlock(BlockBehaviour.Properties.copy(Blocks.RAIL)));
}
