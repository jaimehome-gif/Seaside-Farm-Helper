package com.seaside.helper;

public final class FarmDutySessionTest {
    private static int checks;
    private static void check(boolean value,String message){checks++;if(!value)throw new AssertionError(message);}
    private static FarmDutySession visual(long start){
        FarmDutySession s=new FarmDutySession(start);
        check(s.start(start,1920,1080,1),"Explicit start accepted");
        check(s.bind(FarmDutySession.Route.VISUAL,-1,0,"",start),"Visual worker bound");
        return s;
    }
    private static FarmDutySession trained(long start){
        FarmDutySession s=new FarmDutySession(start);
        check(s.start(start,1920,1080,1),"Explicit trained start accepted");
        check(s.bind(FarmDutySession.Route.TRAINED,1,5,"approved-layout",start),"Immutable trained scope bound");
        return s;
    }
    public static void main(String[] args){
        FarmDutySession queued=new FarmDutySession(10);
        check(queued.state()==FarmDutySession.State.QUEUED&&queued.active(),"Request waits for foreground game");
        check(!queued.actionStarted(11),"Queued request cannot act");
        check(!queued.confirmScene(11,11,1920,1080,1,""),"A queue does not accept screenshots as authorization");
        check(queued.start(100,1920,1080,1),"Game may start during the request window");
        long deadline=queued.deadline();
        check(deadline==100+FarmDutySession.MAX_DURATION_MS,"24 hours starts with actual foreground session");
        check(!queued.start(101,1920,1080,1)&&queued.deadline()==deadline,"A second start cannot extend the deadline");
        check(queued.bind(FarmDutySession.Route.VISUAL,-1,0,"",102),"Worker binds after entry checks");
        check(!queued.actionStarted(103),"Fresh scene required before first action");
        check(!queued.confirmScene(100,103,1920,1080,1,""),"Frame captured before worker binding is stale");
        check(queued.confirmScene(103,104,1920,1080,1,""),"Current geometry and new frame accepted");
        check(queued.actionStarted(105),"Verified worker may start one guarded action");
        check(queued.state()==FarmDutySession.State.WORKING&&queued.awaitingOutcome(),"Pending result tracked beyond Android gesture callback");
        check(!queued.actionStarted(105),"Pending result prevents another ordinary action");
        check(!queued.bind(FarmDutySession.Route.TRAINED,0,0,"layout",106),"Cannot replace a worker after an attempt");
        queued.actionSettled(107);
        check(queued.state()==FarmDutySession.State.WATCHING&&!queued.awaitingOutcome(),"Only result verification settles the action");
        queued.waiting(108,"Waiting for crops.");
        check(queued.state()==FarmDutySession.State.WAITING,"Explicit waiting state");
        queued.pause(109,false,"Screen locked.");
        check(queued.state()==FarmDutySession.State.PAUSED&&queued.active(),"Clean screen lock retains intent");
        check(!queued.actionStarted(110),"No work while paused");
        check(queued.resume(111,1920,1080,1,""),"Same view may resume");
        check(!queued.actionStarted(112),"Resume requires a fresh scene, not a pre-pause image");
        check(!queued.confirmScene(109,112,1920,1080,1,""),"Pause-invalidated frame rejected");
        check(queued.confirmScene(112,113,1920,1080,1,""),"Fresh resume image accepted");
        check(queued.deadline()==deadline&&queued.actionRequests()==1,"Pause preserves original deadline and attempted-action count");
        for(int i=0;i<40;i++){
            long t=200+i*10;
            queued.pause(t,false,"Game hidden.");
            check(queued.resume(t+1,1920,1080,1,""),"Repeated clean pauses retain session "+i);
        }
        check(queued.deadline()==deadline&&queued.actionRequests()==1,"Repeated foreground changes do not refill budgets or duration");

        FarmDutySession inFlight=visual(0);
        check(inFlight.confirmScene(1,1,1920,1080,1,""),"Action frame accepted");
        check(inFlight.actionStarted(2),"Action starts");
        inFlight.pause(3,false,"Screen off.");
        check(inFlight.state()==FarmDutySession.State.NEEDS_REVIEW&&!inFlight.active(),"Pending outcome on screen-off needs review");
        check(!inFlight.resume(4,1920,1080,1,"")&&!inFlight.actionStarted(5),"Interrupted action cannot automatically resume");
        FarmDutySession continuation=visual(0);
        continuation.confirmScene(1,1,1920,1080,1,"");
        check(!continuation.actionStarted(1,true),"Tool continuation requires an existing selected crop");
        continuation.actionStarted(2);
        check(continuation.actionStarted(3,true),"Explicit separately guarded visual continuation retains pending outcome");
        check(continuation.actionRequests()==2&&continuation.awaitingOutcome(),"Both physical crop gestures remain counted");
        FarmDutySession reserved=trained(0);
        reserved.pause(1,true,"Game hidden.");
        check(reserved.state()==FarmDutySession.State.NEEDS_REVIEW,"A trained reservation is also uncertain on interruption");

        FarmDutySession scope=trained(0);
        check(scope.profile()==1&&scope.productionMask()==5,"Exact approved profile and production mask retained");
        scope.pause(1,false,"Game hidden.");
        check(!scope.resume(2,1920,1080,1,"different-layout"),"Changed saved layout cannot resume");
        check(scope.state()==FarmDutySession.State.NEEDS_REVIEW,"Changed scope needs explicit review");
        FarmDutySession revoked=trained(0);
        check(!revoked.confirmScene(1,1,1920,1080,1,""),"Revoked approval rejects fresh scenes");
        check(!revoked.active(),"No active work after scope invalidation");
        FarmDutySession geometry=visual(0);
        geometry.pause(1,false,"Other app open.");
        check(!geometry.resume(2,1080,1920,0,""),"Rotation or size changes cannot resume automatically");
        FarmDutySession stale=visual(0);
        check(!stale.confirmScene(1,6000,1920,1080,1,""),"Old capture rejected even during long session");
        check(!stale.actionStarted(6001),"Long assistance does not relax frame freshness");

        FarmDutySession pausedExpiry=visual(0);
        pausedExpiry.pause(1,false,"Screen off.");
        check(!pausedExpiry.tick(FarmDutySession.MAX_DURATION_MS),"Deadline advances through screen-off pauses");
        check(pausedExpiry.state()==FarmDutySession.State.EXPIRED,"Clean deadline produces expired status");
        check(!pausedExpiry.resume(FarmDutySession.MAX_DURATION_MS+1,1920,1080,1,""),"Expired intent never self-restarts");
        FarmDutySession expiryPending=visual(0);
        long nearEnd=FarmDutySession.MAX_DURATION_MS-2;
        check(expiryPending.confirmScene(nearEnd,nearEnd,1920,1080,1,""),"Fresh action frame near deadline");
        check(expiryPending.actionStarted(nearEnd+1),"Last moment action still supervised");
        expiryPending.tick(FarmDutySession.MAX_DURATION_MS);
        check(expiryPending.state()==FarmDutySession.State.NEEDS_REVIEW,"Deadline during verification never implies success");
        FarmDutySession timeout=new FarmDutySession(0);
        check(!timeout.start(FarmDutySession.START_WINDOW_MS,1920,1080,1),"Queued start expires after one minute");
        check(timeout.state()==FarmDutySession.State.EXPIRED,"Expired start cannot wake later");
        FarmDutySession stopQueued=new FarmDutySession(0);
        stopQueued.stop("Stopped by user.");
        check(!stopQueued.start(1,1920,1080,1),"STOP cancels a queued start");
        FarmDutySession stopActive=visual(0);
        stopActive.stop("Service disconnected.");
        check(!stopActive.tick(1)&&!stopActive.resume(2,1920,1080,1,""),"Service stop destroys intent");
        FarmDutySession clock=visual(100);
        clock.waiting(110,"Waiting.");clock.tick(109);
        check(clock.state()==FarmDutySession.State.NEEDS_REVIEW,"Clock reversal does not extend intent");
        FarmDutySession badScope=new FarmDutySession(0);
        badScope.start(0,1920,1080,1);
        check(!badScope.bind(FarmDutySession.Route.TRAINED,0,0,"",0),"Trained route requires an approval fingerprint");
        check(!badScope.bind(FarmDutySession.Route.TRAINED,0,8,"layout",0),"Unsupported production scope rejected");
        boolean bad=false;try{new FarmDutySession(-1);}catch(IllegalArgumentException expected){bad=true;}
        check(bad,"Negative clock rejected");
        bad=false;try{new FarmDutySession(Long.MAX_VALUE);}catch(IllegalArgumentException expected){bad=true;}
        check(bad,"Overflowing clock rejected");
        System.out.println(checks+" foreground assistance supervisor assertions passed");
    }
}
