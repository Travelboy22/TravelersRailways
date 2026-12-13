package dev.travelboy.travelersrailways.client;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.travelboy.travelersrailways.TravelersRailways;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;

import java.io.Reader;

/**
 * How a Station Board's writing looks: its colours and size, from {@code assets/travelersrailways/station_board_style.json}
 * (so a resource pack, or KubeJS's assets folder, can change them along with the board's textures):
 * <pre>
 * { "title": "#F5D372", "heading": "#B9C4C8", "text": "#F2EEE4", "coming": "#9FE28C", "stops": "#DCD6C8", "size": 1.0 }
 * </pre>
 * Every entry is optional. "size" scales all the writing (0.5 to 2).
 */
public final class BoardStyle implements ResourceManagerReloadListener {
    public static final BoardStyle INSTANCE = new BoardStyle();
    private static final ResourceLocation FILE = ResourceLocation.fromNamespaceAndPath(TravelersRailways.MODID, "station_board_style.json");

    public static final int DEFAULT_TITLE = 0xFFF5D372, DEFAULT_HEADING = 0xFFB9C4C8, DEFAULT_TEXT = 0xFFF2EEE4,
        DEFAULT_COMING = 0xFF9FE28C, DEFAULT_STOPS = 0xFFDCD6C8;

    public int title = DEFAULT_TITLE, heading = DEFAULT_HEADING, text = DEFAULT_TEXT, coming = DEFAULT_COMING, stops = DEFAULT_STOPS;
    public float size = 1f;

    private BoardStyle() {}

    @Override
    public void onResourceManagerReload(ResourceManager manager) {
        title = DEFAULT_TITLE;
        heading = DEFAULT_HEADING;
        text = DEFAULT_TEXT;
        coming = DEFAULT_COMING;
        stops = DEFAULT_STOPS;
        size = 1f;
        var res = manager.getResource(FILE);
        if (res.isEmpty()) return;
        try (Reader r = res.get().openAsReader()) {
            JsonObject o = JsonParser.parseReader(r).getAsJsonObject();
            title = colour(o, "title", title);
            heading = colour(o, "heading", heading);
            text = colour(o, "text", text);
            coming = colour(o, "coming", coming);
            stops = colour(o, "stops", stops);
            if (o.has("size")) size = Math.max(0.5f, Math.min(2f, o.get("size").getAsFloat()));
        } catch (Exception e) {
            TravelersRailways.LOGGER.error("Bad {}: {}", FILE, e.getMessage());
        }
    }

    /** "#RRGGBB" (or "RRGGBB", or "#AARRGGBB") to an opaque colour. */
    private static int colour(JsonObject o, String key, int fallback) {
        if (!o.has(key)) return fallback;
        String s = o.get(key).getAsString().trim();
        if (s.startsWith("#")) s = s.substring(1);
        try {
            long v = Long.parseLong(s, 16);
            return s.length() > 6 ? (int) v : 0xFF000000 | (int) v;
        } catch (NumberFormatException e) {
            TravelersRailways.LOGGER.error("Bad colour '{}' for {} in {}", o.get(key).getAsString(), key, FILE);
            return fallback;
        }
    }
}
