package dev.travelboy.vanillarailways.config;

import net.minecraftforge.common.ForgeConfigSpec;

/** {@code config/vanillarailways-common.toml}. Every value can also be overridden at runtime (see RailSettings). */
public final class RailConfig {
    private RailConfig() {}

    public static final ForgeConfigSpec SPEC;
    public static final ForgeConfigSpec.DoubleValue DEPART_SPEED;
    public static final ForgeConfigSpec.IntValue MAX_EDGE_LENGTH;
    public static final ForgeConfigSpec.IntValue MAX_ROUTE_JUNCTIONS;
    public static final ForgeConfigSpec.IntValue JUNCTION_PENALTY;
    public static final ForgeConfigSpec.IntValue MAX_SECTION_SIZE;
    public static final ForgeConfigSpec.IntValue RESERVATION_TICKS;
    public static final ForgeConfigSpec.IntValue TRAIN_MEMORY_TICKS;
    public static final ForgeConfigSpec.IntValue DEPART_GRACE_TICKS;
    public static final ForgeConfigSpec.IntValue SIGNAL_UPDATE_INTERVAL;
    public static final ForgeConfigSpec.DoubleValue CURVE_MIN_RADIUS;
    public static final ForgeConfigSpec.DoubleValue CURVE_MAX_SLOPE;
    public static final ForgeConfigSpec.IntValue CURVE_MAX_LENGTH;
    public static final ForgeConfigSpec.DoubleValue TRAIN_TOP_SPEED;
    public static final ForgeConfigSpec.DoubleValue TRAIN_ACCELERATION;
    public static final ForgeConfigSpec.DoubleValue STEAM_ACCELERATION;
    public static final ForgeConfigSpec.DoubleValue TRAIN_BRAKING;
    public static final ForgeConfigSpec.IntValue TRAIN_MAX_LENGTH;
    public static final ForgeConfigSpec.BooleanValue TRAINS_LOAD_CHUNKS;

    static {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();
        b.push("trains");
        DEPART_SPEED = b.comment("Speed (blocks per tick) given to unpowered carts when they leave a station or signal. Locomotives use their own power.")
            .defineInRange("departSpeed", 0.4, 0.0, 2.0);
        DEPART_GRACE_TICKS = b.comment("After leaving a station, a train ignores that same station rail for this many ticks after its last car was seen on it.")
            .defineInRange("departGraceTicks", 40, 1, 1200);
        b.pop();
        b.push("routing");
        MAX_EDGE_LENGTH = b.comment("Longest stretch of rail (in blocks) followed between two junctions.")
            .defineInRange("maxEdgeLength", 8192, 16, 1_000_000);
        MAX_ROUTE_JUNCTIONS = b.comment("Most junctions looked at when searching a route.")
            .defineInRange("maxRouteJunctions", 2048, 1, 1_000_000);
        JUNCTION_PENALTY = b.comment("Extra cost (in blocks) for every junction on a route, so simpler routes win ties.")
            .defineInRange("junctionPenalty", 4, 0, 10_000);
        TRAIN_MEMORY_TICKS = b.comment("How long a junction remembers which way a train went, so the following cars take the same way.")
            .defineInRange("trainMemoryTicks", 12000, 20, 1_000_000);
        b.pop();
        b.push("signals");
        MAX_SECTION_SIZE = b.comment("Most rail blocks in one signal section.")
            .defineInRange("maxSectionSize", 4096, 1, 1_000_000);
        RESERVATION_TICKS = b.comment("How long a section stays reserved for a train that was just let through a signal (until its cars are inside).")
            .defineInRange("reservationTicks", 60, 1, 1200);
        SIGNAL_UPDATE_INTERVAL = b.comment("Ticks between updates of a signal's red/green look and comparator output.")
            .defineInRange("signalUpdateInterval", 10, 1, 200);
        b.pop();
        b.push("curves");
        CURVE_MIN_RADIUS = b.comment("Smallest radius (in blocks) of a curve piece.")
            .defineInRange("minRadius", 7.0, 1.0, 1000.0);
        CURVE_MAX_SLOPE = b.comment("Steepest gradient on a curve piece (blocks up per block across). Vanilla slopes are 1.0.")
            .defineInRange("maxSlope", 0.5, 0.05, 1.0);
        CURVE_MAX_LENGTH = b.comment("Longest single curve piece, in blocks.")
            .defineInRange("maxLength", 32, 2, 256);
        b.pop();
        b.push("rollingStock");
        TRAIN_TOP_SPEED = b.comment("Top speed of Vanilla Railways trains (steam locomotives and built trains), in blocks per tick. The rail's own top speed also applies (vanilla rail: 0.4).")
            .defineInRange("topSpeed", 0.4, 0.05, 2.0);
        TRAIN_ACCELERATION = b.comment("How fast built trains (with Train Controls) speed up, in blocks per tick per tick.")
            .defineInRange("acceleration", 0.005, 0.0005, 0.1);
        STEAM_ACCELERATION = b.comment("How fast steam locomotives speed up, in blocks per tick per tick.")
            .defineInRange("steamAcceleration", 0.004, 0.0005, 0.1);
        TRAIN_BRAKING = b.comment("How fast trains slow down when braking, in blocks per tick per tick.")
            .defineInRange("braking", 0.01, 0.001, 0.2);
        TRAIN_MAX_LENGTH = b.comment("Most Train Frames (cars) in one built train.")
            .defineInRange("maxBuiltLength", 32, 1, 256);
        TRAINS_LOAD_CHUNKS = b.comment("Keep the chunks around running trains loaded, so scheduled trains keep going when no player is near.")
            .define("loadChunks", true);
        b.pop();
        SPEC = b.build();
    }

    public static int defaultInt(String key) {
        return switch (key) {
            case "maxEdgeLength" -> 8192;
            case "maxRouteJunctions" -> 2048;
            case "junctionPenalty" -> 4;
            case "maxSectionSize" -> 4096;
            case "reservationTicks" -> 60;
            case "trainMemoryTicks" -> 12000;
            case "departGraceTicks" -> 40;
            case "signalUpdateInterval" -> 10;
            case "curveMaxLength" -> 32;
            case "trainMaxLength" -> 32;
            default -> 0;
        };
    }
}
