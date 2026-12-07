package dev.travelboy.travelersrailways.stock;

import java.util.List;

/** The ready-made vehicles: which parts they are made of, front first. */
public enum StockKind {
    STEAM_LOCOMOTIVE("steam_locomotive", List.of(CarPart.LOCO_FRONT, CarPart.LOCO_CAB)),
    COAL_TENDER("coal_tender", List.of(CarPart.TENDER)),
    CARGO_WAGON("cargo_wagon", List.of(CarPart.WAGON)),
    PASSENGER_COACH("passenger_coach", List.of(CarPart.COACH));

    public final String id;
    public final List<CarPart> parts;

    StockKind(String id, List<CarPart> parts) {
        this.id = id;
        this.parts = parts;
    }

    public net.minecraft.world.item.Item item() {
        return switch (this) {
            case STEAM_LOCOMOTIVE -> StockRegistry.STEAM_LOCOMOTIVE.get();
            case COAL_TENDER -> StockRegistry.COAL_TENDER.get();
            case CARGO_WAGON -> StockRegistry.CARGO_WAGON.get();
            case PASSENGER_COACH -> StockRegistry.PASSENGER_COACH.get();
        };
    }
}
