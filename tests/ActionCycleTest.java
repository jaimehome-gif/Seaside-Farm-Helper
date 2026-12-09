package com.seaside.helper;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicInteger;

public final class ActionCycleTest {
    private static int assertions;
    private static void check(boolean value, String message) {
        assertions++;
        if (!value) throw new AssertionError(message);
    }
    private static void invalid(Runnable action, String message) {
        try { action.run(); throw new AssertionError(message); }
        catch (IllegalArgumentException expected) { assertions++; }
    }

    public static void main(String[] args) throws Exception {
        ActionCycle missing = new ActionCycle(1000, 5000);
        check(missing.remainingMillis(1000) == 5000, "watchdog uses the full initial bound");
        check(missing.expire(5999) == null && missing.active(), "early watchdog cannot end an action");
        check(missing.remainingMillis(5999) == 1, "an early watchdog can be rescheduled");
        check(missing.expire(6000) == ActionCycle.Result.TIMED_OUT, "missing callback terminates at deadline");
        check(!missing.active() && missing.remainingMillis(6001) == 0, "timed out dispatch is not left busy");
        check(missing.resolve(ActionCycle.Result.COMPLETED, 6100) == null,
            "late completion cannot claim success after a missing-callback timeout");
        check(missing.expire(7000) == null, "watchdog publishes only once");

        ActionCycle delayed = new ActionCycle(100, 200);
        check(delayed.resolve(ActionCycle.Result.COMPLETED, 300) == ActionCycle.Result.TIMED_OUT,
            "callback queued before watchdog still times out when delivered too late");
        check(delayed.result() == ActionCycle.Result.TIMED_OUT, "late callback retains timeout reason");
        check(delayed.expire(301) == null, "watchdog cannot duplicate a late callback result");

        for (ActionCycle.Result result : new ActionCycle.Result[] {
                ActionCycle.Result.COMPLETED, ActionCycle.Result.CANCELLED, ActionCycle.Result.REJECTED }) {
            ActionCycle action = new ActionCycle(10, 100);
            check(action.resolve(result, 90) == result, "accepted timely terminal result: " + result);
            check(action.resolve(ActionCycle.Result.COMPLETED, 91) == null,
                "duplicate completion suppressed after " + result);
            check(action.expire(120) == null, "watchdog suppressed after " + result);
        }

        ActionCycle stopped = new ActionCycle(10, 100);
        check(stopped.stop() && stopped.result() == ActionCycle.Result.STOPPED, "STOP invalidates dispatch");
        check(!stopped.stop(), "STOP is idempotent");
        check(stopped.resolve(ActionCycle.Result.COMPLETED, 50) == null, "STOP suppresses stale completion");
        check(stopped.expire(200) == null, "STOP suppresses old watchdog");
        ActionCycle next = new ActionCycle(200, 100);
        check(next.resolve(ActionCycle.Result.COMPLETED, 220) == ActionCycle.Result.COMPLETED,
            "the next user session is independent");
        check(new ActionCycle(100, 50).resolve(ActionCycle.Result.COMPLETED, 99)
                == ActionCycle.Result.TIMED_OUT, "wrong clock domain fails closed");

        ActionCycle raced = new ActionCycle(0, 100);
        CountDownLatch start = new CountDownLatch(1);
        AtomicInteger callbacks = new AtomicInteger();
        Thread completion = new Thread(() -> {
            try { start.await(); } catch (InterruptedException ex) { throw new AssertionError(ex); }
            if (raced.resolve(ActionCycle.Result.COMPLETED, 100) != null) callbacks.incrementAndGet();
        });
        Thread watchdog = new Thread(() -> {
            try { start.await(); } catch (InterruptedException ex) { throw new AssertionError(ex); }
            if (raced.expire(100) != null) callbacks.incrementAndGet();
        });
        completion.start(); watchdog.start(); start.countDown(); completion.join(); watchdog.join();
        check(callbacks.get() == 1 && raced.result() == ActionCycle.Result.TIMED_OUT,
            "callback/watchdog race has exactly one terminal timeout");
        invalid(() -> new ActionCycle(0, 0), "zero timeout rejected");
        invalid(() -> new ActionCycle(-1, 1), "invalid clock rejected");
        invalid(() -> new ActionCycle(Long.MAX_VALUE, 1), "deadline overflow rejected");
        invalid(() -> new ActionCycle(0, 1).resolve(ActionCycle.Result.TIMED_OUT, 0),
            "caller cannot misuse a reported gesture result");
        System.out.println("Action cycle: " + assertions + " assertions passed");
    }
}
