package dev.travelboy.travelersrailways.schedule;

import java.util.Locale;
import java.util.regex.Pattern;

/** Station name matching: case-insensitive, with * as a wildcard (like Create). */
public final class StationNames {
    private StationNames() {}

    public static final int MAX_LENGTH = 48;

    public static boolean matches(String pattern, String name) {
        if (pattern == null || name == null || pattern.isEmpty() || name.isEmpty()) return false;
        if (pattern.indexOf('*') < 0) return pattern.equalsIgnoreCase(name.trim());
        StringBuilder regex = new StringBuilder();
        for (String part : pattern.split("\\*", -1)) {
            if (regex.length() > 0 || pattern.startsWith("*")) regex.append(".*");
            regex.append(Pattern.quote(part.toLowerCase(Locale.ROOT)));
        }
        if (pattern.endsWith("*")) regex.append(".*");
        return Pattern.matches(regex.toString(), name.trim().toLowerCase(Locale.ROOT));
    }

    public static String clean(String name) {
        String s = name == null ? "" : name.replaceAll("[\\p{Cntrl}]", "").trim();
        return s.length() > MAX_LENGTH ? s.substring(0, MAX_LENGTH) : s;
    }
}
