package dev.travelboy.travelersrailways.rail;

import dev.travelboy.travelersrailways.api.RailType;
import dev.travelboy.travelersrailways.api.RailTypes;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.List;

/** What a player needs to know about a kind of rail: how tight it curves, how steep it climbs, how fast it runs. */
public final class RailTypeInfo {
    private RailTypeInfo() {}

    /** Every rail type whose block exists in this game, in the order they were added. */
    public static List<RailType> known() {
        List<RailType> out = new ArrayList<>();
        for (RailType t : RailTypes.all()) if (t.block() != net.minecraft.world.level.block.Blocks.AIR) out.add(t);
        return out;
    }

    public static String name(RailType t) {
        ItemStack stack = new ItemStack(t.block().asItem() == Items.AIR ? t.item() : t.block().asItem());
        return stack.getHoverName().getString();
    }

    static String num(double v) {
        return Math.abs(v - Math.rint(v)) < 0.05 ? String.valueOf((int) Math.rint(v)) : String.format(java.util.Locale.ROOT, "%.1f", v);
    }

    public static int radius(RailType t) {
        return (int) Math.ceil(t.minRadius() - 1.0E-6);
    }

    /** Blocks per second on curve pieces. */
    public static String speed(RailType t) {
        return num(t.maxSpeed * 20);
    }

    /** "1 in N": blocks across for every block up. */
    public static String climb(RailType t) {
        return num(1 / Math.max(1.0E-3, t.maxSlope()));
    }

    /** Tooltip lines for a rail item. */
    public static List<Component> tooltip(RailType t) {
        List<Component> lines = new ArrayList<>();
        if (!t.curves) {
            lines.add(Component.translatable("travelersrailways.railinfo.no_curves").withStyle(ChatFormatting.GRAY));
            return lines;
        }
        lines.add(Component.translatable("travelersrailways.railinfo.radius", radius(t)).withStyle(ChatFormatting.GRAY));
        lines.add((t.slopes ? Component.translatable("travelersrailways.railinfo.slope", climb(t))
            : Component.translatable("travelersrailways.railinfo.level")).withStyle(ChatFormatting.GRAY));
        lines.add(Component.translatable("travelersrailways.railinfo.speed", speed(t)).withStyle(ChatFormatting.GRAY));
        if (t.acceleration > 0) lines.add(Component.translatable("travelersrailways.railinfo.pushes").withStyle(ChatFormatting.GRAY));
        return lines;
    }

    /** A short block of Patchouli text for one rail type, used by the handbook's rail list. */
    public static String bookText(RailType t) {
        StringBuilder sb = new StringBuilder("$(l)").append(name(t)).append("$()$(br)");
        if (!t.curves) return sb.append(Component.translatable("travelersrailways.railinfo.book_straight").getString()).toString();
        sb.append(Component.translatable("travelersrailways.railinfo.book_curve", radius(t), speed(t)).getString()).append("$(br)");
        sb.append(t.slopes ? Component.translatable("travelersrailways.railinfo.book_climb", climb(t), t.maxLength()).getString()
            : Component.translatable("travelersrailways.railinfo.book_level", t.maxLength()).getString());
        if (t.acceleration > 0) sb.append("$(br)").append(Component.translatable("travelersrailways.railinfo.pushes").getString());
        return sb.toString();
    }
}
