package com.seaside.helper;

import java.text.SimpleDateFormat;
import java.util.Collections;
import java.util.Date;
import java.util.Locale;
import java.util.Map;
import java.util.TimeZone;

/** Formats only the helper's saved diagnostic fields; never reads device or account data. */
final class DiagnosticReport {
    private DiagnosticReport() {}

    static String format(String installedVersion, int apiLevel, Map<String, ?> saved) {
        return format(installedVersion, apiLevel, saved, TimeZone.getDefault());
    }

    static String format(String installedVersion, int apiLevel, Map<String, ?> saved, TimeZone zone) {
        Map<String, ?> data = saved == null ? Collections.emptyMap() : saved;
        StringBuilder report = new StringBuilder("Seaside Farm Helper\nInstalled app: ");
        report.append(clean(installedVersion, 100, "not available"));
        report.append("\nAndroid API: ").append(apiLevel > 0 ? Integer.toString(apiLevel) : "not available");

        report.append("\n\nLast status\nRecorded: ").append(time(data.get("at"), zone));
        report.append("\nRecorded app: ").append(text(data, "version", 100, "not recorded"));
        report.append('\n').append(text(data, "last", 4096, "No automation diagnostic recorded yet."));

        report.append("\n\nLast screen read\nRecorded: ").append(time(data.get("readAt"), zone));
        report.append("\nRecorded app: ").append(text(data, "readVersion", 100, "not recorded"));
        report.append('\n').append(text(data, "readSummary", 4096, "No screen-read details recorded yet."));
        report.append("\nTiming: ").append(text(data, "readTiming", 1024, "not recorded"));

        report.append("\n\nLast farm session\nStarted: ").append(time(data.get("traceAt"), zone));
        report.append("\nRecorded app: ").append(text(data, "traceVersion", 100, "not recorded"));
        report.append('\n').append(text(data, "trace", 8192, "No farm-session stages recorded yet."));

        report.append("\n\nLast comparable crop images\nRecorded: ").append(time(data.get("plotAt"), zone));
        report.append("\nRecorded app: ").append(text(data, "plotVersion", 100, "not recorded"));
        report.append("\nCrop: ").append(text(data, "plotName", 100, "not recorded"));
        report.append('\n').append(text(data, "plotOutcome", 1024,
            "No detailed crop comparison recorded. Check Last harvest if available."));
        if(data.containsKey("evidenceError"))report.append("\n\nSaved evidence\n").append(text(data,"evidenceError",1024,"Evidence save status unavailable."));

        report.append("\n\nThese sections may come from different attempts; compare their times. ");
        report.append("Screen recognition and a completed Android gesture do not confirm a harvest. ");
        report.append("Check the game's inventory to confirm actual progress.");
        return report.toString();
    }

    private static String text(Map<String, ?> data, String key, int limit, String fallback) {
        Object value = data.get(key);
        return clean(value instanceof String ? (String) value : null, limit, fallback);
    }

    private static String clean(String value, int limit, String fallback) {
        if (value == null) return fallback;
        String result = value.replace("\r\n", "\n").replace('\r', '\n')
            .replaceAll("[\\p{Cntrl}&&[^\\n\\t]]", "").trim();
        if (result.isEmpty()) return fallback;
        return result.length() <= limit ? result : result.substring(0, limit) + "\n[truncated]";
    }

    private static String time(Object value, TimeZone zone) {
        if (!(value instanceof Long) && !(value instanceof Integer)) return "not recorded";
        long at = ((Number) value).longValue();
        if (at <= 0 || at > 253402300799999L) return "not recorded";
        SimpleDateFormat format = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss z", Locale.ROOT);
        format.setTimeZone(zone == null ? TimeZone.getDefault() : zone);
        return format.format(new Date(at));
    }
}
