package dev.travelboy.travelersrailways.stock;

import dev.travelboy.travelersrailways.block.SignWood;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/**
 * How a ready-made vehicle looks, packed in one int (0 is the standard look):
 * <ul>
 *   <li>bits 0-1: copper stage of a locomotive boiler (copper, exposed, weathered, oxidized)</li>
 *   <li>bits 2-6: coach cushions (0 red, 1-16 a dye colour, 17 no cushions: bare wooden benches)</li>
 *   <li>bits 7-10: coach panels (0 standard, 1-11 a wood)</li>
 * </ul>
 */
public final class StockStyle {
    private StockStyle() {}

    public static final String[] STAGES = {"", "exposed", "weathered", "oxidized"};
    public static final int NO_CUSHIONS = 17;

    public static int copper(int style) { return style & 3; }
    public static int cushion(int style) { return (style >> 2) & 31; }
    public static int wood(int style) { return (style >> 7) & 15; }

    public static int withCopper(int style, int stage) { return (style & ~3) | (stage & 3); }
    public static int withCushion(int style, int c) { return (style & ~(31 << 2)) | ((c & 31) << 2); }
    public static int withWood(int style, int w) { return (style & ~(15 << 7)) | ((w & 15) << 7); }

    /** The panel wood of a coach, or null for the standard panels. */
    public static SignWood woodOf(int style) {
        int w = wood(style);
        return w >= 1 && w <= SignWood.values().length ? SignWood.values()[w - 1] : null;
    }

    /** Cushion colour as 0xRRGGBB (red unless dyed). */
    public static int cushionColor(int style) {
        int c = cushion(style);
        DyeColor dye = c >= 1 && c <= 16 ? DyeColor.byId(c - 1) : DyeColor.RED;
        float[] c3 = dye.getTextureDiffuseColors();
        return ((int) (c3[0] * 255) << 16) | ((int) (c3[1] * 255) << 8) | (int) (c3[2] * 255);
    }

    public static int get(ItemStack stack) {
        var tag = stack.getTag();
        return tag == null ? 0 : tag.getInt("Style");
    }

    /** The standard look is stored as nothing, so plain vehicles still stack with older ones. */
    public static ItemStack set(ItemStack stack, int style) {
        if (style == 0) {
            if (stack.getTag() != null) {
                stack.getTag().remove("Style");
                if (stack.getTag().isEmpty()) stack.setTag(null);
            }
        } else stack.getOrCreateTag().putInt("Style", style);
        return stack;
    }

    public static void tooltip(int style, StockKind kind, List<Component> out) {
        if (kind == StockKind.STEAM_LOCOMOTIVE && copper(style) > 0)
            out.add(Component.translatable("travelersrailways.style.copper." + STAGES[copper(style)]).withStyle(ChatFormatting.GRAY));
        if (kind == StockKind.PASSENGER_COACH) {
            SignWood w = woodOf(style);
            if (w != null) out.add(Component.translatable("travelersrailways.style.panels", Component.translatable(w.translationKey())).withStyle(ChatFormatting.GRAY));
            int c = cushion(style);
            if (c == NO_CUSHIONS) out.add(Component.translatable("travelersrailways.style.bare_benches").withStyle(ChatFormatting.GRAY));
            else if (c >= 1 && c <= 16)
                out.add(Component.translatable("travelersrailways.style.cushions", Component.translatable("color.minecraft." + DyeColor.byId(c - 1).getName())).withStyle(ChatFormatting.GRAY));
        }
    }
}
