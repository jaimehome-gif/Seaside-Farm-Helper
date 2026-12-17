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

        FarmWatchPolicy continuous=FarmWatchPolicy.continuous(0,86_400_000L);
        check(continuous.empty(1).delayMs==5000,"Continuous watch begins at five seconds");
        check(continuous.empty(5001).delayMs==5000,"Second continuous wait remains responsive");
        check(continuous.empty(10001).delayMs==15000,"Continuous wait backs off to fifteen seconds");
        continuous.empty(25001);continuous.empty(40001);
        check(continuous.empty(55001).delayMs==30000,"Longer idle period uses thirty seconds");
        continuous.empty(85001);continuous.empty(115001);continuous.empty(145001);continuous.empty(175001);
        check(continuous.empty(205001).delayMs==60000,"Sustained idle watch uses at most one read per minute");
        for(int i=0;i<100;i++)check(continuous.empty(265001+i*60000L).reason==FarmWatchPolicy.Reason.WAIT,"Continuous idle watch has no old 24-scan stop "+i);
        continuous.activity(7_000_000L);
        check(continuous.empty(7_000_001L).delayMs==5000,"Verified work makes watch responsive without a new session");
        check(continuous.empty(86_399_999L).delayMs==1,"Continuous scheduling stops at original deadline");
        check(continuous.empty(86_400_000L).reason==FarmWatchPolicy.Reason.TIME_LIMIT,"24-hour deadline is final");
        threw=false;try{FarmWatchPolicy.continuous(0,86_400_001L);}catch(IllegalArgumentException expected){threw=true;}
        check(threw,"Continuous watch cannot exceed 24 hours");
        FarmWatchPolicy continuousStop=FarmWatchPolicy.continuous(0,86_400_000L);
        continuousStop.stop();check(continuousStop.empty(1).reason==FarmWatchPolicy.Reason.STOPPED,"STOP remains final for continuous watch");
        System.out.println(checks+" foreground farm watch assertions passed");
    }
}
