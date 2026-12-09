package com.seaside.helper;

/** One local screen read. A cancelled or completed read cannot publish again. */
final class ScreenReadCycle {
    enum Stage { CAPTURE, TEXT, MATCHING }
    final int width, height, rotation;
    private final long started;
    private long entered, finished;
    private final long[] elapsed = new long[Stage.values().length];
    private Stage stage = Stage.CAPTURE;
    private boolean closed;

    ScreenReadCycle(long now, int width, int height, int rotation) {
        this.started = this.entered = now;
        this.width = width;
        this.height = height;
        this.rotation = rotation;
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

    void cancel(long now) { finish(now); }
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
