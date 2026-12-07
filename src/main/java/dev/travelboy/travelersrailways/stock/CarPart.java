package dev.travelboy.travelersrailways.stock;

/**
 * What one car (one block of train length) is. Ready-made rolling stock is made of these parts; a car of a
 * player-built train is a {@link #FRAME} carrying the blocks that were built on it.
 */
public enum CarPart {
    /** A player-built car: a frame with up to two blocks on it. */
    FRAME("frame", 0, 0.0),
    /** Steam locomotive, front half: smokebox, chimney and boiler. */
    LOCO_FRONT("steam_locomotive_front", 0, 0.0),
    /** Steam locomotive, rear half: firebox and the driver's cab. Burns the fuel. */
    LOCO_CAB("steam_locomotive_cab", 3, 0.3),
    /** Coal tender: a fuel store for the locomotive. */
    TENDER("coal_tender", 18, 0.0),
    /** Cargo wagon: 27 slots, loaded and unloaded by hoppers. */
    WAGON("cargo_wagon", 27, 0.0),
    /** Passenger coach: one seat. */
    COACH("passenger_coach", 0, 0.3);

    public final String model;
    public final int slots;
    /** Height of the seat above the rail, or 0 for no seat. */
    public final double seat;

    CarPart(String model, int slots, double seat) {
        this.model = model;
        this.slots = slots;
        this.seat = seat;
    }

    public static CarPart byId(int id) {
        CarPart[] v = values();
        return id >= 0 && id < v.length ? v[id] : FRAME;
    }

    /** The ready-made vehicle this part belongs to, or null for frames. */
    public StockKind kind() {
        return switch (this) {
            case LOCO_FRONT, LOCO_CAB -> StockKind.STEAM_LOCOMOTIVE;
            case TENDER -> StockKind.COAL_TENDER;
            case WAGON -> StockKind.CARGO_WAGON;
            case COACH -> StockKind.PASSENGER_COACH;
            default -> null;
        };
    }
}
