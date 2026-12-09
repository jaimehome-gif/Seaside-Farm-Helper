package com.seaside.helper;

/** One local screen read. A cancelled or completed read cannot publish again. */
final class ScreenReadCycle {
    enum Stage { CAPTURE, TEXT, MATCHING }
    final int width, height, rotation;
    private final long started;
    private long entered, finished;
    private long captureRequested = -1;
    private final long[] elapsed = new long[Stage.values().length];
    private Stage stage = Stage.CAPTURE;
    private boolean closed, cancelled;

    ScreenReadCycle(long now, int width, int height, int rotation) {
        this.started = this.entered = now;
        this.width = width;
        this.height = height;
        this.rotation = rotation;
    }

    /**
     * Record immediately before requesting the screenshot, using elapsed realtime.
     * This intentionally includes screenshot delivery and all later processing in
     * the frame age. A second request cannot make an old frame appear newer.
     */
    boolean captureRequested(long now) {
        if (closed || stage != Stage.CAPTURE || captureRequested >= 0 || now < started
                || now < 0) return false;
        captureRequested = now;
        return true;
    }

    /** Age is useful after successful completion, but never after cancellation. */
    long frameAgeMillis(long now) {
        if (cancelled || captureRequested < 0 || stage == Stage.CAPTURE
                || now < captureRequested) return Long.MAX_VALUE;
        return now - captureRequested;
    }

    /** This checks age only; callers must also validate the image and current scene. */
    boolean frameFresh(long now, long maxAgeMillis) {
        long age = frameAgeMillis(now);
        return maxAgeMillis > 0 && age != Long.MAX_VALUE && age <= maxAgeMillis;
    }

    boolean advance(Stage next, long now) {
        if (closed || next == null || next.ordinal() != stage.ordinal() + 1) return false;
        elapsed[stage.ordinal()] += Math.max(0, now - entered);
        entered = now;
        stage = next;
        return true;
    }

    boolean finish(long now) {
        if (closed) return false;
        elapsed[stage.ordinal()] += Math.max(0, now - entered);
        finished = now;
        closed = true;
        return true;
    }

    void cancel(long now) { if (finish(now)) cancelled = true; }
    boolean active() { return !closed; }

    boolean geometryMatches(int width, int height, int rotation) {
        return this.width > 0 && this.height > 0 && this.width == width
            && this.height == height && this.rotation == rotation;
    }

    String stageName() {
        switch (stage) {
            case CAPTURE: return "screen capture";
            case TEXT: return "text recognition";
            default: return "crop matching";
        }
    }

    String timing(long now) {
        long[] values = elapsed.clone();
        if (!closed) values[stage.ordinal()] += Math.max(0, now - entered);
        long total = Math.max(0, (closed ? finished : now) - started);
        return "Capture " + values[0] + " ms; text " + values[1] + " ms; crops "
            + values[2] + " ms; total " + total + " ms. Screen " + width + "×" + height
            + "; rotation " + rotation + ".";
    }
}
