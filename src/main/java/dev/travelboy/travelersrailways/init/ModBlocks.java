package dev.travelboy.travelersrailways.init;

import dev.travelboy.travelersrailways.TravelersRailways;
import dev.travelboy.travelersrailways.block.JunctionRailBlock;
import dev.travelboy.travelersrailways.block.SignalRailBlock;
import dev.travelboy.travelersrailways.block.StationRailBlock;
import dev.travelboy.travelersrailways.block.TrackAnchorBlock;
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

    public static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(ForgeRegistries.BLOCKS, TravelersRailways.MODID);

    public static final RegistryObject<StationRailBlock> STATION_RAIL = BLOCKS.register("station_rail",
        () -> new StationRailBlock(BlockBehaviour.Properties.copy(Blocks.DETECTOR_RAIL)));
    public static final RegistryObject<JunctionRailBlock> JUNCTION_RAIL = BLOCKS.register("junction_rail",
        () -> new JunctionRailBlock(BlockBehaviour.Properties.copy(Blocks.RAIL)));
    public static final RegistryObject<SignalRailBlock> SIGNAL_RAIL = BLOCKS.register("signal_rail",
        () -> new SignalRailBlock(BlockBehaviour.Properties.copy(Blocks.DETECTOR_RAIL).lightLevel(s -> 3)));
    public static final RegistryObject<TrackAnchorBlock> TRACK_ANCHOR = BLOCKS.register("track_anchor",
        () -> new TrackAnchorBlock(BlockBehaviour.Properties.copy(Blocks.RAIL)));
    /** A joint inside a curve, or a cut-short curve's exact end: no rail of its own (see {@link dev.travelboy.travelersrailways.block.TrackJointBlock}). */
    public static final RegistryObject<dev.travelboy.travelersrailways.block.TrackJointBlock> TRACK_JOINT = BLOCKS.register("track_joint",
        () -> new dev.travelboy.travelersrailways.block.TrackJointBlock(BlockBehaviour.Properties.copy(Blocks.RAIL).noCollission().noLootTable()
            .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK)));
}
