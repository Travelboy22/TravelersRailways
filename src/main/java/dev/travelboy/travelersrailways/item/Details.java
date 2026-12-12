package dev.travelboy.travelersrailways.item;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;

import java.util.List;

/** Item tooltips stay short: the longer explanation only shows while Shift is held. */
public final class Details {
    private Details() {}

    /** Whether Shift is held; set by the client (always false on a server). */
    public static java.util.function.BooleanSupplier shiftDown = () -> false;

    /** Adds {@code details} if Shift is held, otherwise a single "Hold Shift for details" line. */
    public static void add(List<Component> tooltip, List<Component> details) {
        if (details.isEmpty()) return;
        if (shiftDown.getAsBoolean()) tooltip.addAll(details);
        else tooltip.add(Component.translatable("travelersrailways.tooltip.hold_shift",
            Component.translatable("travelersrailways.tooltip.shift").withStyle(ChatFormatting.GRAY)).withStyle(ChatFormatting.DARK_GRAY));
    }

    public static void add(List<Component> tooltip, Component... details) {
        add(tooltip, List.of(details));
    }
}
