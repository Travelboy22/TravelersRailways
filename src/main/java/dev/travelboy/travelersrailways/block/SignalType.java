package dev.travelboy.travelersrailways.block;

import net.minecraft.util.StringRepresentable;

/**
 * The signal types of OpenTTD (semaphore look). Block-family signals protect whole sections; path signals let trains
 * reserve just the track they will use up to the next signal.
 */
public enum SignalType implements StringRepresentable {
    /** Green only when the whole section ahead (up to the next signals, all branches) is free. */
    BLOCK("block"),
    /** A block signal that is also green only when at least one exit (or combo) signal of the section ahead is green. */
    ENTRY("entry"),
    /** A block signal that entry and combo signals look at. */
    EXIT("exit"),
    /** Entry and exit at once: chains of pre-signals pass their green backwards. */
    COMBO("combo"),
    /** Reserves a path to the next signal; trains on non-conflicting paths share a section. Passable from the back. */
    PATH("path"),
    /** A path signal that trains can never pass from the back. */
    PATH_ONEWAY("path_oneway");

    private final String name;

    SignalType(String name) {
        this.name = name;
    }

    public boolean isPath() {
        return this == PATH || this == PATH_ONEWAY;
    }

    public boolean isBlockFamily() {
        return !isPath();
    }

    /** Looks at the exit signals of the section ahead (entry and combo). */
    public boolean readsExits() {
        return this == ENTRY || this == COMBO;
    }

    /** Counts as an exit for the entry/combo signals behind it. */
    public boolean isExit() {
        return this == EXIT || this == COMBO;
    }

    @Override
    public String getSerializedName() {
        return name;
    }
}
