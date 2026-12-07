package dev.travelboy.travelersrailways.schedule;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;

import java.util.ArrayList;
import java.util.List;

/** One stop of a schedule: a station name (may contain * wildcards) and the conditions to wait for there. */
public record ScheduleEntry(String station, List<WaitCondition> conditions) {

    public ScheduleEntry {
        station = station == null ? "" : station.trim();
        conditions = List.copyOf(conditions);
    }

    public CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.putString("station", station);
        ListTag list = new ListTag();
        for (WaitCondition c : conditions) list.add(c.save());
        tag.put("conditions", list);
        return tag;
    }

    public static ScheduleEntry load(CompoundTag tag) {
        List<WaitCondition> conds = new ArrayList<>();
        for (Tag t : tag.getList("conditions", Tag.TAG_COMPOUND)) conds.add(WaitCondition.load((CompoundTag) t));
        return new ScheduleEntry(tag.getString("station"), conds);
    }

    public JsonObject toJson() {
        JsonObject o = new JsonObject();
        o.addProperty("station", station);
        JsonArray arr = new JsonArray();
        for (WaitCondition c : conditions) arr.add(c.toJson());
        o.add("conditions", arr);
        return o;
    }

    public static ScheduleEntry fromJson(JsonObject o) {
        List<WaitCondition> conds = new ArrayList<>();
        if (o.has("conditions")) for (JsonElement e : o.getAsJsonArray("conditions")) conds.add(WaitCondition.fromJson(e.getAsJsonObject()));
        return new ScheduleEntry(o.get("station").getAsString(), conds);
    }

    /** True if this stop's station name matches the given station (case-insensitive, * matches anything). */
    public boolean matches(String stationName) {
        return StationNames.matches(station, stationName);
    }
}
