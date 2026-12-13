package com.seaside.helper;

/**
 * Bounded recovery from a transient OCR/screenshot read failure. Re-reads the
 * current foreground game only; this policy cannot replay or authorize a tap.
 * Unsafe windows, an expired run and non-transient failures always stop.
 */
final class TransientFarmRead {
    enum Decision { RETRY, STOP }
    static final class Result {
        final Decision decision;
        final long delayMs;
        final String reason;
        Result(Decision decision,long delayMs,String reason){
            this.decision=decision;this.delayMs=delayMs;this.reason=reason;
        }
    }
    static final int MAX_RETRIES=2;
    private TransientFarmRead(){}

    static Result failure(int consecutiveFailures,String detail,long nowMs,long deadlineMs,
                          boolean inGame,boolean warningOrLocked){
        if(consecutiveFailures<=0||consecutiveFailures>MAX_RETRIES+1)
            return stop("Read retry budget already exhausted");
        if(!inGame||warningOrLocked)return stop("Game is not active or its controls are unsafe");
        if(nowMs<0||deadlineMs<=nowMs)return stop("Foreground farming session expired");
        if(!recoverable(detail))return stop("Read failure is not a recoverable screenshot/OCR error");
        if(consecutiveFailures>MAX_RETRIES)return stop("Read failed on three consecutive captures");
        long delay=consecutiveFailures==1?900:1800;
        if(deadlineMs-nowMs<=delay+250)return stop("Insufficient time for another independent read");
        return new Result(Decision.RETRY,delay,"Retrying the current game screen only; no extra tap");
    }
    private static Result stop(String reason){return new Result(Decision.STOP,0,reason);}

    static boolean recoverable(String raw){
        if(raw==null||raw.length()>200)return false;
        String s=raw.toLowerCase(java.util.Locale.ROOT);
        if(s.contains("window changed")||s.contains("window unavailable")
            ||s.contains("rotation")||s.contains("display size")
            ||s.contains("permission")||s.contains("dialog")
            ||s.contains("cancelled")||s.contains("game no longer active")
            ||s.contains("unexpected")||s.contains("screen changed")
            ||s.contains("foreground"))return false;
        return s.contains("timed out")||s.contains("text recognizer failed")
            ||s.contains("screenshot memory copy failed")
            ||s.contains("screenshot unavailable")||s.contains("capture temporarily unavailable");
    }
}
