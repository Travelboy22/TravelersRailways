package dev.travelboy.travelersrailways.config;

import net.minecraftforge.common.ForgeConfigSpec;

/** {@code config/travelersrailways-client.toml}: how trains look, for each player on their own computer. */
public final class RailClientConfig {
    private RailClientConfig() {}

    public static final ForgeConfigSpec SPEC;
    public static final ForgeConfigSpec.DoubleValue WHEEL_DETAIL_DISTANCE;
    public static final ForgeConfigSpec.DoubleValue WHEEL_HIDE_DISTANCE;
    public static final ForgeConfigSpec.BooleanValue SMOKE;

    static {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();
        b.push("trains");
        WHEEL_DETAIL_DISTANCE = b.comment("Within this distance (blocks) train wheels are drawn with full depth; further away with a lighter model. Default 12.")
            .defineInRange("wheelDetailDistance", 12.0, 0.0, 256.0);
        WHEEL_HIDE_DISTANCE = b.comment("Beyond this distance (blocks) wheels and connecting rods are not drawn at all. Default 48.")
            .defineInRange("wheelHideDistance", 48.0, 0.0, 512.0);
        SMOKE = b.comment("Steam locomotives puff smoke from their chimney while running. Default true.")
            .define("smoke", true);
        b.pop();
        SPEC = b.build();
    }
}
