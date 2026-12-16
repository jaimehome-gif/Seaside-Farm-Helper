package com.seaside.helper;

public final class FarmEntryPolicyTest {
    private static int checks;
    private static void check(boolean yes,String why){checks++;if(!yes)throw new AssertionError(why);}
    private static void route(boolean approved,boolean safe,boolean geometry,
                              boolean landmarks,boolean jobs,boolean scene,FarmEntryPolicy.Route expected){
        FarmEntryPolicy.Route actual=FarmEntryPolicy.choose(approved,safe,geometry,landmarks,jobs,scene);
        check(actual==expected,"Entry routing: "+approved+","+safe+","+geometry+","+landmarks+","+jobs+","+scene+" -> "+actual+" expected "+expected);
    }

    private static void staleLayoutReplay(boolean geometry,boolean landmarks,boolean jobs,boolean scene){
        // A saved permission remains valid when the live camera/rotation has
        // changed. Repeated empty visual reads must not re-enter that layout.
        final long started=100,deadline=180100;
        FarmWatchPolicy watch=new FarmWatchPolicy(started,deadline);
        long now=1000;
        int savedChecks=0;
        boolean fallback=false;
        FarmWatchPolicy.Decision last=null;
        for(int frame=0;frame<40;frame++){
            if(FarmEntryPolicy.mayTrySavedFarm(false,fallback,0,0,true,true)){
                savedChecks++;
                check(FarmEntryPolicy.choose(false,true,geometry,landmarks,jobs,scene)
                    ==FarmEntryPolicy.Route.VISUAL_ONLY,"Stale layout must select visual recovery");
                fallback=true;
                // Continue the SAME watch. The service keeps its generation,
                // trace and deadline instead of starting another Farm all run.
                check(!FarmEntryPolicy.stopForSavedGeometry(true,true,geometry,false),
                    "Next game event must not stop recovery for the rejected saved geometry");
            }
            last=watch.empty(now);
            if(last.reason!=FarmWatchPolicy.Reason.WAIT)break;
            now+=last.delayMs+250;
        }
        check(savedChecks==1,"Repeated empty reads must not retry a rejected saved layout: "+savedChecks);
        check(last!=null&&last.reason!=FarmWatchPolicy.Reason.WAIT,"Recovery eventually ends");
        check(now<=deadline+250,"Recovery retains its original deadline");
        check(watch.idleScans()>1,"Empty-read pacing continues across recovery");
        check(!FarmEntryPolicy.mayTrySavedFarm(false,fallback,0,0,true,true),"Ended fallback cannot open saved help again");
        check(FarmEntryPolicy.mayTrySavedFarm(false,false,0,0,true,true),"A new explicit Farm all press may check the saved layout again");
    }

    public static void main(String[] args){
        route(false,true,true,true,true,true,FarmEntryPolicy.Route.TRAINED);
        route(true,true,true,true,true,true,FarmEntryPolicy.Route.TRAINED);
        route(false,true,false,true,true,true,FarmEntryPolicy.Route.VISUAL_ONLY);
        route(false,true,true,false,true,true,FarmEntryPolicy.Route.VISUAL_ONLY);
        route(false,true,true,true,false,true,FarmEntryPolicy.Route.VISUAL_ONLY);
        route(false,true,true,true,true,false,FarmEntryPolicy.Route.VISUAL_ONLY);
        route(true,true,true,false,true,true,FarmEntryPolicy.Route.STOP);
        route(true,true,false,true,true,true,FarmEntryPolicy.Route.STOP);
        route(true,true,true,true,false,true,FarmEntryPolicy.Route.STOP);
        route(true,true,true,true,true,false,FarmEntryPolicy.Route.STOP);
        route(false,false,true,true,true,true,FarmEntryPolicy.Route.STOP);
        route(true,false,true,true,true,true,FarmEntryPolicy.Route.STOP);
        for(int mask=0;mask<16;mask++){
            boolean geometry=(mask&1)!=0,landmarks=(mask&2)!=0,jobs=(mask&4)!=0,scene=(mask&8)!=0;
            route(false,true,geometry,landmarks,jobs,scene,mask==15?FarmEntryPolicy.Route.TRAINED:FarmEntryPolicy.Route.VISUAL_ONLY);
            route(true,true,geometry,landmarks,jobs,scene,mask==15?FarmEntryPolicy.Route.TRAINED:FarmEntryPolicy.Route.STOP);
            route(false,false,geometry,landmarks,jobs,scene,FarmEntryPolicy.Route.STOP);
            route(true,false,geometry,landmarks,jobs,scene,FarmEntryPolicy.Route.STOP);
        }
        for(int mask=0;mask<15;mask++)
            staleLayoutReplay((mask&1)!=0,(mask&2)!=0,(mask&4)!=0,(mask&8)!=0);

        check(FarmEntryPolicy.mayTrySavedFarm(false,false,0,0,true,true),"First empty farm read may use reusable saved jobs");
        check(!FarmEntryPolicy.mayTrySavedFarm(true,false,0,0,true,true),"Reward mode cannot switch to farm jobs");
        check(!FarmEntryPolicy.mayTrySavedFarm(false,true,0,0,true,true),"Visual recovery stays out of the rejected layout");
        check(!FarmEntryPolicy.mayTrySavedFarm(false,false,1,0,true,true),"No route switch after labelled work");
        check(!FarmEntryPolicy.mayTrySavedFarm(false,false,0,1,true,true),"No route switch after a visual attempt");
        check(!FarmEntryPolicy.mayTrySavedFarm(false,false,-1,0,true,true),"Unknown change count is not an empty session");
        check(!FarmEntryPolicy.mayTrySavedFarm(false,false,0,-1,true,true),"Unknown attempt count is not an empty session");
        check(!FarmEntryPolicy.mayTrySavedFarm(false,false,0,0,false,true),"Visible candidates retain their normal route");
        check(!FarmEntryPolicy.mayTrySavedFarm(false,false,0,0,true,false),"A different game panel cannot enter quick farm help");

        check(!FarmEntryPolicy.stopForSavedGeometry(true,true,false,false),"Switch to a profile saved in another rotation does not cancel the visual watch");
        check(!FarmEntryPolicy.stopForSavedGeometry(true,true,true,false),"Matching visual session continues");
        check(FarmEntryPolicy.stopForSavedGeometry(false,true,false,false),"Saved-coordinate run still stops at a geometry mismatch");
        check(!FarmEntryPolicy.stopForSavedGeometry(false,true,false,true),"Already reported saved mismatch keeps its existing one-notice behaviour");
        check(!FarmEntryPolicy.stopForSavedGeometry(false,true,true,false),"Matching saved-coordinate run continues");
        check(!FarmEntryPolicy.stopForSavedGeometry(false,false,false,false),"No recorded layout has no saved-geometry requirement");

        check(FarmEntryPolicy.trainedDeadline(1000,120000,180100)==121000,"Early valid saved handoff retains its two-minute cap");
        check(FarmEntryPolicy.trainedDeadline(170000,120000,180100)==180100,"Late valid saved handoff cannot restart the watch clock");
        check(FarmEntryPolicy.trainedDeadline(180100,120000,180100)<=180100,"Expired watch cannot begin saved jobs");
        check(FarmEntryPolicy.trainedDeadline(180101,120000,180100)<=180101,"Late callback cannot renew an expired watch");
        check(FarmEntryPolicy.trainedDeadline(200000,120000,0)==320000,"Fresh explicit saved run receives its normal duration");
        check(FarmEntryPolicy.trainedDeadline(200000,300000,0)==500000,"Explicit advanced five-minute session is retained");
        check(FarmEntryPolicy.trainedDeadline(-1,120000,0)==-1,"Invalid clock cannot start jobs");
        check(FarmEntryPolicy.trainedDeadline(10,0,0)==-1,"Empty run cannot start jobs");
        check(FarmEntryPolicy.trainedDeadline(10,120000,-1)==-1,"Invalid original deadline cannot start jobs");
        check(FarmEntryPolicy.trainedDeadline(Long.MAX_VALUE-10,120000,0)==-1,"Overflow cannot extend jobs");

        FarmWatchPolicy stopped=new FarmWatchPolicy(100,180100);
        stopped.empty(1000);stopped.stop();
        check(stopped.empty(2000).reason==FarmWatchPolicy.Reason.STOPPED,"STOP remains final across a delayed recovery read");
        System.out.println(checks+" Farm all routing assertions passed");
    }
}
