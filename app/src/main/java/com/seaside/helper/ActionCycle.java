package com.seaside.helper;

/**
 * One gesture dispatch and its terminal callback. A missing callback has a bounded
 * lifetime; a late callback can never turn a timeout into a successful action.
 * All times come from the caller's monotonic elapsed-realtime clock.
 */
final class ActionCycle {
    enum Result { COMPLETED, CANCELLED, REJECTED, TIMED_OUT, STOPPED }

    private final long started, deadline;
    private Result terminal;

    ActionCycle(long now, long timeoutMillis) {
        if (now < 0 || timeoutMillis <= 0 || now > Long.MAX_VALUE - timeoutMillis)
            throw new IllegalArgumentException("Invalid gesture deadline");
        started = now;
        deadline = now + timeoutMillis;
    }

    /** Returns the one accepted result, or null when another result already won. */
    synchronized Result resolve(Result reported, long now) {
        if (reported != Result.COMPLETED && reported != Result.CANCELLED
                && reported != Result.REJECTED)
            throw new IllegalArgumentException("Expected a gesture callback or rejection");
        if (terminal != null) return null;
        terminal = now < started || now >= deadline ? Result.TIMED_OUT : reported;
        return terminal;
    }

    /** The scheduled watchdog calls this; an early invocation leaves the cycle open. */
    synchronized Result expire(long now) {
        if (terminal != null || (now >= started && now < deadline)) return null;
        terminal = Result.TIMED_OUT;
        return terminal;
    }

    /** STOP invalidates callbacks without claiming that the game action completed. */
    synchronized boolean stop() {
        if (terminal != null) return false;
        terminal = Result.STOPPED;
        return true;
    }

    synchronized boolean active() { return terminal == null; }
    synchronized Result result() { return terminal; }

    synchronized long remainingMillis(long now) {
        if (terminal != null || now < started || now >= deadline) return 0;
        return deadline - now;
    }
}
