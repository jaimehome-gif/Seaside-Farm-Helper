package com.seaside.helper;

import java.util.HashMap;
import java.util.Map;
import java.util.TimeZone;

public final class DiagnosticReportTest {
    private static int checks;
    private static void check(boolean condition, String message) {
        checks++;
        if (!condition) throw new AssertionError(message);
    }
    private static String format(Map<String, ?> fields) {
        return DiagnosticReport.format("3.44 (59)", 36, fields, TimeZone.getTimeZone("UTC"));
    }
    public static void main(String[] args) {
        String empty = format(null);
        check(empty.contains("Installed app: 3.44 (59)") && empty.contains("Android API: 36"), "Installed version and API must be visible");
        check(empty.contains("No automation diagnostic recorded yet.") && empty.contains("No screen-read details recorded yet.") && empty.contains("No farm-session stages recorded yet."), "Empty reports must explain missing evidence");
        check(!empty.contains("1970-") && empty.contains("Recorded: not recorded"), "Missing timestamps must not display epoch");
        check(empty.contains("do not confirm a harvest") && empty.contains("inventory"), "Report must distinguish local evidence from actual game progress");

        Map<String, Object> data = new HashMap<>();
        data.put("last", "Stopped: no stable target");
        data.put("at", 1000L);
        data.put("version", "3.43 (58)");
        data.put("readSummary", "Read 11 text lines; 3 game nodes; 1 clickable.");
        data.put("readTiming", "capture 320 ms; OCR 410 ms; matching 620 ms");
        data.put("readAt", 2000L);
        data.put("readVersion", "3.43 (58)");
        data.put("trace", "Started foreground farm session\nStopped: no stable target");
        data.put("traceAt", 3000L);
        data.put("traceVersion", "3.42 (57)");
        data.put("plotAt", 4000L);
        data.put("plotVersion", "3.45");
        data.put("plotName", "wheat");
        data.put("plotOutcome", "The ready crop reference still matches at the tapped position.");
        data.put("plotPair", "private image data must not be included");
        data.put("unrelatedAccountValue", "must not be included");
        String report = format(data);
        check(report.contains("Last status\nRecorded: 1970-01-01 00:00:01 UTC\nRecorded app: 3.43 (58)"), "Status retains its own date and version");
        check(report.contains("Last screen read\nRecorded: 1970-01-01 00:00:02 UTC\nRecorded app: 3.43 (58)"), "Read retains its own date and version");
        check(report.contains("Last farm session\nStarted: 1970-01-01 00:00:03 UTC\nRecorded app: 3.42 (57)"), "Session retains its own date and version");
        check(report.contains("capture 320 ms; OCR 410 ms; matching 620 ms") && report.contains("Read 11 text lines"), "Timings and screen result are retained");
        check(!report.contains("must not be included"), "Only allowlisted diagnostic fields may be copied");
        check(report.contains("different attempts; compare their times"), "Separate observations must not be presented as one run");
        check(report.contains("Last comparable crop images\nRecorded: 1970-01-01 00:00:04 UTC\nRecorded app: 3.45"), "Crop comparison retains its own date and version");
        check(report.contains("Crop: wheat\nThe ready crop reference still matches"), "Copy report explains the actual crop comparison");
        check(!report.contains("private image data"), "Images must not be copied with diagnostic text");
        data.put("evidenceError", "Last capture pair could not be saved: IOException");
        check(format(data).contains("Saved evidence\nLast capture pair could not be saved: IOException"), "An unavailable evidence export must have a visible reason");
        data.remove("evidenceError");

        Map<String, Object> evidence = new HashMap<>();
        evidence.put("traceSession", "current-session");
        check(!DiagnosticReport.evidenceIsCurrent(evidence)
                && format(evidence).contains("No saved game capture is linked to this farm session"),
            "a session with no successful reads never claims fresh saved images");
        evidence.put("evidenceSession", "previous-session");evidence.put("evidenceFrames", 2);
        check(!DiagnosticReport.evidenceIsCurrent(evidence)
                && DiagnosticReport.evidenceSummary(evidence).contains("earlier or unidentified farm session")
                && DiagnosticReport.evidenceSummary(evidence).contains("Copy report"),
            "previous evidence remains explicitly distinct from the current failed attempt");
        check(DiagnosticReport.evidenceSummary(null).contains("unidentified"),
            "legacy images without session tags are never represented as current");
        evidence.put("evidenceSession", "current-session");evidence.put("evidenceFrames", 1);
        check(DiagnosticReport.evidenceIsCurrent(evidence)
                && DiagnosticReport.evidenceSummary(evidence).contains("one game screenshot")
                && DiagnosticReport.evidenceSummary(evidence).contains("No farming action was sent")
                && DiagnosticReport.evidenceSummary(evidence).contains("not a before/after comparison"),
            "one-read failure has an honest usable export explanation");
        check(!format(evidence).contains("current-session") && !format(evidence).contains("previous-session"),
            "local correlation IDs are not included in shared reports");
        evidence.put("traceAt", 1L);evidence.put("evidenceFrames", 2);
        check(DiagnosticReport.evidenceIsCurrent(evidence)
                && DiagnosticReport.evidenceSummary(evidence).contains("two game screenshots")
                && !DiagnosticReport.evidenceSummary(evidence).contains("No farming action was sent"),
            "pair labels survive wall-clock adjustments without assuming no action");
        evidence.put("evidenceFrames", "1");
        check(DiagnosticReport.evidenceSummary(evidence).contains("capture count is unavailable"),
            "malformed capture count cannot assert a no-action single frame");
        evidence.remove("evidenceSession");evidence.remove("evidenceFrames");
        check(!DiagnosticReport.evidenceIsCurrent(evidence)
                && format(evidence).contains("No saved game capture is linked"),
            "cleared metadata cannot leave a current-evidence claim");

        data.put("last", 42);
        data.put("at", "bad timestamp");
        data.put("readSummary", " \u0000\r\n ");
        data.put("readAt", -1L);
        data.put("trace", new Object());
        data.put("traceAt", Long.MAX_VALUE);
        data.put("readTiming", false);
        data.put("version", null);
        data.put("plotAt", Long.MAX_VALUE);
        data.put("plotVersion", 45);
        data.put("plotName", false);
        data.put("plotOutcome", new Object());
        report = format(data);
        check(report.contains("No automation diagnostic recorded yet.") && report.contains("Recorded app: not recorded"), "Malformed status fields must be harmless");
        check(report.contains("No screen-read details recorded yet.") && report.contains("Timing: not recorded"), "Malformed read fields must be harmless");
        check(report.contains("No farm-session stages recorded yet.") && report.contains("Started: not recorded") && !report.contains("1970-"), "Malformed dates must not leak into other sections");
        check(report.contains("No detailed crop comparison recorded.") && report.contains("Crop: not recorded"), "Malformed crop comparison fields must be harmless");
        data.put("trace", "x".repeat(10000));
        report = format(data);
        check(report.contains("[truncated]") && report.length() < 10000, "Oversized diagnostics must stay bounded");
        data.put("last", "Stage\u0000\u0007\r\nDone");
        report = format(data);
        check(report.contains("Stage\nDone") && !report.contains("\u0000") && !report.contains("\u0007"), "Control characters must be removed while preserving lines");
        String unknown = DiagnosticReport.format(null, -1, null);
        check(unknown.contains("Installed app: not available") && unknown.contains("Android API: not available"), "Unavailable current metadata must be explicit");
        System.out.println(checks + " diagnostic report assertions passed");
    }
}
