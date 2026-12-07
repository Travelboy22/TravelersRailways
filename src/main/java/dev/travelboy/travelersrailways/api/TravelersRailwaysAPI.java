package dev.travelboy.travelersrailways.api;

import net.minecraft.resources.ResourceLocation;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import dev.travelboy.travelersrailways.block.StationBlockEntity;
import dev.travelboy.travelersrailways.init.ModItems;
import dev.travelboy.travelersrailways.item.ScheduleItem;
import dev.travelboy.travelersrailways.rail.RailNetwork;
import dev.travelboy.travelersrailways.schedule.Schedule;
import dev.travelboy.travelersrailways.schedule.ScheduleEntry;
import dev.travelboy.travelersrailways.schedule.TrainState;
import dev.travelboy.travelersrailways.train.Trains;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.vehicle.AbstractMinecart;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.*;

/**
 * Static API for scripts and other mods. In KubeJS it is available as {@code TravelersRailways}.
 * <p>Schedules can be given as a JSON string, or as plain JS objects/arrays, e.g.
 * {@code [{station: 'Mine', conditions: [{type: 'cargo_full'}]}, {station: 'Smeltery', conditions: [{type: 'time', seconds: 10}]}]}.
 * Condition types: time, cargo_full, cargo_empty, cargo_idle, redstone_on, redstone_off, station_occupied,
 * station_free, custom (use "ticks" or "seconds" for time/cargo_idle, "text" for station names and custom ids).
 */
public final class TravelersRailwaysAPI {
    private TravelersRailwaysAPI() {}

    private static final Gson GSON = new Gson();

    // ---------------------------------------------------------------- settings

    /** Overrides a config value at runtime (see RailSettings.KEYS). */
    public static void setSetting(String key, Number value) {
        RailSettings.set(key, value);
    }

    public static Number getSetting(String key) {
        return RailSettings.get(key);
    }

    public static void resetSetting(String key) {
        RailSettings.reset(key);
    }

    public static void resetSettings() {
        RailSettings.resetAll();
    }

    public static Set<String> getSettingKeys() {
        return RailSettings.KEYS;
    }

    // ---------------------------------------------------------------- schedules

    // ------------------------------------------------------------------ rail types

    /**
     * The rail type with this id (e.g. {@code "minecraft:rail"}, {@code "kubejs:copper_rail"}), or null. Its
     * fields can be changed from server scripts (undone on /reload), e.g. {@code railType("minecraft:rail").curveMinRadius = 5}.
     */
    @Nullable
    public static RailType railType(String id) {
        ResourceLocation rl = ResourceLocation.tryParse(id);
        return rl == null ? null : RailTypes.get(rl);
    }

    /** Ids of all rail types. */
    public static List<String> railTypes() {
        return RailTypes.all().stream().map(t -> t.id.toString()).toList();
    }

    public static Schedule parseSchedule(Object schedule) {
        if (schedule instanceof Schedule s) return s;
        if (schedule instanceof CharSequence cs) return Schedule.fromJson(cs.toString());
        return Schedule.fromJson(toJson(schedule));
    }

    /** Gives the cart's train a schedule (replacing any schedule on its cars). Null or empty removes it. */
    public static void setSchedule(Entity cart, @Nullable Object schedule) {
        if (!(cart instanceof AbstractMinecart m)) throw new IllegalArgumentException("Not a minecart: " + cart);
        for (AbstractMinecart c : Trains.cars(m)) TrainState.apply(c, null);
        if (schedule != null) TrainState.apply(m, parseSchedule(schedule));
    }

    public static void clearSchedule(Entity cart) {
        setSchedule(cart, null);
    }

    /** The train's schedule as a JSON string, or null. */
    @Nullable
    public static String getSchedule(Entity cart) {
        TrainState s = state(cart);
        return s == null ? null : s.schedule().toJson().toString();
    }

    public static boolean hasSchedule(Entity cart) {
        return state(cart) != null;
    }

    /** Name of the station the train is heading to (or waiting at), or null. */
    @Nullable
    public static String getCurrentStop(Entity cart) {
        TrainState s = state(cart);
        ScheduleEntry e = s == null ? null : s.current();
        return e == null ? null : e.station();
    }

    public static int getCurrentStopIndex(Entity cart) {
        TrainState s = state(cart);
        return s == null ? -1 : s.index();
    }

    /** Jumps to another stop of the schedule (0-based). */
    public static void setCurrentStopIndex(Entity cart, int index) {
        TrainState s = state(cart);
        if (s != null) s.setIndex(index);
    }

    /** A Schedule item with this schedule written on it. */
    public static ItemStack scheduleItem(Object schedule) {
        ItemStack stack = new ItemStack(ModItems.SCHEDULE.get());
        ScheduleItem.set(stack, parseSchedule(schedule));
        return stack;
    }

    @Nullable
    private static TrainState state(Entity cart) {
        return cart instanceof AbstractMinecart m ? Trains.state(m) : null;
    }

    // ---------------------------------------------------------------- trains

    /** All cars of the cart's train (linked Little Logistics / Railcraft cars, or just the cart). */
    public static List<AbstractMinecart> getTrainCars(Entity cart) {
        return cart instanceof AbstractMinecart m ? Trains.cars(m) : List.of();
    }

    @Nullable
    public static UUID getTrainId(Entity cart) {
        return cart instanceof AbstractMinecart m ? Trains.trainId(m) : null;
    }

    // ---------------------------------------------------------------- stations and network

    /** Loaded station rails: list of {name, x, y, z, occupied}. */
    public static List<Map<String, Object>> getStations(Level level) {
        List<Map<String, Object>> out = new ArrayList<>();
        for (StationBlockEntity be : StationBlockEntity.loaded(level)) {
            Map<String, Object> m = new LinkedHashMap<>();
            BlockPos p = be.getBlockPos();
            m.put("name", be.getStationName());
            m.put("x", p.getX());
            m.put("y", p.getY());
            m.put("z", p.getZ());
            m.put("occupied", be.isHolding());
            out.add(m);
        }
        return out;
    }

    public static void setStationName(Level level, BlockPos pos, String name) {
        if (level.getBlockEntity(pos) instanceof StationBlockEntity be) be.setStationName(name);
    }

    @Nullable
    public static String getStationName(Level level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof StationBlockEntity be ? be.getStationName() : null;
    }

    /** The exit a junction would choose for a train entering from {@code enteredFrom} heading to {@code station}, or null. */
    @Nullable
    public static Direction findRoute(Level level, BlockPos junction, Direction enteredFrom, String station) {
        return RailNetwork.get(level).route(junction, enteredFrom, station).orElse(null);
    }

    /** Forgets all cached paths (they are rebuilt on demand). */
    public static void rebuildNetwork(Level level) {
        RailNetwork.get(level).invalidate();
    }

    // ---------------------------------------------------------------- JS value conversion

    static JsonElement toJson(@Nullable Object o) {
        if (o == null) return JsonNull.INSTANCE;
        if (o instanceof JsonElement j) return j;
        if (o instanceof CharSequence s) {
            String str = s.toString().trim();
            if (str.startsWith("{") || str.startsWith("[")) return JsonParser.parseString(str);
            return new JsonPrimitive(str);
        }
        if (o instanceof Number n) return new JsonPrimitive(n);
        if (o instanceof Boolean b) return new JsonPrimitive(b);
        if (o instanceof Map<?, ?> map) {
            JsonObject obj = new JsonObject();
            for (Map.Entry<?, ?> e : map.entrySet()) obj.add(String.valueOf(e.getKey()), toJson(e.getValue()));
            return obj;
        }
        if (o instanceof Iterable<?> it) {
            JsonArray arr = new JsonArray();
            for (Object x : it) arr.add(toJson(x));
            return arr;
        }
        if (o.getClass().isArray() && o instanceof Object[] array) {
            JsonArray arr = new JsonArray();
            for (Object x : array) arr.add(toJson(x));
            return arr;
        }
        return GSON.toJsonTree(o);
    }

    // ------------------------------------------------------------------ Traveler's Railways trains

    /** The name players gave the train of this car with a name tag ("" if none, or for other mods' carts). */
    public static String getTrainName(Entity cart) {
        dev.travelboy.travelersrailways.stock.Train t = cart instanceof dev.travelboy.travelersrailways.stock.TrainCar c ? c.train() : null;
        return t == null ? "" : t.name();
    }

    /** Names the train of this car (Traveler's Railways trains only). */
    public static void setTrainName(Entity cart, String name) {
        if (cart instanceof dev.travelboy.travelersrailways.stock.TrainCar c && c.train() != null) c.train().setName(name);
    }

    /** Speed of the train of this car in blocks per tick (0 for other mods' carts). */
    public static double getTrainSpeed(Entity cart) {
        dev.travelboy.travelersrailways.stock.Train t = cart instanceof dev.travelboy.travelersrailways.stock.TrainCar c ? c.train() : null;
        return t == null ? 0 : t.speed();
    }
}
