package dev.travelboy.travelersrailways.schedule;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.Entity;
import org.jetbrains.annotations.Nullable;

import java.util.Locale;

/**
 * What a scheduled train has learnt about its own timings, for the Station Board's timers: how long each leg between
 * two of its stops takes, and how long it waits at each stop of its schedule. Kept on the cart that carries the
 * schedule (apart from {@link TrainState}, which rewrites its own data), as an average of the last few runs.
 */
public final class Timetable {
    private Timetable() {}

    private static final String KEY = "travelersrailways_times";

    private static CompoundTag tag(Entity carrier) {
        CompoundTag data = carrier.getPersistentData();
        if (!data.contains(KEY)) data.put(KEY, new CompoundTag());
        return data.getCompound(KEY);
    }

    private static String norm(String station) {
        return station.trim().toLowerCase(Locale.ROOT);
    }

    /** A new timing counts for half, so the timers follow a train whose run changes but don't jump about. */
    private static int blend(int old, long now) {
        int v = (int) Math.max(0, Math.min(Integer.MAX_VALUE, now));
        return old <= 0 ? v : (old + v) / 2;
    }

    /** The train has stopped at {@code station}: the leg from where it last left is timed. */
    public static void arrived(Entity carrier, String station, long now) {
        CompoundTag t = tag(carrier);
        if (t.contains("from")) {
            CompoundTag legs = t.getCompound("legs");
            String key = t.getString("from") + ">" + norm(station);
            legs.putInt(key, blend(legs.getInt(key), now - t.getLong("start")));
            t.put("legs", legs);
        }
        t.putString("at", norm(station));
        t.putLong("arrived", now);
    }

    /** The train leaves {@code station}, stop {@code index} of its schedule, after waiting {@code waited} ticks. */
    public static void departed(Entity carrier, String station, int index, int waited, long now) {
        CompoundTag t = tag(carrier);
        CompoundTag dwell = t.getCompound("dwell");
        String key = Integer.toString(index);
        dwell.putInt(key, blend(dwell.getInt(key), waited));
        t.put("dwell", dwell);
        t.putString("from", norm(station));
        t.putLong("start", now);
        t.remove("at");
        t.remove("arrived");
    }

    /** How long the leg from {@code from} to {@code to} took (ticks), or -1 if the train hasn't run it yet. */
    public static int leg(Entity carrier, String from, String to) {
        CompoundTag legs = tag(carrier).getCompound("legs");
        String key = norm(from) + ">" + norm(to);
        return legs.contains(key) ? legs.getInt(key) : -1;
    }

    /** How long the train waits at stop {@code index} of its schedule (ticks), or -1 if not seen yet. */
    public static int dwell(Entity carrier, int index) {
        CompoundTag dwell = tag(carrier).getCompound("dwell");
        String key = Integer.toString(index);
        return dwell.contains(key) ? dwell.getInt(key) : -1;
    }

    /** The station the train last left (lower case), or null. */
    @Nullable
    public static String from(Entity carrier) {
        CompoundTag t = tag(carrier);
        return t.contains("from") ? t.getString("from") : null;
    }

    /** When the train last left a station (game time). */
    public static long start(Entity carrier) {
        return tag(carrier).getLong("start");
    }

    /** The station the train is stopped at (lower case), or null while it is on its way. */
    @Nullable
    public static String at(Entity carrier) {
        CompoundTag t = tag(carrier);
        return t.contains("at") ? t.getString("at") : null;
    }

    /** When the train stopped where it is (game time). */
    public static long arrivedAt(Entity carrier) {
        return tag(carrier).getLong("arrived");
    }
}
