package com.seaside.helper;

public final class ScreenReadCycleTest {
    private static void check(boolean pass, String message) {
        if (!pass) throw new AssertionError(message);
    }

    public static void main(String[] args) {
        ScreenReadCycle read = new ScreenReadCycle(100, 2400, 1080, 1);
        check(read.frameAgeMillis(100) == Long.MAX_VALUE, "unrequested frame has no age");
        check(!read.frameFresh(100, 5000), "unrequested frame cannot be fresh");
        check(!read.captureRequested(99), "capture request cannot predate read or use another clock");
        check(read.captureRequested(200), "capture request records monotonic origin");
        check(!read.captureRequested(400), "a later request cannot refresh an old frame's timestamp");
        check(!read.frameFresh(400, 5000), "an undelivered capture cannot be fresh");
        check(!read.advance(ScreenReadCycle.Stage.MATCHING, 110), "cannot skip capture/text handoff");
        check(read.advance(ScreenReadCycle.Stage.TEXT, 450), "capture completed");
        check(read.frameAgeMillis(450) == 250, "capture delivery latency counts toward frame age");
        check(read.advance(ScreenReadCycle.Stage.MATCHING, 950), "text completed");
        check(read.finish(1150), "one terminal result");
        check(!read.active(), "late OCR or worker output cannot publish after a terminal result");
        check(!read.finish(1200), "late callback cannot publish twice");
        check(!read.advance(ScreenReadCycle.Stage.TEXT, 1250), "closed read cannot restart");
        check(read.timing(9000).contains("Capture 350 ms; text 500 ms; crops 200 ms; total 1050 ms"), "timing freezes at completion");
        check(read.frameAgeMillis(5200) == 5000 && read.frameFresh(5200, 5000),
            "successful closed read retains conservative frame age at freshness boundary");
        check(!read.frameFresh(5201, 5000), "OCR and matching delay cannot make a stale frame fresh");
        check(!read.frameFresh(199, 5000), "clock regression cannot produce a fresh frame");
        check(!read.frameFresh(500, 0), "invalid freshness bound rejected");
        check(read.geometryMatches(2400, 1080, 1), "same display accepted");
        check(!read.geometryMatches(1080, 2400, 0), "rotated display rejected");
        check(!read.geometryMatches(2400, 1080, 3), "180-degree rotation rejected");

        // A missing foreground root must terminate even after capture or text succeeds.
        for (ScreenReadCycle.Stage failure : ScreenReadCycle.Stage.values()) {
            ScreenReadCycle lostWindow = new ScreenReadCycle(0, 2400, 1080, 1);
            if (failure.ordinal() >= 1) lostWindow.advance(ScreenReadCycle.Stage.TEXT, 100);
            if (failure.ordinal() >= 2) lostWindow.advance(ScreenReadCycle.Stage.MATCHING, 200);
            int callbacks = 0;
            if (lostWindow.finish(300)) callbacks++;
            if (lostWindow.finish(301)) callbacks++;
            check(callbacks == 1, "exactly one failure at " + failure);
            check(lostWindow.stageName().length() > 0, "failure identifies stalled stage");
        }

        ScreenReadCycle stopped = new ScreenReadCycle(0, 2400, 1080, 1);
        stopped.captureRequested(50);
        stopped.advance(ScreenReadCycle.Stage.TEXT, 100);
        stopped.cancel(150);
        check(!stopped.frameFresh(151, 5000), "STOP invalidates even a recently delivered image");
        check(!stopped.active(), "cancelled read is inactive");
        check(!stopped.finish(300), "STOP suppresses late OCR completion");
        check(!stopped.advance(ScreenReadCycle.Stage.MATCHING, 300), "STOP suppresses later matching");
        ScreenReadCycle next = new ScreenReadCycle(400, 2400, 1080, 1);
        check(next.advance(ScreenReadCycle.Stage.TEXT, 500), "next user run is independent");
        check(next.finish(600), "next run can complete");
        check(!new ScreenReadCycle(0, 0, 0, 0).geometryMatches(0, 0, 0), "empty geometry rejected");
        System.out.println("Screen read completion, cancellation, geometry and timing tests passed");
    }
}
