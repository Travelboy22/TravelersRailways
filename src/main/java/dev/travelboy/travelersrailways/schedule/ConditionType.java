package dev.travelboy.travelersrailways.schedule;

import org.jetbrains.annotations.Nullable;

/** Kinds of wait conditions a schedule stop can have. All conditions of a stop must be met before the train departs. */
public enum ConditionType {
    /** Wait a number of ticks after arriving. */
    TIME("time", true, false),
    /** Every cargo slot/tank of the train is full. */
    CARGO_FULL("cargo_full", false, false),
    /** Every cargo slot/tank of the train is empty. */
    CARGO_EMPTY("cargo_empty", false, false),
    /** Cargo has not changed for a number of ticks. */
    CARGO_IDLE("cargo_idle", true, false),
    /** The station rail receives a redstone signal. */
    REDSTONE_ON("redstone_on", false, false),
    /** The station rail receives no redstone signal. */
    REDSTONE_OFF("redstone_off", false, false),
    /** Another train is waiting at the station with the given name. */
    STATION_OCCUPIED("station_occupied", false, true),
    /** No train is waiting at the station with the given name. */
    STATION_FREE("station_free", false, true),
    /** Decided by a KubeJS script (or another mod) listening for the given id. */
    CUSTOM("custom", false, true);

    public final String id;
    public final boolean usesTicks;
    public final boolean usesText;

    ConditionType(String id, boolean usesTicks, boolean usesText) {
        this.id = id;
        this.usesTicks = usesTicks;
        this.usesText = usesText;
    }

    @Nullable
    public static ConditionType byId(String id) {
        for (ConditionType t : values()) if (t.id.equalsIgnoreCase(id)) return t;
        return null;
    }

    public String translationKey() {
        return "travelersrailways.condition." + id;
    }

    public ConditionType next() {
        return values()[(ordinal() + 1) % values().length];
    }
}
