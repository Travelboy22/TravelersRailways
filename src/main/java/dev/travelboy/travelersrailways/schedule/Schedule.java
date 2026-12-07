package dev.travelboy.travelersrailways.schedule;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;

import java.util.ArrayList;
import java.util.List;

/** An ordered list of stops. When the last stop is done the train starts over at the first (if {@code loop}). */
public record Schedule(List<ScheduleEntry> entries, boolean loop) {
    public static final int MAX_ENTRIES = 32;
    public static final int MAX_CONDITIONS = 8;
    public static final Schedule EMPTY = new Schedule(List.of(), true);

    public Schedule {
        List<ScheduleEntry> list = new ArrayList<>();
        for (ScheduleEntry e : entries) {
            if (list.size() >= MAX_ENTRIES) break;
            List<WaitCondition> conds = e.conditions().size() > MAX_CONDITIONS ? e.conditions().subList(0, MAX_CONDITIONS) : e.conditions();
            list.add(new ScheduleEntry(StationNames.clean(e.station()), conds));
        }
        entries = List.copyOf(list);
    }

    public boolean isEmpty() {
        return entries.isEmpty();
    }

    public CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        ListTag list = new ListTag();
        for (ScheduleEntry e : entries) list.add(e.save());
        tag.put("entries", list);
        tag.putBoolean("loop", loop);
        return tag;
    }

    public static Schedule load(CompoundTag tag) {
        if (tag == null || tag.isEmpty()) return EMPTY;
        List<ScheduleEntry> list = new ArrayList<>();
        for (Tag t : tag.getList("entries", Tag.TAG_COMPOUND)) list.add(ScheduleEntry.load((CompoundTag) t));
        return new Schedule(list, !tag.contains("loop") || tag.getBoolean("loop"));
    }

    public JsonObject toJson() {
        JsonObject o = new JsonObject();
        JsonArray arr = new JsonArray();
        for (ScheduleEntry e : entries) arr.add(e.toJson());
        o.add("entries", arr);
        o.addProperty("loop", loop);
        return o;
    }

    /** Accepts {"entries":[...],"loop":true} or just the array of entries. */
    public static Schedule fromJson(JsonElement json) {
        JsonArray arr;
        boolean loop = true;
        if (json.isJsonArray()) arr = json.getAsJsonArray();
        else {
            JsonObject o = json.getAsJsonObject();
            arr = o.getAsJsonArray("entries");
            if (o.has("loop")) loop = o.get("loop").getAsBoolean();
        }
        List<ScheduleEntry> list = new ArrayList<>();
        for (JsonElement e : arr) list.add(ScheduleEntry.fromJson(e.getAsJsonObject()));
        return new Schedule(list, loop);
    }

    public static Schedule fromJson(String json) {
        return fromJson(JsonParser.parseString(json));
    }
}
