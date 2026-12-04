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
}
