package com.seaside.helper;

public final class HelperReadinessTest {
    private static int checks;
    private static void check(boolean ok,String detail){checks++;if(!ok)throw new AssertionError(detail);}
    public static void main(String[] args){
        HelperReadiness old=HelperReadiness.evaluate(29,true,true,true,true,"Working");
        check(old.state==HelperReadiness.State.PLANNER_ONLY&&!old.canStart&&!old.showPermission&&old.canOpenGame,"Older Android must never offer screen automation");
        check(old.message.contains("Android 11")&&old.message.contains("reminders"),"Planner fallback explains supported features");
        check(!HelperReadiness.evaluate(26,false,true,true,false,"").canOpenGame,"Older Android without game cannot launch it");
        HelperReadiness missing=HelperReadiness.evaluate(35,false,true,true,true,"Working");
        check(missing.state==HelperReadiness.State.GAME_MISSING&&!missing.canOpenGame&&!missing.canStart,"Missing game wins over stale service state");
        HelperReadiness disabled=HelperReadiness.evaluate(35,true,false,true,true,"Working");
        check(disabled.state==HelperReadiness.State.PERMISSION_NEEDED&&!disabled.canStart&&disabled.showPermission,"Revoked permission wins over an old connection");
        HelperReadiness lost=HelperReadiness.evaluate(35,true,true,false,true,"Working");
        check(lost.state==HelperReadiness.State.DISCONNECTED&&!lost.canStart&&lost.showPermission,"Enabled setting is not a live connection");
        check(lost.message.contains("not connected"),"Disconnected status is explicit");
        HelperReadiness ready=HelperReadiness.evaluate(30,true,true,true,false,null);
        check(ready.state==HelperReadiness.State.READY&&ready.canStart&&ready.primaryLabel.equals("Start Farm all"),"Android 11 connection can start one session");
        HelperReadiness review=HelperReadiness.evaluate(35,true,true,true,false,"Review this changed farm before restarting.");
        check(review.message.equals("Review this changed farm before restarting."),"Review reason survives reopening helper");
        HelperReadiness paused=HelperReadiness.evaluate(35,true,true,true,true,"Paused · Return to the game");
        check(paused.state==HelperReadiness.State.ACTIVE&&!paused.canStart&&paused.primaryLabel.equals("Return to farm"),"Paused intent returns without queuing another start");
        check(paused.message.equals("Paused · Return to the game"),"Live service status is shown");
        check(HelperReadiness.evaluate(35,true,true,true,true," ").message.contains("STOP"),"Active fallback retains clear stop guidance");
        for(int sdk:new int[]{26,29,30,33,35})for(int flags=0;flags<32;flags++){
            boolean game=(flags&1)!=0,permission=(flags&2)!=0,connected=(flags&4)!=0,active=(flags&8)!=0;
            HelperReadiness result=HelperReadiness.evaluate(sdk,game,permission,connected,active,(flags&16)!=0?"":"Checking");
            check(result.canStart==(sdk>=30&&game&&permission&&connected&&!active),"Only a supported, connected, idle helper can start");
        }
        System.out.println("HelperReadinessTest: "+checks+" checks passed");
    }
}
