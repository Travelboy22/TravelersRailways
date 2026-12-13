package dev.travelboy.travelersrailways.client;

import dev.travelboy.travelersrailways.init.ModBlockEntities;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/** Client-only registrations (called from the mod constructor only on the client). */
public final class ClientSetup {
    private ClientSetup() {}

    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(ModBlockEntities.STATION.get(), StationSignRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.TRACK_ANCHOR.get(), CurveRenderer::new);
        event.registerBlockEntityRenderer(dev.travelboy.travelersrailways.board.BoardRegistry.BOARD_BE.get(), StationBoardRenderer::new);
        event.registerEntityRenderer(dev.travelboy.travelersrailways.stock.StockRegistry.TRAIN_CAR.get(), TrainCarRenderer::new);
        // vanilla minecarts: drawn as vanilla draws them, but never flipped round where curves meet (CurveCartRenderer)
        event.registerEntityRenderer(net.minecraft.world.entity.EntityType.MINECART, c -> new CurveCartRenderer<>(c, net.minecraft.client.model.geom.ModelLayers.MINECART));
        event.registerEntityRenderer(net.minecraft.world.entity.EntityType.CHEST_MINECART, c -> new CurveCartRenderer<>(c, net.minecraft.client.model.geom.ModelLayers.CHEST_MINECART));
        event.registerEntityRenderer(net.minecraft.world.entity.EntityType.FURNACE_MINECART, c -> new CurveCartRenderer<>(c, net.minecraft.client.model.geom.ModelLayers.FURNACE_MINECART));
        event.registerEntityRenderer(net.minecraft.world.entity.EntityType.HOPPER_MINECART, c -> new CurveCartRenderer<>(c, net.minecraft.client.model.geom.ModelLayers.HOPPER_MINECART));
        event.registerEntityRenderer(net.minecraft.world.entity.EntityType.SPAWNER_MINECART, c -> new CurveCartRenderer<>(c, net.minecraft.client.model.geom.ModelLayers.SPAWNER_MINECART));
        event.registerEntityRenderer(net.minecraft.world.entity.EntityType.COMMAND_BLOCK_MINECART, c -> new CurveCartRenderer<>(c, net.minecraft.client.model.geom.ModelLayers.COMMAND_BLOCK_MINECART));
    }

    /** Sign items: their wooden parts (tint layer 1) take the colour of the sign's wood. */
    public static void registerItemColors(net.neoforged.neoforge.client.event.RegisterColorHandlersEvent.Item event) {
        event.register((stack, tint) -> tint == 1 ? 0xFF000000 | dev.travelboy.travelersrailways.item.RailSignItem.wood(stack).color : -1,
            dev.travelboy.travelersrailways.init.ModItems.ITEMS.getEntries().stream().map(h -> h.get())
                .filter(i -> i instanceof dev.travelboy.travelersrailways.item.RailSignItem).toArray(net.minecraft.world.level.ItemLike[]::new));
    }

    /** Signal arms (tint 0) are boards of the signal's wood. The arm texture is a little darker than planks, so lighten. */
    public static void registerBlockColors(net.neoforged.neoforge.client.event.RegisterColorHandlersEvent.Block event) {
        event.register((state, level, pos, tint) -> tint == 0 ? armColor(state.getValue(dev.travelboy.travelersrailways.block.RailSigns.WOOD)) : -1,
            dev.travelboy.travelersrailways.init.ModBlocks.SIGNAL_RAIL.get());
    }

    static int armColor(dev.travelboy.travelersrailways.block.SignWood wood) {
        int c = wood.color, out = 0xFF000000;
        for (int shift = 0; shift <= 16; shift += 8) out |= Math.min(255, ((c >> shift) & 0xFF) * 6 / 5) << shift;
        return out;
    }

    /** The Steam Locomotive item shows the copper of its boiler (item model overrides on this property). */
    public static void registerItemProperties() {
        net.minecraft.client.renderer.item.ItemProperties.register(dev.travelboy.travelersrailways.stock.StockRegistry.STEAM_LOCOMOTIVE.get(),
            net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("travelersrailways", "copper"),
            (stack, level, entity, seed) -> dev.travelboy.travelersrailways.stock.StockStyle.copper(dev.travelboy.travelersrailways.stock.StockStyle.get(stack)) / 4f);
    }
}
