package com.seaside.helper;

/**
 * Bounded foreground-only watch for one user-started Farm all session.
 * A clean empty scan is not a reason to abandon the farm after 10 seconds.
 * This class never authorizes a tap; all actual actions still require fresh
 * OCR, matching, foreground, overlay and purchase checks.
 */
final class FarmWatchPolicy {
    static final long MAX_DURATION_MS=180_000L;
    static final long MAX_CONTINUOUS_DURATION_MS=86_400_000L;
    static final int MAX_IDLE_SCANS=24;

    enum Reason { WAIT, TIME_LIMIT, SCAN_LIMIT, STOPPED, INVALID_CLOCK }
    static final class Decision {
        final Reason reason;
        final int idleScans;
        final long delayMs, remainingMs;
        Decision(Reason reason,int idleScans,long delayMs,long remainingMs) {
            this.reason=reason;this.idleScans=idleScans;this.delayMs=delayMs;this.remainingMs=remainingMs;
        }
    }

    private final long start,deadline;
    private final boolean continuous;
    private long lastNow;
    private int idleScans;
    private Reason terminal;

    FarmWatchPolicy(long start,long deadline) {
        this(start,deadline,false);
    }

    static FarmWatchPolicy continuous(long start,long deadline){return new FarmWatchPolicy(start,deadline,true);}

    private FarmWatchPolicy(long start,long deadline,boolean continuous) {
        if(start<0||deadline<=start||deadline-start>(continuous?MAX_CONTINUOUS_DURATION_MS:MAX_DURATION_MS))
            throw new IllegalArgumentException("Foreground watch duration must be bounded");
        this.start=start;this.deadline=deadline;this.lastNow=start;this.continuous=continuous;
    }

    Decision empty(long now) {
        if(!advance(now))return terminal(now);
        if(idleScans<Integer.MAX_VALUE)idleScans++;
        if(!continuous&&idleScans>=MAX_IDLE_SCANS){terminal=Reason.SCAN_LIMIT;return terminal(now);}
        long delay=continuous?(idleScans<=2?5000L:idleScans<=5?15000L:idleScans<=10?30000L:60000L)
            :(idleScans<=2?2500L:idleScans<=5?4500L:idleScans<=10?7000L:10000L);
        long remaining=deadline-now;
        return new Decision(Reason.WAIT,idleScans,Math.min(delay,remaining),remaining);
    }

    void activity(long now) {
        if(advance(now))idleScans=0;
    }

    void stop(){if(terminal==null)terminal=Reason.STOPPED;}
    int idleScans(){return idleScans;}
    boolean active(){return terminal==null;}
    Reason endReason(){return terminal;}

    private boolean advance(long now){
        if(terminal!=null)return false;
        if(now<start||now<lastNow){terminal=Reason.INVALID_CLOCK;return false;}
        lastNow=now;
        if(now>=deadline){terminal=Reason.TIME_LIMIT;return false;}
        return true;
    }
    private Decision terminal(long now){
        return new Decision(terminal,idleScans,0,Math.max(0,deadline-now));
    }
}
