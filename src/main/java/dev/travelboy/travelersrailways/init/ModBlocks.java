package dev.travelboy.travelersrailways.init;

import dev.travelboy.travelersrailways.TravelersRailways;
import dev.travelboy.travelersrailways.block.JunctionRailBlock;
import dev.travelboy.travelersrailways.block.SignalRailBlock;
import dev.travelboy.travelersrailways.block.StationRailBlock;
import dev.travelboy.travelersrailways.block.TrackAnchorBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * The core rail blocks: station, junction and signal rails and the track anchor. Signs and signals,
 * rolling stock blocks (stock/StockRegistry) and the Station Board (board/BoardRegistry) register themselves.
 */
public final class ModBlocks {
    private ModBlocks() {}

    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(TravelersRailways.MODID);

    public static final DeferredBlock<StationRailBlock> STATION_RAIL = BLOCKS.register("station_rail",
        () -> new StationRailBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.DETECTOR_RAIL)));
    public static final DeferredBlock<JunctionRailBlock> JUNCTION_RAIL = BLOCKS.register("junction_rail",
        () -> new JunctionRailBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.RAIL)));
    public static final DeferredBlock<SignalRailBlock> SIGNAL_RAIL = BLOCKS.register("signal_rail",
        () -> new SignalRailBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.DETECTOR_RAIL).lightLevel(s -> 3)));
    public static final DeferredBlock<TrackAnchorBlock> TRACK_ANCHOR = BLOCKS.register("track_anchor",
        () -> new TrackAnchorBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.RAIL)));
    /** A joint inside a curve, or a cut-short curve's exact end: no rail of its own (see {@link dev.travelboy.travelersrailways.block.TrackJointBlock}). */
    public static final DeferredBlock<dev.travelboy.travelersrailways.block.TrackJointBlock> TRACK_JOINT = BLOCKS.register("track_joint",
        () -> new dev.travelboy.travelersrailways.block.TrackJointBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.RAIL).noCollission().noLootTable()
            .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK)));
}
