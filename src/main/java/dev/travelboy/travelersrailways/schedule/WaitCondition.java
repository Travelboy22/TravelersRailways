package dev.travelboy.travelersrailways.schedule;

import com.google.gson.JsonObject;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;

/** One wait condition: a type plus its tick count or text parameter. */
public record WaitCondition(ConditionType type, int ticks, String text) {

    public static WaitCondition time(int ticks) {
        return new WaitCondition(ConditionType.TIME, ticks, "");
    }

    public CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.putString("type", type.id);
        if (ticks != 0) tag.putInt("ticks", ticks);
        if (!text.isEmpty()) tag.putString("text", text);
        return tag;
    }

    public static WaitCondition load(CompoundTag tag) {
        ConditionType type = ConditionType.byId(tag.getString("type"));
        if (type == null) type = ConditionType.TIME;
        return new WaitCondition(type, Math.max(0, tag.getInt("ticks")), tag.getString("text"));
    }

    public JsonObject toJson() {
        JsonObject o = new JsonObject();
        o.addProperty("type", type.id);
        if (type.usesTicks) o.addProperty("ticks", ticks);
        if (type.usesText) o.addProperty("text", text);
        return o;
    }

    public static WaitCondition fromJson(JsonObject o) {
        ConditionType type = ConditionType.byId(o.has("type") ? o.get("type").getAsString() : "time");
        if (type == null) throw new IllegalArgumentException("Unknown condition type: " + o.get("type"));
        int ticks = o.has("ticks") ? o.get("ticks").getAsInt() : (o.has("seconds") ? Math.round(o.get("seconds").getAsFloat() * 20) : 0);
        String text = o.has("text") ? o.get("text").getAsString() : (o.has("station") ? o.get("station").getAsString() : "");
        return new WaitCondition(type, Math.max(0, ticks), text);
    }

    public Component describe() {
        if (type.usesTicks) return Component.translatable(type.translationKey() + ".desc", formatTicks(ticks));
        if (type.usesText) return Component.translatable(type.translationKey() + ".desc", text);
        return Component.translatable(type.translationKey());
    }

    public static String formatTicks(int ticks) {
        if (ticks % 20 == 0) return (ticks / 20) + "s";
        return String.format(java.util.Locale.ROOT, "%.1fs", ticks / 20.0);
    }
}
