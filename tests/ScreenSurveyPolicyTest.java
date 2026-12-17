package com.seaside.helper;

public final class ScreenSurveyPolicyTest {
    private static int checks;
    private static void check(boolean yes,String why){checks++;if(!yes)throw new AssertionError(why);}
    private static void reason(ScreenSurveyPolicy.Decision d,ScreenSurveyPolicy.Reason expected,String why){
        check(d.reason==expected,why+": "+d.reason);
    }
    public static void main(String[] args){
        ScreenSurveyPolicy p=new ScreenSurveyPolicy(100,90000);
        reason(p.frame(101,120),ScreenSurveyPolicy.Reason.MORE,"first screen");
        check(p.samples()==1,"one screen saved");
        reason(p.frame(4200,4250),ScreenSurveyPolicy.Reason.MORE,"second screen");
        check(p.samples()==2,"second screen is independent");
        check(p.frame(8300,9000).delayMs==4000,"bounded four-second spacing");
        reason(p.frame(12500,15000),ScreenSurveyPolicy.Reason.COMPLETE,"fourth capture completes");
        check(!p.active()&&p.samples()==4,"no fifth screenshot can be scheduled");
        reason(p.frame(16000,17000),ScreenSurveyPolicy.Reason.COMPLETE,"late callback does not restart survey");

        ScreenSurveyPolicy errors=new ScreenSurveyPolicy(0,30000);
        reason(errors.failedRead(100),ScreenSurveyPolicy.Reason.MORE,"first transient failure retries");
        check(errors.failures()==1&&errors.samples()==0,"no phantom screenshot on error");
        reason(errors.failedRead(200),ScreenSurveyPolicy.Reason.MORE,"second transient failure retries");
        reason(errors.failedRead(300),ScreenSurveyPolicy.Reason.READ_FAILED,"third failure stops");
        check(!errors.active(),"excess failures terminal");
        ScreenSurveyPolicy recovering=new ScreenSurveyPolicy(0,30000);
        recovering.failedRead(100);
        reason(recovering.frame(200,300),ScreenSurveyPolicy.Reason.MORE,"valid read after failure");
        check(recovering.failures()==0&&recovering.samples()==1,"success resets failure count only");
        recovering.failedRead(500);
        reason(recovering.frame(600,800),ScreenSurveyPolicy.Reason.MORE,"second valid screenshot");
        check(recovering.samples()==2&&recovering.failures()==0,"successful captures counted separately");

        ScreenSurveyPolicy repeated=new ScreenSurveyPolicy(0,30000);
        repeated.frame(100,150);
        reason(repeated.frame(100,200),ScreenSurveyPolicy.Reason.INVALID_FRAME,"same capture cannot be reused");
        check(repeated.samples()==1,"duplicate did not count");
        ScreenSurveyPolicy future=new ScreenSurveyPolicy(0,30000);
        reason(future.frame(200,100),ScreenSurveyPolicy.Reason.INVALID_FRAME,"future capture rejected");
        ScreenSurveyPolicy backward=new ScreenSurveyPolicy(100,30000);
        backward.frame(105,110);
        reason(backward.frame(106,109),ScreenSurveyPolicy.Reason.INVALID_TIME,"clock reversal rejected");
        ScreenSurveyPolicy expired=new ScreenSurveyPolicy(0,2000);
        reason(expired.frame(100,1999),ScreenSurveyPolicy.Reason.MORE,"near deadline allowed");
        check(expired.frame(200,2000).reason==ScreenSurveyPolicy.Reason.EXPIRED,"deadline never extends");
        ScreenSurveyPolicy interrupted=new ScreenSurveyPolicy(0,30000);
        interrupted.frame(100,100);
        interrupted.stop();
        reason(interrupted.frame(4000,4000),ScreenSurveyPolicy.Reason.STOPPED,"STOP prevents later captures");
        check(interrupted.samples()==1,"STOP preserves history without processing late frame");
        boolean failed=false;
        try{new ScreenSurveyPolicy(0,90001);}catch(IllegalArgumentException expected){failed=true;}
        check(failed,"survey may not become an unbounded background task");
        failed=false;
        try{new ScreenSurveyPolicy(-1,1000);}catch(IllegalArgumentException expected){failed=true;}
        check(failed,"invalid initial clock");
        failed=false;
        try{new ScreenSurveyPolicy(20,0);}catch(IllegalArgumentException expected){failed=true;}
        check(failed,"empty duration rejected");
        System.out.println(checks+" read-only screen observation assertions passed");
    }
}
