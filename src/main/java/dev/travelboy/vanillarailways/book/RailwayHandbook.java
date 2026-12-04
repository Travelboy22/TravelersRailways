package dev.travelboy.vanillarailways.book;

import org.cyclops.cyclopscore.infobook.InfoBook;

/** The Railway Handbook: Vanilla Railways' in-game guide, shown with Cyclops Core's infobook. */
public class RailwayHandbook extends InfoBook {
    private static RailwayHandbook instance;

    private RailwayHandbook() {
        super(HandbookMod.get(), 2, "https://github.com/Travelboy22");
    }

    public static synchronized RailwayHandbook get() {
        if (instance == null) instance = new RailwayHandbook();
        return instance;
    }
}
