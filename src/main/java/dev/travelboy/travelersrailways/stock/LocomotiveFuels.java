package dev.travelboy.travelersrailways.stock;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.tags.TagKey;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Extra fuel for steam locomotives, on top of everything that burns in a furnace. Two ways for modpacks and other mods:
 * <ul>
 *   <li>data files {@code data/<namespace>/locomotive_fuels/<name>.json}:
 *       {@code {"values": [{"item": "tfc:ore/lignite", "burn_time": 1200}, {"tag": "c:coal", "burn_time": 1600}]}}.
 *       Entries for items or tags that do not exist are skipped, so one file can list fuels of optional mods;</li>
 *   <li>the item tag {@code travelersrailways:locomotive_fuels}: anything in it burns for 1600 ticks (like coal) unless a
 *       data file or the furnace gives it another time.</li>
 * </ul>
 * A data file entry wins over the furnace burn time, so packs can also change how long a fuel lasts in a locomotive.
 */
public final class LocomotiveFuels extends SimpleJsonResourceReloadListener {
    public static final TagKey<Item> TAG = TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("travelersrailways", "locomotive_fuels"));
    public static final int TAG_BURN_TIME = 1600;

    private static volatile Map<Item, Integer> items = Map.of();
    private static volatile List<Map.Entry<TagKey<Item>, Integer>> tags = List.of();

    public LocomotiveFuels() {
        super(new Gson(), "locomotive_fuels");
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager manager, ProfilerFiller profiler) {
        Map<Item, Integer> newItems = new HashMap<>();
        List<Map.Entry<TagKey<Item>, Integer>> newTags = new ArrayList<>();
        for (Map.Entry<ResourceLocation, JsonElement> file : files.entrySet()) {
            try {
                for (JsonElement e : GsonHelper.getAsJsonArray(file.getValue().getAsJsonObject(), "values")) {
                    JsonObject o = e.getAsJsonObject();
                    int time = GsonHelper.getAsInt(o, "burn_time");
                    if (o.has("item")) {
                        ResourceLocation id = ResourceLocation.tryParse(GsonHelper.getAsString(o, "item"));
                        if (id != null) BuiltInRegistries.ITEM.getOptional(id).ifPresent(i -> newItems.put(i, time));
                    } else if (o.has("tag")) {
                        ResourceLocation id = ResourceLocation.tryParse(GsonHelper.getAsString(o, "tag"));
                        if (id != null) newTags.add(Map.entry(TagKey.create(Registries.ITEM, id), time));
                    }
                }
            } catch (RuntimeException ex) {
                dev.travelboy.travelersrailways.TravelersRailways.LOGGER.error("Bad locomotive fuel file {}", file.getKey(), ex);
            }
        }
        items = Map.copyOf(newItems);
        tags = List.copyOf(newTags);
    }

    /** Burn time from the data files or the tag, or -1 if neither knows the item. */
    public static int burnTime(ItemStack stack) {
        Integer t = items.get(stack.getItem());
        if (t != null) return t;
        for (Map.Entry<TagKey<Item>, Integer> e : tags) if (stack.is(e.getKey())) return e.getValue();
        return stack.is(TAG) ? -2 : -1;
    }
}
