package com.intruderalerts.client;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/**
 * Mapping-agnostic text helpers for showing sighting history in the intruder screen
 * (timestamps, compact durations, short dimension names), shared by both eras.
 */
public final class HistoryFormat {
    private static final DateTimeFormatter TIME_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private HistoryFormat() {
    }

    public static String time(long epochMillis) {
        return TIME_FORMATTER.format(Instant.ofEpochMilli(epochMillis).atZone(ZoneId.systemDefault()));
    }

    /** Two most significant units, e.g. "45s", "4m 12s", "2h 5m", "3d 4h". */
    public static String duration(long millis) {
        long seconds = Math.max(0, millis / 1000);
        long days = seconds / 86400;
        long hours = seconds % 86400 / 3600;
        long minutes = seconds % 3600 / 60;
        long secs = seconds % 60;
        if (days > 0) {
            return days + "d " + hours + "h";
        }
        if (hours > 0) {
            return hours + "h " + minutes + "m";
        }
        if (minutes > 0) {
            return minutes + "m " + secs + "s";
        }
        return secs + "s";
    }

    /** "minecraft:the_nether" -> "the_nether"; modded namespaces are kept. */
    public static String dimension(String dimension) {
        if (dimension == null) {
            return "?";
        }
        return dimension.startsWith("minecraft:") ? dimension.substring("minecraft:".length()) : dimension;
    }

    public static String coords(double x, double y, double z, String dimension) {
        return String.format(Locale.ROOT, "%.0f, %.0f, %.0f (%s)", x, y, z, dimension(dimension));
    }

    public static boolean matchesFilter(HistoryManager.HistoryEntry entry, String filter) {
        if (filter == null || filter.isBlank()) {
            return true;
        }
        String needle = filter.trim().toLowerCase(Locale.ROOT);
        return (entry.name != null && entry.name.toLowerCase(Locale.ROOT).contains(needle))
                || (entry.uuid != null && entry.uuid.toLowerCase(Locale.ROOT).startsWith(needle));
    }
}
