package com.careq.api.util;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

public class DateUtils {

    private static final DateTimeFormatter UTC_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss'Z'");

    public static String getCurrentUtcFormatted() {
        return LocalDateTime.now(ZoneId.of("UTC")).format(UTC_FORMATTER);
    }

    public static String formatUtc(LocalDateTime localDateTime) {
        if (localDateTime == null)
            return null;
        // Assume input is already in system zone, convert to UTC for storage if needed,
        // OR if input is already UTC-aware, just format.
        // Based on service logic, we often get ZonedDateTime from Zoom.
        // For simplicity here, we format the given LocalDateTime as-is,
        // assuming the caller has handled timezone conversion (which we will do in
        // Service).
        return localDateTime.format(UTC_FORMATTER);
    }

    // Overload for ZonedDateTime if needed, but Service handles conversion usually.

    public static String formatDuration(long seconds) {
        long hours = seconds / 3600;
        long minutes = (seconds % 3600) / 60;
        long secs = seconds % 60;
        return String.format("%02d:%02d:%02d", hours, minutes, secs);
    }
}
