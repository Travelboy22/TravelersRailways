package dev.travelboy.travelersrailways.client;

import dev.travelboy.travelersrailways.schedule.Schedule;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;

/** Client-only entry points, called from common code only when running on the client. */
public final class ClientHooks {
    private ClientHooks() {}

    public static void openStationScreen(BlockPos pos, String name) {
        Minecraft.getInstance().setScreen(new StationScreen(pos, name));
    }

    public static void openScheduleScreen(InteractionHand hand, Schedule schedule) {
        Minecraft.getInstance().setScreen(new ScheduleScreen(hand, schedule));
    }

    /** Sends the curve the preview currently shows (if it can be built) to the server. */
    public static void placePreviewedCurve() {
        var plan = CurvePreview.current();
        if (plan == null || plan.problem() != null || plan.target() == null) return;
        dev.travelboy.travelersrailways.network.ModNetwork.CHANNEL.sendToServer(
            new dev.travelboy.travelersrailways.network.ModNetwork.PlaceCurve(plan.target().pos(), plan.target().dir().name()));
    }
}
