package dev.travelboy.vanillarailways.init;

import dev.travelboy.vanillarailways.VanillaRailways;
import dev.travelboy.vanillarailways.block.SignalBlockEntity;
import dev.travelboy.vanillarailways.block.StationBlockEntity;
import dev.travelboy.vanillarailways.block.TrackAnchorBlockEntity;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Block entity types for station rails, signal rails and track anchors. The Station Board's type is
 * registered in board/BoardRegistry, the signs' in their own registry.
 */
public final class ModBlockEntities {
    private ModBlockEntities() {}

    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, VanillaRailways.MODID);

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<StationBlockEntity>> STATION = BLOCK_ENTITIES.register("station",
        () -> BlockEntityType.Builder.of(StationBlockEntity::new, ModBlocks.STATION_RAIL.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<SignalBlockEntity>> SIGNAL = BLOCK_ENTITIES.register("signal",
        () -> BlockEntityType.Builder.of(SignalBlockEntity::new, ModBlocks.SIGNAL_RAIL.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<TrackAnchorBlockEntity>> TRACK_ANCHOR = BLOCK_ENTITIES.register("track_anchor",
        () -> BlockEntityType.Builder.of(TrackAnchorBlockEntity::new, ModBlocks.TRACK_ANCHOR.get()).build(null));
}
