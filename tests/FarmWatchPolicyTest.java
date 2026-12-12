package com.seaside.helper;

public final class FarmWatchPolicyTest {
    private static int checks;
    private static void check(boolean yes,String reason){checks++;if(!yes)throw new AssertionError(reason);}
    public static void main(String[] args){
        FarmWatchPolicy p=new FarmWatchPolicy(100,180100);
        FarmWatchPolicy.Decision d=p.empty(100);
        check(d.reason==FarmWatchPolicy.Reason.WAIT&&d.delayMs==2500&&d.idleScans==1,"No early stop on first empty scan");
        d=p.empty(2600);check(d.reason==FarmWatchPolicy.Reason.WAIT&&d.delayMs==2500,"Second wait remains short");
        d=p.empty(5100);check(d.delayMs==4500,"Back off after two misses");
        d=p.empty(9600);check(d.delayMs==4500&&d.idleScans==4,"Adaptive delay");
        p.activity(10000);check(p.idleScans()==0,"A verified change restarts idle pacing without extending deadline");
        d=p.empty(10500);check(d.idleScans==1&&d.delayMs==2500,"One active foreground session continues after a change");
        d=p.empty(180099);check(d.reason==FarmWatchPolicy.Reason.WAIT&&d.delayMs==1,"Never schedule beyond the fixed deadline");
        d=p.empty(180100);check(d.reason==FarmWatchPolicy.Reason.TIME_LIMIT&&d.delayMs==0,"Deadline is final");
        p.activity(180101);check(!p.active()&&p.idleScans()==2,"Actions cannot reactivate expired watch");
        check(p.empty(180200).reason==FarmWatchPolicy.Reason.TIME_LIMIT,"No automatic restart");

        FarmWatchPolicy limit=new FarmWatchPolicy(0,180000);long t=0;
        for(int i=1;i<FarmWatchPolicy.MAX_IDLE_SCANS;i++){
            d=limit.empty(t+=1000);
            check(d.reason==FarmWatchPolicy.Reason.WAIT,"Bounded scan count "+i);
        }
        d=limit.empty(t+=1000);
        check(d.reason==FarmWatchPolicy.Reason.SCAN_LIMIT&&d.delayMs==0,"Busy scanning has fixed cap");
        limit.activity(t+100);check(!limit.active(),"Scan cap cannot be reset");
        FarmWatchPolicy stopped=new FarmWatchPolicy(0,30000);
        stopped.empty(1);stopped.stop();stopped.activity(2);
        check(stopped.empty(2).reason==FarmWatchPolicy.Reason.STOPPED,"STOP wins over late reads");
        FarmWatchPolicy backward=new FarmWatchPolicy(100,200);
        backward.empty(120);
        check(backward.empty(119).reason==FarmWatchPolicy.Reason.INVALID_CLOCK,"Clock reversal does not extend run");
        boolean threw=false;
        try{new FarmWatchPolicy(0,180001);}catch(IllegalArgumentException expected){threw=true;}
        check(threw,"Cannot create unbounded watch");
        threw=false;try{new FarmWatchPolicy(-1,100);}catch(IllegalArgumentException expected){threw=true;}
        check(threw,"Reject negative clock start");
        threw=false;try{new FarmWatchPolicy(10,10);}catch(IllegalArgumentException expected){threw=true;}
        check(threw,"Reject empty duration");
        System.out.println(checks+" foreground farm watch assertions passed");
    }
}
