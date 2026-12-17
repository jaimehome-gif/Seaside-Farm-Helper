package com.seaside.helper;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/** Deterministic virtual-clock coverage; these are visual-state simulations, not
 * evidence that a phone harvested crops or changed an inventory balance. */
public final class RecurringFarmSessionTest {
    private static int checks;
    private static void check(boolean value,String message){checks++;if(!value)throw new AssertionError(message);}
    private static TrainedFarmSession.Job job(int source,int action,double x,double y){return new TrainedFarmSession.Job(source,action,x,y);}
    private static TrainedFarmSession recurring(TrainedFarmSession.Job... jobs){return TrainedFarmSession.recurring(Arrays.asList(jobs),0,TrainedFarmSession.MAX_RECURRING_DURATION_MS,5000,5000,0);}
    private static void reject(Runnable constructor,String message){try{constructor.run();throw new AssertionError("Accepted "+message);}catch(IllegalArgumentException expected){checks++;}}
    private static void next(TrainedFarmSession.Decision d,int source,String message){check(d.kind==TrainedFarmSession.Kind.NEXT&&d.sourceIndex==source,message+": "+d.kind+" / "+d.sourceIndex+" / "+d.reason);}
    private static void reason(TrainedFarmSession.Decision d,TrainedFarmSession.Reason expected,String message){check(d.reason==expected,message+": "+d.kind+" / "+d.reason);}
    private static void waiting(TrainedFarmSession.Decision d,String message){check(d.kind==TrainedFarmSession.Kind.WAIT,message+": "+d.kind+" / "+d.reason);}

    /** Start one learned state, reserving a separate frame, and report a changed
     * appearance. A recurring source needs two fresh observations before reserve. */
    private static long changedAttempt(TrainedFarmSession s,int source,boolean[] ready,long clock){
        if(s.attempted(source)){
            waiting(s.observe(ready,clock,clock),"One returned-ready image cannot repeat a job");
            clock+=TrainedFarmSession.MIN_REARM_SPACING_MS;
        }
        next(s.observe(ready,clock,clock),source,"Fresh ready evidence selects the expected source");
        check(s.reserve(source,ready,clock+1,clock+1),"Separate whole-frame precheck reserves the selected source");
        s.outcome(source,TrainedFarmSession.Outcome.CHANGED,clock+2,clock+2);
        return clock+3;
    }

    private static void repeatedCycles(){
        TrainedFarmSession crops=recurring(job(0,0,100,200),job(1,1,100,200));
        long clock=1;
        for(int cycle=0;cycle<3;cycle++){
            clock=changedAttempt(crops,0,new boolean[]{true,false},clock);
            clock=changedAttempt(crops,1,new boolean[]{false,true},clock);
        }
        check(crops.attempts()==6&&crops.changes()==6&&crops.unconfirmed()==0,"Harvest and Plant repeat only through their own changed/returned-ready evidence");
        check(!crops.finished()&&crops.attempted(0)&&crops.attempted(1),"Completing one pass keeps lifetime attempt history and waits for the next cycle");
        reason(crops.observe(new boolean[]{false,false},clock,clock),TrainedFarmSession.Reason.WAITING_FOR_REARM,"All attempted jobs wait for observed readiness instead of completing");

        TrainedFarmSession livestock=recurring(job(0,2,300,400),job(1,3,300,400),job(2,11,300,400));
        clock=1;
        for(int cycle=0;cycle<3;cycle++)for(int source=0;source<3;source++){
            boolean[] ready=new boolean[3];ready[source]=true;
            clock=changedAttempt(livestock,source,ready,clock);
        }
        check(livestock.attempts()==9&&livestock.changes()==9&&!livestock.finished(),"Collect, Feed and Restock each sustain repeated independently verified visual cycles");
    }

    private static void returnedReadyEvidence(){
        TrainedFarmSession s=recurring(job(0,0,10,20));
        changedAttempt(s,0,new boolean[]{true},1);
        reason(s.observe(new boolean[]{true},3,4),TrainedFarmSession.Reason.STALE_FRAME,"The outcome image cannot double as a returned-ready observation");
        reason(s.observe(new boolean[]{true},4,4),TrainedFarmSession.Reason.WAITING_FOR_REARM,"First later ready frame only starts confirmation");
        reason(s.observe(new boolean[]{true},4,5),TrainedFarmSession.Reason.STALE_FRAME,"Duplicate frame does not supply a second ready observation");
        reason(s.observe(new boolean[]{true},1003,1003),TrainedFarmSession.Reason.WAITING_FOR_REARM,"Distinct ready frames closer than the minimum spacing do not rearm");
        next(s.observe(new boolean[]{true},1004,1004),0,"Two spaced fresh positive observations rearm the changed source");
        check(!s.reserve(0,new boolean[]{true},1004,1005)&&s.attempts()==1,"Second ready frame cannot also be the independent dispatch precheck");
        next(s.observe(new boolean[]{true},1006,1006),0,"A new scan may select the rearmed source after rejected duplicate precheck");
        check(s.reserve(0,new boolean[]{true},1007,1007),"Third fresh frame authorizes the repeated attempt");
        reason(s.outcome(0,TrainedFarmSession.Outcome.CHANGED,1007,1008),TrainedFarmSession.Reason.STALE_FRAME,"A repeated job still needs genuinely post-reservation outcome pixels");
        check(s.pendingSource()==0&&s.changes()==1,"Rejected outcome retains the pending action");
        s.outcome(0,TrainedFarmSession.Outcome.CHANGED,1009,1009);
        s.outcome(0,TrainedFarmSession.Outcome.CHANGED,1010,1010);
        check(s.changes()==2&&s.attempts()==2,"A duplicate outcome never creates a third cycle");

        TrainedFarmSession interrupted=recurring(job(0,0,10,20));
        changedAttempt(interrupted,0,new boolean[]{true},1);
        interrupted.observe(new boolean[]{true},4,4);
        interrupted.observe(new boolean[]{false},1004,1004);
        waiting(interrupted.observe(new boolean[]{true},2004,2004),"A real negative readiness observation resets the first confirmation");
        next(interrupted.observe(new boolean[]{true},3004,3004),0,"Two subsequent positive reads can establish the return");
        check(!interrupted.reserve(0,new boolean[]{false},3005,3005),"A failed independent readiness precheck cannot dispatch");
        waiting(interrupted.observe(new boolean[]{true},4005,4005),"A negative precheck also discards previously complete return evidence");
        next(interrupted.observe(new boolean[]{true},5005,5005),0,"A later pair can reestablish an actually observed return");
        interrupted.observe(new boolean[]{false},5006,5006);
        waiting(interrupted.observe(new boolean[]{true},6006,6006),"A negative scan discards rearmed state even before a reserve");

        TrainedFarmSession delayed=recurring(job(0,0,10,20));
        delayed.observe(new boolean[]{true},1,1);delayed.reserve(0,new boolean[]{true},2,2);
        delayed.outcome(0,TrainedFarmSession.Outcome.CHANGED,3,1000);
        waiting(delayed.observe(new boolean[]{true},999,1001),"A cached frame preceding the accepted changed verdict cannot count as later return evidence");
        waiting(delayed.observe(new boolean[]{true},1002,1002),"The first frame after the verdict starts fresh confirmation");
        waiting(delayed.observe(new boolean[]{true},2001,2001),"Earlier cached positive did not shorten the spacing requirement");
        next(delayed.observe(new boolean[]{true},2002,2002),0,"Two frames after the accepted verdict can rearm");

        TrainedFarmSession stale=recurring(job(0,0,10,20));
        changedAttempt(stale,0,new boolean[]{true},1);
        reason(stale.observe(new boolean[]{true},4,6000),TrainedFarmSession.Reason.STALE_FRAME,"An old positive screenshot is not return evidence");
        reason(stale.observe(new boolean[]{true},7000,6001),TrainedFarmSession.Reason.STALE_FRAME,"A future-dated screenshot is not return evidence");
        waiting(stale.observe(new boolean[]{true},6002,6002),"Rejected stale positives do not prearm a job");
        next(stale.observe(new boolean[]{true},7002,7002),0,"Fresh spaced observations recover from stale input without inventing an attempt");
        check(stale.attempts()==1,"Readiness recovery alone dispatches no gesture");
    }

    private static void maskingAndAmbiguity(){
        TrainedFarmSession masked=recurring(job(0,0,10,20));
        changedAttempt(masked,0,new boolean[]{true},1);
        waiting(masked.observe(new boolean[]{true},new boolean[]{false},4,4),"An ineligible position cannot be selected on the first return image");
        waiting(masked.observe(new boolean[]{true},new boolean[]{false},1004,1004),"Observed readiness does not override the independent selectable mask");
        check(!masked.reserve(0,new boolean[]{true},1005,1005)&&masked.attempts()==1,"Masked readiness never directly reserves an action");
        next(masked.observe(new boolean[]{true},new boolean[]{true},1006,1006),0,"Once selectable, previously observed full readiness can be used");
        check(masked.reserve(0,new boolean[]{true},1007,1007),"Restored eligibility still requires its own fresh whole-frame reserve");

        TrainedFarmSession absent=recurring(job(0,0,10,20));
        changedAttempt(absent,0,new boolean[]{true},1);
        waiting(absent.observe(new boolean[]{false},new boolean[]{true},4,4),"Selectable positions with no full readiness evidence cannot select");
        waiting(absent.observe(new boolean[]{false},new boolean[]{true},1004,1004),"An eligibility flag cannot fabricate return evidence");
        waiting(absent.observe(new boolean[]{true},new boolean[]{true},2004,2004),"A genuinely observed return still needs two positive reads");

        TrainedFarmSession conflict=recurring(job(0,0,100,200),job(1,1,100,200));
        reason(conflict.observe(new boolean[]{true,true},new boolean[]{true,false},1,1),TrainedFarmSession.Reason.AMBIGUOUS_STATE,"A selectable mask cannot hide conflicting learned phases");
        check(conflict.attempts()==0,"A masked ambiguity dispatches nothing");
        TrainedFarmSession returningConflict=recurring(job(0,0,100,200),job(1,1,100,200));
        changedAttempt(returningConflict,0,new boolean[]{true,false},1);
        returningConflict.observe(new boolean[]{true,false},4,4);
        reason(returningConflict.observe(new boolean[]{true,true},new boolean[]{true,false},1004,1004),TrainedFarmSession.Reason.AMBIGUOUS_STATE,"Return confirmation cannot pass an ambiguous second image");
        check(returningConflict.attempts()==1,"An ambiguous return is never retried");

        TrainedFarmSession precheck=recurring(job(0,0,100,200),job(1,1,100,200));
        changedAttempt(precheck,0,new boolean[]{true,false},1);
        precheck.observe(new boolean[]{true,false},4,4);
        next(precheck.observe(new boolean[]{true,false},1004,1004),0,"Unambiguous repeat can be selected");
        check(!precheck.reserve(0,new boolean[]{true,true},1005,1005)&&precheck.reason()==TrainedFarmSession.Reason.AMBIGUOUS_STATE,"New ambiguity in the separate reserve image blocks the repeat");
        check(precheck.attempts()==1,"Rejected reserve does not consume or invent a second attempt");

        TrainedFarmSession booleanPrecheck=recurring(job(0,0,10,20));
        booleanPrecheck.observe(new boolean[]{true},1,1);
        check(!booleanPrecheck.reserve(0,true,2,2)&&booleanPrecheck.attempts()==0,"Recurring mode rejects a boolean-only precheck that omits conflicting phases");
        check(!booleanPrecheck.reserve(0,new boolean[]{true},3,3),"Rejected boolean-only precheck invalidates its old selection");
        next(booleanPrecheck.observe(new boolean[]{true},4,4),0,"A new scan can recover through the full-array interface");

        reason(recurring(job(1,0,10,20)).observe(new boolean[]{false,true},new boolean[]{true},1,1),TrainedFarmSession.Reason.INVALID_SCAN,"Truncated selection masks fail closed");
        reason(recurring(job(0,0,10,20)).observe(new boolean[]{true},new boolean[]{true,false},1,1),TrainedFarmSession.Reason.INVALID_SCAN,"Different source-index array shapes fail closed");
    }

    private static void blockedAndUnconfirmed(){
        for(int action:new int[]{0,2}){
            TrainedFarmSession s=recurring(job(0,action,10,20));
            s.observe(new boolean[]{true},1,1);s.reserve(0,new boolean[]{true},2,2);
            reason(s.outcome(0,TrainedFarmSession.Outcome.UNCHANGED,3,3),TrainedFarmSession.Reason.ALL_JOBS_BLOCKED,"A sole unchanged Harvest/Collect ends for review instead of polling forever");
            check(s.blockedJobs()==1&&s.unconfirmed()==1&&s.changes()==0,"Unchanged appearance is blocked and never counted as success");
            reason(s.observe(new boolean[]{true},600003,600003),TrainedFarmSession.Reason.ALL_JOBS_BLOCKED,"Elapsed time never automatically retries an unchanged result");
        }
        TrainedFarmSession mixed=recurring(job(0,0,10,20),job(1,2,30,40));
        mixed.observe(new boolean[]{true,false},1,1);mixed.reserve(0,new boolean[]{true,false},2,2);mixed.outcome(0,TrainedFarmSession.Outcome.UNCHANGED,3,3);
        long clock=changedAttempt(mixed,1,new boolean[]{true,true},4);
        waiting(mixed.observe(new boolean[]{true,true},clock,clock),"Blocked ready Harvest cannot be selected while Collect waits for rearm");
        next(mixed.observe(new boolean[]{true,true},clock+1000,clock+1000),1,"Another verified source may repeat while the unchanged source remains blocked");
        check(mixed.blockedJobs()==1&&mixed.attempts()==2&&!mixed.finished(),"Partial blocked state preserves usable jobs and the lifetime ledger");
        mixed.pause();
        waiting(mixed.observe(new boolean[]{true,false},clock+2000,clock+2000),"Pause cannot unblock an unchanged source");
        check(mixed.blockedJobs()==1,"Blocked jobs survive clean pause");

        for(int action:new int[]{1,3,11}){
            TrainedFarmSession s=recurring(job(0,action,10,20));
            s.observe(new boolean[]{true},1,1);s.reserve(0,new boolean[]{true},2,2);
            reason(s.outcome(0,TrainedFarmSession.Outcome.UNCHANGED,3,3),TrainedFarmSession.Reason.PRODUCTION_UNCONFIRMED,"Unconfirmed production ends duty for review");
            check(!s.reserve(0,new boolean[]{true},4,4)&&s.attempts()==1,"Production uncertainty is never automatically retried");
        }
        TrainedFarmSession unavailable=recurring(job(0,0,10,20));
        unavailable.observe(new boolean[]{true},1,1);unavailable.reserve(0,new boolean[]{true},2,2);
        reason(unavailable.outcome(0,TrainedFarmSession.Outcome.UNAVAILABLE,-1,3),TrainedFarmSession.Reason.VERIFICATION_UNAVAILABLE,"Unreadable post-action evidence ends recurring duty");
        check(unavailable.unconfirmed()==1&&unavailable.changes()==0,"Unavailable results are not visual changes");
    }

    private static void rollingRateAndFairness(){
        List<TrainedFarmSession.Job> jobs=new ArrayList<>();
        for(int source=0;source<80;source++)jobs.add(job(source,0,10+source*10,20));
        TrainedFarmSession s=TrainedFarmSession.recurring(jobs,0,86400000L,5000,5000,0);
        boolean[] ready=new boolean[80];Arrays.fill(ready,true);long clock=1;
        for(int source=0;source<75;source++)clock=changedAttempt(s,source,ready,clock);
        check(s.attempts()==75&&s.changes()==75&&!s.finished(),"Seventy-five reservations reach a rolling wait rather than resetting or ending duty");
        TrainedFarmSession.Decision limited=s.observe(ready,clock,clock);
        check(limited.reason==TrainedFarmSession.Reason.ROLLING_LIMIT&&limited.delayMs==30000,"Long rolling waits use bounded screenshot polling");
        s.pause();
        reason(s.observe(ready,1000,1000),TrainedFarmSession.Reason.ROLLING_LIMIT,"A clean pause cannot reset the rolling rate budget");
        TrainedFarmSession.Decision justBefore=s.observe(ready,300001,300001);
        check(justBefore.reason==TrainedFarmSession.Reason.ROLLING_LIMIT&&justBefore.delayMs==1,"Rolling wait reaches the exact oldest-attempt expiry");
        next(s.observe(ready,300002,300002),75,"Rate recovery gives the next same-action source its turn before repeating earlier sources");
        check(s.reserve(75,ready,300003,300003),"One newly available rolling slot can reserve one action");
        s.outcome(75,TrainedFarmSession.Outcome.CHANGED,300004,300004);
        check(s.attempts()==76&&s.changes()==76&&s.attempted(0),"Rolling expiry preserves total attempts and every old source's history");
        clock=300005;
        for(int source=76;source<80;source++)clock=changedAttempt(s,source,ready,clock);
        next(s.observe(ready,clock,clock),0,"After all eighty sources have had a turn the first rearmed source can repeat");
        check(s.attempts()==80&&!s.finished(),"Exceeding the short-session total is explicit recurring behavior");

        int[] actions={0,2,1,3,11};List<TrainedFarmSession.Job> mixed=new ArrayList<>();
        for(int source=0;source<10;source++)mixed.add(job(source,actions[source%5],100+source*20,400));
        TrainedFarmSession fair=TrainedFarmSession.recurring(mixed,0,86400000L,5000,5000,0);
        boolean[] allReady=new boolean[10];Arrays.fill(allReady,true);clock=1;
        for(int source=0;source<10;source++){
            next(fair.observe(allReady,clock,clock),source,"Action and same-action position rotation include every ready job");
            check(fair.reserve(source,allReady,clock+1,clock+1),"Fairness simulation reserves one verified source");
            fair.outcome(source,TrainedFarmSession.Outcome.CHANGED,clock+2,clock+2);clock+=2000;
        }
        check(fair.attempts()==10,"Continuously returning early jobs do not starve later jobs of the same action");
    }

    private static void pauseStopAndLifetime(){
        TrainedFarmSession s=recurring(job(0,0,10,20));
        changedAttempt(s,0,new boolean[]{true},1);
        s.observe(new boolean[]{true},4,4);s.pause();
        waiting(s.observe(new boolean[]{true},1004,1004),"Pause discards a partial returned-ready confirmation");
        next(s.observe(new boolean[]{true},2004,2004),0,"Two new observations after a clean pause can rearm");
        s.pause();
        check(!s.reserve(0,new boolean[]{true},2005,2005),"Pause invalidates a selected but undispatched action");
        waiting(s.observe(new boolean[]{true},3005,3005),"Pause also discards completed return evidence");
        next(s.observe(new boolean[]{true},4005,4005),0,"Fresh return confirmation can select after resume");
        check(s.reserve(0,new boolean[]{true},4006,4006),"Resumed action still requires an independent precheck");
        s.pause();
        check(s.reason()==TrainedFarmSession.Reason.VERIFICATION_UNAVAILABLE&&s.attempts()==2&&s.unconfirmed()==1,"Pause with a pending action retains its attempt and requires review");
        s.pause();
        reason(s.outcome(0,TrainedFarmSession.Outcome.CHANGED,4007,4007),TrainedFarmSession.Reason.VERIFICATION_UNAVAILABLE,"A late callback cannot resurrect paused unverified duty");
        check(s.unconfirmed()==1&&s.changes()==1,"Repeated pauses and late callbacks do not double-count uncertainty");

        TrainedFarmSession stopped=recurring(job(0,0,10,20));
        changedAttempt(stopped,0,new boolean[]{true},1);
        stopped.observe(new boolean[]{true},4,4);stopped.observe(new boolean[]{true},1004,1004);stopped.cancel();
        check(!stopped.reserve(0,new boolean[]{true},1005,1005)&&stopped.attempts()==1,"STOP cancels a rearmed selection without spending another attempt");
        reason(stopped.observe(new boolean[]{true},86400000L,86400000L),TrainedFarmSession.Reason.STOPPED,"STOP remains final across a full day of clock advances");
        TrainedFarmSession pendingStop=recurring(job(0,0,10,20));
        pendingStop.observe(new boolean[]{true},1,1);pendingStop.reserve(0,new boolean[]{true},2,2);pendingStop.cancel();
        reason(pendingStop.outcome(0,TrainedFarmSession.Outcome.CHANGED,3,3),TrainedFarmSession.Reason.STOPPED,"STOP discards late pending completions");
        check(pendingStop.attempts()==1&&pendingStop.changes()==0,"Pending STOP retains the reserved attempt without inventing a change");

        TrainedFarmSession fullDay=recurring(job(0,0,10,20));
        for(int hour=0;hour<24;hour+=2){
            changedAttempt(fullDay,0,new boolean[]{true},hour*3600000L+1);fullDay.pause();
        }
        check(fullDay.attempts()==12&&fullDay.changes()==12&&!fullDay.finished(),"The same ledger survives repeated cycles and clean pauses across twenty-two simulated hours");
        TrainedFarmSession.Decision last=fullDay.observe(new boolean[]{false},86399999L,86399999L);
        check(last.kind==TrainedFarmSession.Kind.WAIT&&last.delayMs==1,"Long-duty waiting cannot extend the original twenty-four-hour deadline");
        reason(fullDay.observe(new boolean[]{true},86400000L,86400000L),TrainedFarmSession.Reason.TIME_LIMIT,"The fixed twenty-four-hour limit stops even a ready target");
        check(fullDay.attempts()==12,"Time expiry preserves lifetime counts");

        TrainedFarmSession capped=recurring(job(0,0,10,20));
        for(int attempt=0;attempt<5000;attempt++)changedAttempt(capped,0,new boolean[]{true},attempt*15000L+1);
        check(capped.reason()==TrainedFarmSession.Reason.ATTEMPT_LIMIT&&capped.attempts()==5000&&capped.changes()==5000,"Five thousand verified visual cycles across twenty simulated hours end at the fixed lifetime cap");
        capped.pause();
        reason(capped.observe(new boolean[]{true},75000001L,75000001L),TrainedFarmSession.Reason.ATTEMPT_LIMIT,"Pause and rolling-window expiry cannot reset the lifetime cap");
        check(!capped.reserve(0,new boolean[]{true},75000002L,75000002L),"No gesture can exceed the lifetime cap");
    }

    private static void idleAndValidation(){
        TrainedFarmSession idle=recurring(job(0,0,10,20));
        long[] expected={5000,5000,10000,10000,10000,30000,30000};long clock=1;
        for(long delay:expected){
            TrainedFarmSession.Decision d=idle.observe(new boolean[]{false},clock,clock);
            check(d.kind==TrainedFarmSession.Kind.WAIT&&d.delayMs==delay,"Idle duty backs off from five to ten to thirty seconds");clock+=delay;
        }
        next(idle.observe(new boolean[]{true},clock,clock),0,"A fresh ready target remains immediately selectable after long idle");
        idle.reserve(0,new boolean[]{true},clock+1,clock+1);idle.outcome(0,TrainedFarmSession.Outcome.CHANGED,clock+2,clock+2);
        check(idle.observe(new boolean[]{false},clock+3,clock+3).delayMs==5000,"A verified appearance change restores responsive idle polling");
        TrainedFarmSession backward=recurring(job(0,0,10,20));backward.observe(new boolean[]{false},10,10);
        reason(backward.observe(new boolean[]{true},9,9),TrainedFarmSession.Reason.INVALID_TIME,"Clock rollback cannot reset long-duty time or rate budgets");
        reason(TrainedFarmSession.recurring(Collections.emptyList(),0,86400000L,5000,5000,0).observe(new boolean[0],1,1),TrainedFarmSession.Reason.COMPLETE,"An empty recurring queue completes immediately");
        check(recurring(job(0,0,10,20)).isRecurring(),"Recurring mode requires explicit factory opt-in");
        check(!new TrainedFarmSession(Arrays.asList(job(0,0,10,20)),0,300000,75,5000).isRecurring(),"Legacy constructors remain one-pass sessions");
        reject(()->TrainedFarmSession.recurring(Arrays.asList(job(0,0,10,20)),0,86400001L,5000,5000,0),"longer than twenty-four-hour duty");
        reject(()->TrainedFarmSession.recurring(Arrays.asList(job(0,0,10,20)),0,86400000L,5001,5000,0),"more than five thousand lifetime attempts");
        reject(()->TrainedFarmSession.recurring(Arrays.asList(job(0,0,10,20)),0,86400000L,0,5000,0),"zero lifetime attempts");
        reject(()->TrainedFarmSession.recurring(Arrays.asList(job(0,0,10,20)),0,86400000L,5000,999,0),"busy-loop scan interval");
        reject(()->TrainedFarmSession.recurring(Arrays.asList(job(0,0,10,20)),0,86400000L,5000,5000,Double.NaN),"invalid location tolerance");
        reject(()->new TrainedFarmSession(Arrays.asList(job(0,0,10,20)),0,86400000L,75,5000),"implicit long duty through legacy constructor");
        reject(()->new TrainedFarmSession(Arrays.asList(job(0,0,10,20)),0,300000,5000,5000),"implicit high budget through legacy constructor");
    }

    public static void main(String[] args){
        repeatedCycles();returnedReadyEvidence();maskingAndAmbiguity();blockedAndUnconfirmed();
        rollingRateAndFairness();pauseStopAndLifetime();idleAndValidation();
        System.out.println(checks+" recurring-session visual-cycle, 24-hour clock, rolling-budget and stop assertions passed");
    }
}
