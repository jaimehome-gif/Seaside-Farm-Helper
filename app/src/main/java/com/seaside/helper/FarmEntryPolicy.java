package com.seaside.helper;

/**
 * Selects the safe user-initiated Farm all route.
 * Missing trained positions, landmarks or a moved farm camera must not turn a
 * normal Farm all press into a no-op. A mission/coin approval, however, never
 * falls back to a different task, and a blocked/foreign screen never runs.
 * This policy grants no taps; both routes retain their own foreground guards.
 */
final class FarmEntryPolicy {
    enum Route { TRAINED, VISUAL_ONLY, STOP }
    private FarmEntryPolicy() {}

    static Route choose(boolean approvedTask,boolean gameSafe,boolean geometryMatches,
                        boolean landmarksReady,boolean learnedJobsPresent,boolean sceneMatches) {
        if(!gameSafe)return Route.STOP;
        if(geometryMatches&&landmarksReady&&learnedJobsPresent&&sceneMatches)return Route.TRAINED;
        return approvedTask?Route.STOP:Route.VISUAL_ONLY;
    }

    /** A rejected saved layout must not bounce back out of its visual fallback. */
    static boolean mayTrySavedFarm(boolean rewardsOnly,boolean visualFallback,
                                   int changedControls,int visualAttempts,
                                   boolean noCandidates,boolean mainFarm) {
        return !rewardsOnly&&!visualFallback&&changedControls==0&&visualAttempts==0
            &&noCandidates&&mainFarm;
    }

    /** Visual jobs use current-frame geometry, not a rejected recorded layout. */
    static boolean stopForSavedGeometry(boolean visualSession,boolean savedLayout,
                                         boolean geometryMatches,boolean alreadyReported) {
        return !visualSession&&savedLayout&&!geometryMatches&&!alreadyReported;
    }

    /** Changing routes can shorten an existing session, never extend its deadline. */
    static long trainedDeadline(long now,long duration,long originalDeadline) {
        if(now<0||duration<=0||now>Long.MAX_VALUE-duration||originalDeadline<0)return -1;
        long end=now+duration;
        return originalDeadline==0?end:Math.min(end,originalDeadline);
    }
}
