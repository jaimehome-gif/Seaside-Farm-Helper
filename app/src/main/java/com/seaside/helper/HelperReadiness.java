package com.seaside.helper;

/** Read-only readiness shared by the launch button and the visible helper status. */
final class HelperReadiness {
    enum State { PLANNER_ONLY, GAME_MISSING, PERMISSION_NEEDED, DISCONNECTED, READY, ACTIVE }
    final State state;
    final String message, primaryLabel;
    final boolean canOpenGame, canStart, showPermission;

    private HelperReadiness(State state,String message,String primaryLabel,boolean canOpenGame,boolean canStart,boolean showPermission){
        this.state=state;this.message=message;this.primaryLabel=primaryLabel;
        this.canOpenGame=canOpenGame;this.canStart=canStart;this.showPermission=showPermission;
    }

    static HelperReadiness evaluate(int sdk,boolean gameInstalled,boolean permissionEnabled,boolean connected,boolean assistanceActive,String assistanceStatus){
        if(sdk<30)return new HelperReadiness(State.PLANNER_ONLY,
            "Planner mode · Automatic screen checks require Android 11 or later. Saved plans and reminders still work.",
            gameInstalled?"Play game":"Game unavailable",gameInstalled,false,false);
        if(!gameInstalled)return new HelperReadiness(State.GAME_MISSING,
            "Game unavailable · Install or enable Family Farm Seaside to use farming help. Your planner is still available.",
            "Game unavailable",false,false,false);
        if(!permissionEnabled)return new HelperReadiness(State.PERMISSION_NEEDED,
            "Setup needed · Enable Farm Helper in Android Accessibility settings. You can still use the planner or play the game.",
            "Play game",true,false,true);
        if(!connected)return new HelperReadiness(State.DISCONNECTED,
            "Waiting for Android · Tap permission is enabled, but the helper is not connected. Reopen Accessibility settings and turn Farm Helper off and on if this continues.",
            "Play game",true,false,true);
        String detail=assistanceStatus==null?"":assistanceStatus.trim();
        if(assistanceActive)return new HelperReadiness(State.ACTIVE,
            detail.isEmpty()?"Farming help is active. Return to the unlocked game to continue, or press STOP.":detail,
            "Return to farm",true,false,false);
        return new HelperReadiness(State.READY,
            detail.isEmpty()?"Ready · Start Farm all to check this farm. Keep the game visible and unlocked.":detail,
            "Start Farm all",true,true,false);
    }
}
