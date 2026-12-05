package dev.travelboy.vanillarailways.client;

import dev.travelboy.vanillarailways.init.ModBlockEntities;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/** Client-only registrations (called from the mod constructor only on the client). */
public final class ClientSetup {
    private ClientSetup() {}

    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(ModBlockEntities.STATION.get(), StationSignRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.TRACK_ANCHOR.get(), CurveRenderer::new);
        event.registerEntityRenderer(dev.travelboy.vanillarailways.stock.StockRegistry.TRAIN_CAR.get(), TrainCarRenderer::new);
    }

    /** Sign items: their wooden parts (tint layer 1) take the colour of the sign's wood. */
    public static void registerItemColors(net.neoforged.neoforge.client.event.RegisterColorHandlersEvent.Item event) {
        event.register((stack, tint) -> tint == 1 ? 0xFF000000 | dev.travelboy.vanillarailways.item.RailSignItem.wood(stack).color : -1,
            dev.travelboy.vanillarailways.init.ModItems.ITEMS.getEntries().stream().map(h -> h.get())
                .filter(i -> i instanceof dev.travelboy.vanillarailways.item.RailSignItem).toArray(net.minecraft.world.level.ItemLike[]::new));
    }
}
