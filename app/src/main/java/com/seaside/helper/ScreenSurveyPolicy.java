package com.seaside.helper;

/**
 * Read-only, user-started game-screen observation. Keeps at most four snapshots
 * inside a bounded foreground session. Screens are exported only by the
 * existing local evidence flow; this policy never dispatches game gestures.
 */
final class ScreenSurveyPolicy {
    static final int MAX_SAMPLES=4,MAX_FAILURES=2;
    static final long MAX_DURATION_MS=90000L,INTERVAL_MS=4000L;
    enum Reason { MORE, COMPLETE, READ_FAILED, EXPIRED, STOPPED, INVALID_TIME, INVALID_FRAME }
    static final class Decision {
        final Reason reason;
        final int samples,failures;
        final long delayMs,remainingMs;
        Decision(Reason reason,int samples,int failures,long delayMs,long remainingMs) {
            this.reason=reason;this.samples=samples;this.failures=failures;
            this.delayMs=delayMs;this.remainingMs=remainingMs;
        }
    }
    private final long started,deadline;
    private long lastNow,lastFrame=-1;
    private int samples,failures;
    private Reason terminal;

    ScreenSurveyPolicy(long now,long durationMs){
        if(now<0||durationMs<=0||durationMs>MAX_DURATION_MS||now>Long.MAX_VALUE-durationMs)
            throw new IllegalArgumentException("Observation must be a bounded foreground operation");
        started=lastNow=now;deadline=now+durationMs;
    }

    Decision frame(long requestedAt,long now){
        if(!advance(now))return result(terminal,0,now);
        if(requestedAt<started||requestedAt<=lastFrame||requestedAt>now){
            terminal=Reason.INVALID_FRAME;return result(terminal,0,now);
        }
        samples++;lastFrame=requestedAt;failures=0;
        if(samples>=MAX_SAMPLES){terminal=Reason.COMPLETE;return result(terminal,0,now);}
        return result(Reason.MORE,Math.min(INTERVAL_MS,deadline-now),now);
    }

    Decision failedRead(long now){
        if(!advance(now))return result(terminal,0,now);
        if(++failures>MAX_FAILURES){terminal=Reason.READ_FAILED;return result(terminal,0,now);}
        return result(Reason.MORE,Math.min(1500L,deadline-now),now);
    }

    void stop(){if(terminal==null)terminal=Reason.STOPPED;}
    boolean active(){return terminal==null;}
    int samples(){return samples;}
    int failures(){return failures;}
    Reason terminalReason(){return terminal;}

    private boolean advance(long now){
        if(terminal!=null)return false;
        if(now<started||now<lastNow){terminal=Reason.INVALID_TIME;return false;}
        lastNow=now;
        if(now>=deadline){terminal=Reason.EXPIRED;return false;}
        return true;
    }
    private Decision result(Reason r,long delay,long now){
        return new Decision(r,samples,failures,delay,Math.max(0,deadline-now));
    }
}
