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
}
