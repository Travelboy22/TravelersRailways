package dev.travelboy.vanillarailways.api;

import dev.travelboy.vanillarailways.config.RailConfig;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;

/**
 * Effective settings: values from {@code config/vanillarailways-common.toml}, unless a script (KubeJS) or another mod
 * overrode them at runtime with {@link #set(String, Number)}. Overrides are cleared on server stop; KubeJS server
 * scripts set them again on every load and /reload.
 */
public final class RailSettings {
    private RailSettings() {}

    public static final Set<String> KEYS = Set.of(
        "departSpeed", "maxEdgeLength", "maxRouteJunctions", "junctionPenalty", "maxSectionSize",
        "reservationTicks", "trainMemoryTicks", "departGraceTicks", "signalUpdateInterval",
        "curveMinRadius", "curveMaxSlope", "curveMaxLength");

    private static final Map<String, Number> OVERRIDES = new HashMap<>();

    public static synchronized void set(String key, Number value) {
        if (!KEYS.contains(key)) throw new IllegalArgumentException("Unknown Vanilla Railways setting '" + key + "'. Known: " + KEYS);
        OVERRIDES.put(key, value);
    }

    public static synchronized void reset(String key) {
        OVERRIDES.remove(key);
    }

    public static synchronized void resetAll() {
        OVERRIDES.clear();
    }

    public static synchronized Number get(String key) {
        Number n = OVERRIDES.get(key);
        if (n != null) return n;
        return switch (key) {
            case "departSpeed" -> RailConfig.DEPART_SPEED.get();
            case "maxEdgeLength" -> RailConfig.MAX_EDGE_LENGTH.get();
            case "maxRouteJunctions" -> RailConfig.MAX_ROUTE_JUNCTIONS.get();
            case "junctionPenalty" -> RailConfig.JUNCTION_PENALTY.get();
            case "maxSectionSize" -> RailConfig.MAX_SECTION_SIZE.get();
            case "reservationTicks" -> RailConfig.RESERVATION_TICKS.get();
            case "trainMemoryTicks" -> RailConfig.TRAIN_MEMORY_TICKS.get();
            case "departGraceTicks" -> RailConfig.DEPART_GRACE_TICKS.get();
            case "signalUpdateInterval" -> RailConfig.SIGNAL_UPDATE_INTERVAL.get();
            case "curveMinRadius" -> RailConfig.CURVE_MIN_RADIUS.get();
            case "curveMaxSlope" -> RailConfig.CURVE_MAX_SLOPE.get();
            case "curveMaxLength" -> RailConfig.CURVE_MAX_LENGTH.get();
            default -> throw new IllegalArgumentException("Unknown Vanilla Railways setting '" + key + "'");
        };
    }

    private static int i(String key) {
        try {
            return get(key).intValue();
        } catch (IllegalStateException notLoaded) {
            return RailConfig.defaultInt(key);
        }
    }

    public static double departSpeed() {
        try {
            return get("departSpeed").doubleValue();
        } catch (IllegalStateException notLoaded) {
            return 0.4;
        }
    }

    public static int maxEdgeLength() { return i("maxEdgeLength"); }
    public static int maxRouteJunctions() { return i("maxRouteJunctions"); }
    public static int junctionPenalty() { return i("junctionPenalty"); }
    public static int maxSectionSize() { return i("maxSectionSize"); }
    public static int reservationTicks() { return i("reservationTicks"); }
    public static int trainMemoryTicks() { return i("trainMemoryTicks"); }
    public static int departGraceTicks() { return i("departGraceTicks"); }
    public static double curveMinRadius() {
        try {
            return get("curveMinRadius").doubleValue();
        } catch (IllegalStateException notLoaded) {
            return 7.0;
        }
    }

    public static double curveMaxSlope() {
        try {
            return get("curveMaxSlope").doubleValue();
        } catch (IllegalStateException notLoaded) {
            return 0.5;
        }
    }

    public static int curveMaxLength() { return i("curveMaxLength"); }
    public static int signalUpdateInterval() { return Math.max(1, i("signalUpdateInterval")); }
}
