package com.seaside.helper;

/**
 * One explicit foreground-assistance request. This supervisor owns intent and a
 * fixed deadline; the visual/trained workers retain their own action ledgers.
 * It never authorizes a target or restarts a worker's attempt budget.
 */
final class FarmDutySession {
    static final long MAX_DURATION_MS=86_400_000L;
    static final long START_WINDOW_MS=60_000L;
    private static final long MAX_FRAME_AGE_MS=5_000L;

    enum State { QUEUED, WATCHING, WORKING, WAITING, PAUSED, NEEDS_REVIEW, STOPPED, EXPIRED }
    enum Route { UNSET, VISUAL, TRAINED }

    private final long requestedAt;
    private long lastNow,start=-1,deadline=-1,freshAfter,sceneAt=-1;
    private int width,height,rotation,profile=-1,productionMask;
    private State state=State.QUEUED;
    private Route route=Route.UNSET;
    private String scope="",reason="Open Family Farm Seaside within one minute to begin.";
    private boolean awaitingOutcome;
    private int actionRequests;

    FarmDutySession(long requestedAt){
        if(requestedAt<0||requestedAt>Long.MAX_VALUE-MAX_DURATION_MS-START_WINDOW_MS)
            throw new IllegalArgumentException("Invalid assistance clock");
        this.requestedAt=requestedAt;lastNow=requestedAt;
    }

    boolean start(long now,int width,int height,int rotation){
        if(!advance(now)||state!=State.QUEUED)return false;
        if(width<=0||height<=0||rotation<0||rotation>3){review("Display geometry is unavailable.");return false;}
        this.width=width;this.height=height;this.rotation=rotation;
        start=now;deadline=now+MAX_DURATION_MS;freshAfter=now;
        state=State.WATCHING;reason="Checking the foreground farm.";return true;
    }

    boolean bind(Route route,int profile,int productionMask,String scope,long now){
        if(!advance(now)||state==State.QUEUED||state==State.PAUSED||awaitingOutcome||actionRequests!=0)return false;
        if(route==null||route==Route.UNSET||productionMask<0||productionMask>7)return false;
        if(route==Route.TRAINED&&(profile<0||profile>2||scope==null||scope.isEmpty()))return false;
        this.route=route;this.profile=route==Route.TRAINED?profile:-1;
        this.productionMask=route==Route.TRAINED?productionMask:0;
        this.scope=route==Route.TRAINED?scope:"";
        freshAfter=now;sceneAt=-1;state=State.WATCHING;return true;
    }

    boolean confirmScene(long capturedAt,long now,int width,int height,int rotation,String currentScope){
        if(!advance(now)||state==State.QUEUED||state==State.PAUSED||route==Route.UNSET)return false;
        if(!sameGeometry(width,height,rotation)){review("Display geometry changed. Start a new assistance session.");return false;}
        if(!scopeMatches(currentScope)){review("The approved saved jobs changed. Review their settings.");return false;}
        if(capturedAt<freshAfter||capturedAt<sceneAt||capturedAt>now||now-capturedAt>MAX_FRAME_AGE_MS)return false;
        sceneAt=capturedAt;
        if(!awaitingOutcome)state=State.WATCHING;
        return true;
    }

    boolean actionStarted(long now){
        return actionStarted(now,false);
    }
    // A separately verified sickle drag may complete an already selected crop.
    // Callers must never use this continuation flag for a new job or trained tap.
    boolean actionStarted(long now,boolean visualContinuation){
        if(!advance(now)||state==State.QUEUED||state==State.PAUSED||route==Route.UNSET
                ||sceneAt<freshAfter||now-sceneAt>MAX_FRAME_AGE_MS)return false;
        if(awaitingOutcome!=visualContinuation||(visualContinuation&&route!=Route.VISUAL))return false;
        awaitingOutcome=true;actionRequests++;state=State.WORKING;reason="Checking an action and its result.";return true;
    }

    void actionSettled(long now){
        if(!advance(now)||!awaitingOutcome)return;
        awaitingOutcome=false;state=State.WATCHING;reason="Watching the foreground farm.";
    }

    void waiting(long now,String detail){
        if(!advance(now)||state==State.QUEUED||state==State.PAUSED||awaitingOutcome)return;
        state=State.WAITING;reason=detail==null||detail.isEmpty()?"Waiting for a verified ready job.":detail;
    }

    void pause(long now,boolean pendingAction,String detail){
        if(!advance(now)||state==State.QUEUED||state==State.PAUSED)return;
        if(awaitingOutcome||pendingAction){review("An action was interrupted before its result was verified. Check the farm before restarting.");return;}
        sceneAt=-1;freshAfter=now;state=State.PAUSED;
        reason=detail==null||detail.isEmpty()?"Waiting for the unlocked game to return.":detail;
    }

    boolean resume(long now,int width,int height,int rotation,String currentScope){
        if(!advance(now)||state!=State.PAUSED)return false;
        if(!sameGeometry(width,height,rotation)){review("Display geometry changed while paused. Start a new assistance session.");return false;}
        if(!scopeMatches(currentScope)){review("The approved saved jobs changed while paused. Review their settings.");return false;}
        freshAfter=now;sceneAt=-1;state=State.WATCHING;reason="Rechecking the farm after a pause.";return true;
    }

    void review(String detail){
        if(!active())return;
        state=State.NEEDS_REVIEW;reason=detail==null?"Check the farm before restarting.":detail;sceneAt=-1;
    }
    void stop(String detail){
        if(!active())return;
        state=State.STOPPED;reason=detail==null?"Assistance stopped.":detail;sceneAt=-1;
    }
    boolean tick(long now){return advance(now);}
    boolean active(){return state==State.QUEUED||state==State.WATCHING||state==State.WORKING||state==State.WAITING||state==State.PAUSED;}
    State state(){return state;}
    Route route(){return route;}
    long deadline(){return deadline;}
    long requestedAt(){return requestedAt;}
    long remaining(long now){return Math.max(0,(state==State.QUEUED?requestedAt+START_WINDOW_MS:deadline)-now);}
    int profile(){return profile;}
    int productionMask(){return productionMask;}
    int actionRequests(){return actionRequests;}
    boolean awaitingOutcome(){return awaitingOutcome;}
    String reason(){return reason;}
    String scope(){return scope;}
    boolean geometryMatches(int width,int height,int rotation){return start<0||sameGeometry(width,height,rotation);}

    private boolean scopeMatches(String current){return route!=Route.TRAINED||scope.equals(current);}
    private boolean sameGeometry(int width,int height,int rotation){return this.width==width&&this.height==height&&this.rotation==rotation;}
    private boolean advance(long now){
        if(!active())return false;
        if(now<lastNow||now<requestedAt){review("The device clock changed unexpectedly. Start a new assistance session.");return false;}
        lastNow=now;
        if(state==State.QUEUED&&now>=requestedAt+START_WINDOW_MS){
            state=State.EXPIRED;reason="Start request expired. Open the game and tap Farm all again.";return false;
        }
        if(start>=0&&now>=deadline){
            if(awaitingOutcome)review("The session ended before an action result was verified. Check the farm before restarting.");
            else{state=State.EXPIRED;reason="The 24-hour session ended. Check the farm and start again when ready.";}
            return false;
        }
        return true;
    }
}
