package dev.travelboy.travelersrailways.stock;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.travelboy.travelersrailways.TravelersRailways;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import org.jetbrains.annotations.Nullable;

import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * The modpack's own vehicles ({@link StockVariant}). Each one is registered once, while items are registered: from a
 * KubeJS startup script, or from a JSON file in {@code config/travelersrailways/rolling_stock/}, for example
 * <pre>
 * {
 *   "id": "mypack:red_coach",
 *   "base": "passenger_coach",
 *   "name": "Red Coach",
 *   "models": ["mypack:train/red_coach"]
 * }
 * </pre>
 * A locomotive has two models (front, then cab) and may set {@code "top_speed"} and {@code "acceleration"}; a coach
 * may set {@code "benches": false}. Models and the item model come from a resource pack (or KubeJS's assets folder).
 */
public final class StockVariants {
    private StockVariants() {}

    private static final Map<ResourceLocation, StockVariant> BY_ID = new LinkedHashMap<>();

    /** Adds a variant (replacing one with the same id). */
    public static synchronized void register(StockVariant v) {
        BY_ID.put(v.id, v);
    }

    @Nullable
    public static synchronized StockVariant get(@Nullable ResourceLocation id) {
        return id == null ? null : BY_ID.get(id);
    }

    @Nullable
    public static StockVariant get(String id) {
        if (id == null || id.isEmpty()) return null;
        ResourceLocation rl = ResourceLocation.tryParse(id);
        return rl == null ? null : get(rl);
    }

    public static synchronized Collection<StockVariant> all() {
        return List.copyOf(BY_ID.values());
    }

    /** The ready-made kind named by {@code name} (its id, or just "locomotive", "tender", "wagon" or "coach"). */
    @Nullable
    public static StockKind kind(String name) {
        String n = name == null ? "" : name.trim().toLowerCase(Locale.ROOT);
        if (n.startsWith("travelersrailways:")) n = n.substring("travelersrailways:".length());
        for (StockKind k : StockKind.values()) if (k.id.equals(n)) return k;
        return switch (n) {
            case "locomotive", "steam", "loco" -> StockKind.STEAM_LOCOMOTIVE;
            case "tender" -> StockKind.COAL_TENDER;
            case "wagon", "cargo" -> StockKind.CARGO_WAGON;
            case "coach", "passenger" -> StockKind.PASSENGER_COACH;
            default -> null;
        };
    }

    // ------------------------------------------------------------------ JSON files in the config folder

    /** Folder of the JSON definitions. */
    public static Path folder() {
        return net.neoforged.fml.loading.FMLPaths.CONFIGDIR.get().resolve(TravelersRailways.MODID).resolve("rolling_stock");
    }

    /** Registers the items of the vehicles defined in the config folder (on the item registry event). */
    public static void registerConfigItems(net.neoforged.neoforge.registries.RegisterEvent event) {
        if (!event.getRegistryKey().equals(Registries.ITEM)) return;
        for (StockVariant v : readFolder(folder())) {
            if (get(v.id) != null) {
                TravelersRailways.LOGGER.warn("Rolling stock {} is defined twice; the config file is ignored", v.id);
                continue;
            }
            register(v);
            event.register(Registries.ITEM, v.id, () -> new StockItem(new Item.Properties().stacksTo(1), v));
        }
    }

    /** Reads every {@code *.json} file in {@code dir} (an object, or an array of objects). Bad files are logged. */
    public static List<StockVariant> readFolder(Path dir) {
        List<StockVariant> out = new ArrayList<>();
        if (!Files.isDirectory(dir)) return out;
        try (var files = Files.list(dir)) {
            for (Path f : files.filter(p -> p.toString().endsWith(".json")).sorted().toList()) {
                try (Reader r = Files.newBufferedReader(f)) {
                    JsonElement json = JsonParser.parseReader(r);
                    if (json.isJsonArray()) for (JsonElement e : json.getAsJsonArray()) out.add(fromJson(e.getAsJsonObject()));
                    else out.add(fromJson(json.getAsJsonObject()));
                } catch (Exception e) {
                    TravelersRailways.LOGGER.error("Bad rolling stock file {}: {}", f.getFileName(), e.getMessage());
                }
            }
        } catch (Exception e) {
            TravelersRailways.LOGGER.error("Can't read {}: {}", dir, e.getMessage());
        }
        return out;
    }

    public static StockVariant fromJson(JsonObject o) {
        ResourceLocation id = ResourceLocation.parse(o.get("id").getAsString());
        StockKind kind = kind(o.has("base") ? o.get("base").getAsString() : "");
        if (kind == null) throw new IllegalArgumentException("\"base\" must be steam_locomotive, coal_tender, cargo_wagon or passenger_coach");
        StockVariant v = new StockVariant(id, kind);
        if (o.has("models")) {
            JsonArray a = o.getAsJsonArray("models");
            for (JsonElement e : a) v.models.add(e.isJsonNull() || e.getAsString().isEmpty() ? null : ResourceLocation.parse(e.getAsString()));
        } else if (o.has("model")) v.models.add(ResourceLocation.parse(o.get("model").getAsString()));
        if (o.has("name")) v.name = o.get("name").getAsString();
        if (o.has("description")) v.description = o.get("description").getAsString();
        if (o.has("benches")) v.benches = o.get("benches").getAsBoolean();
        if (o.has("top_speed")) v.topSpeed = o.get("top_speed").getAsDouble();
        if (o.has("acceleration")) v.acceleration = o.get("acceleration").getAsDouble();
        return v;
    }
}
