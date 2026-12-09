package com.seaside.helper;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

public final class TrainedFarmSessionTest {
    private static int checks;
    private static void check(boolean value,String message){checks++;if(!value)throw new AssertionError(message);}
    private static TrainedFarmSession.Job job(int source,int action,double x,double y){return new TrainedFarmSession.Job(source,action,x,y);}
    private static TrainedFarmSession session(TrainedFarmSession.Job... jobs){return new TrainedFarmSession(Arrays.asList(jobs),0,300000,75,5000);}
    private static void reject(Runnable constructor,String message){try{constructor.run();throw new AssertionError("Accepted "+message);}catch(IllegalArgumentException expected){checks++;}}
    private static void kind(TrainedFarmSession.Decision d,TrainedFarmSession.Kind expected,String message){check(d.kind==expected,message+": "+d.kind+" / "+d.reason);}
    private static void next(TrainedFarmSession.Decision d,int source,String message){check(d.kind==TrainedFarmSession.Kind.NEXT&&d.sourceIndex==source,message+": "+d.kind+" / "+d.sourceIndex);}
    private static void reason(TrainedFarmSession.Decision d,TrainedFarmSession.Reason expected,String message){check(d.reason==expected,message+": "+d.reason);}

    public static void main(String[] args){
        TrainedFarmSession cycle=session(job(0,0,120,240),job(1,1,120,240));
        check(cycle.jobCount()==2,"Same-position Harvest and Plant both survive queue construction");
        next(cycle.observe(new boolean[]{true,false},1,1),0,"Ready harvest is selected");
        check(cycle.attempts()==0,"Selection alone does not invent a dispatched action");
        check(cycle.reserve(0,true,2,2),"Independent pre-tap frame reserves harvest");
        check(cycle.attempts()==1&&cycle.attempted(0)&&cycle.pendingSource()==0,"Reservation consumes the attempt before dispatch callback");
        reason(cycle.observe(new boolean[]{false,true},3,3),TrainedFarmSession.Reason.AWAITING_OUTCOME,"No dependent job starts before outcome");
        kind(cycle.outcome(0,TrainedFarmSession.Outcome.CHANGED,4,4),TrainedFarmSession.Kind.WAIT,"Appearance change requests a new full scan");
        check(cycle.changes()==1&&cycle.unconfirmed()==0,"Changed appearance is counted separately");
        reason(cycle.observe(new boolean[]{false,true},4,5),TrainedFarmSession.Reason.STALE_FRAME,"Post-tap evidence cannot double as the next independent scan");
        next(cycle.observe(new boolean[]{false,true},6,6),1,"Plant is eligible only when its own trained state now matches");
        check(!cycle.reserve(1,false,7,7)&&cycle.attempts()==1,"A changed precondition consumes no attempt");
        check(!cycle.reserve(1,true,8,8),"A failed precheck requires a new selection");
        next(cycle.observe(new boolean[]{false,true},9,9),1,"Fresh scan can select the still-unattempted plant");
        check(cycle.reserve(1,true,10,10),"Confirmed plant can be reserved once");
        reason(cycle.outcome(1,TrainedFarmSession.Outcome.UNCHANGED,11,11),TrainedFarmSession.Reason.PRODUCTION_UNCONFIRMED,"Unchanged production stops the session");
        check(cycle.attempts()==2&&cycle.changes()==1&&cycle.unconfirmed()==1,"Unconfirmed production is not a successful change");
        kind(cycle.observe(new boolean[]{true,true},12,12),TrainedFarmSession.Kind.FINISHED,"Finished session cannot reset its budget");

        TrainedFarmSession collected=session(job(0,2,300,400),job(1,3,300,400),job(2,11,300,400));
        check(collected.jobCount()==3,"Collect, Feed and Restock at one coordinate remain distinct candidates");
        next(collected.observe(new boolean[]{true,false,false},1,1),0,"Collect precedes later learned states");
        check(collected.reserve(0,true,2,2),"Collection reservation");
        collected.outcome(0,TrainedFarmSession.Outcome.CHANGED,3,3);
        next(collected.observe(new boolean[]{false,true,false},4,4),1,"Fresh feeding readiness survives collection");
        check(collected.reserve(1,true,5,5),"Feed reservation");
        collected.outcome(1,TrainedFarmSession.Outcome.CHANGED,6,6);
        next(collected.observe(new boolean[]{false,false,true},7,7),2,"Restock readiness is selected from its own fresh evidence");
        check(collected.reserve(2,true,8,8),"Restock reservation");
        reason(collected.outcome(2,TrainedFarmSession.Outcome.CHANGED,9,9),TrainedFarmSession.Reason.COMPLETE,"Every distinct candidate has one attempt");

        TrainedFarmSession ambiguous=session(job(0,0,100,200),job(1,1,100,200));
        reason(ambiguous.observe(new boolean[]{true,true},1,1),TrainedFarmSession.Reason.AMBIGUOUS_STATE,"Contradictory learned states at one place cannot authorize a tap");
        check(ambiguous.attempts()==0,"Ambiguity sends no attempt");
        TrainedFarmSession unchanged=session(job(0,0,100,200),job(1,1,100,200));
        unchanged.observe(new boolean[]{true,false},1,1);unchanged.reserve(0,true,2,2);unchanged.outcome(0,TrainedFarmSession.Outcome.UNCHANGED,3,3);
        reason(unchanged.observe(new boolean[]{true,true},4,4),TrainedFarmSession.Reason.AMBIGUOUS_STATE,"An attempted but unchanged harvest still conflicts with planting readiness");

        List<TrainedFarmSession.Job> close=Arrays.asList(job(0,0,100,200),job(1,1,110,203));
        TrainedFarmSession tolerance=new TrainedFarmSession(close,0,300000,75,5000,12);
        reason(tolerance.observe(new boolean[]{true,true},1,1),TrainedFarmSession.Reason.AMBIGUOUS_STATE,"Separately recorded nearby phases share the service's location tolerance");
        check(tolerance.attempts()==0,"Nearby ambiguity sends no attempt");
        TrainedFarmSession adjacent=new TrainedFarmSession(Arrays.asList(job(0,0,100,200),job(1,1,113,200)),0,300000,75,5000,12);
        next(adjacent.observe(new boolean[]{true,true},1,1),0,"Independent adjacent jobs outside the location tolerance remain eligible");
        check(adjacent.reserve(0,new boolean[]{true,true},2,2),"Fresh whole-frame evidence preserves nonoverlapping jobs");
        TrainedFarmSession precheck=new TrainedFarmSession(close,0,300000,75,5000,12);
        precheck.observe(new boolean[]{true,false},1,1);
        check(!precheck.reserve(0,new boolean[]{true,true},2,2),"Conflicting phase appearing only in the pre-tap frame blocks dispatch");
        check(precheck.reason()==TrainedFarmSession.Reason.AMBIGUOUS_STATE&&precheck.attempts()==0,"Fresh pre-tap ambiguity ends the session without consuming an action");
        TrainedFarmSession staleAmbiguity=new TrainedFarmSession(close,0,300000,75,5000,12);
        staleAmbiguity.observe(new boolean[]{true,false},1,1);
        check(!staleAmbiguity.reserve(0,new boolean[]{true,true},1,2)&&!staleAmbiguity.finished(),"A stale ambiguous frame cannot terminate a live session");
        staleAmbiguity.observe(new boolean[]{true,false},3,3);
        check(staleAmbiguity.reserve(0,new boolean[]{true,false},4,4),"A fresh unambiguous precheck can follow rejected stale evidence");
        staleAmbiguity.outcome(0,TrainedFarmSession.Outcome.CHANGED,5,5);
        staleAmbiguity.observe(new boolean[]{false,true},6,6);
        check(!staleAmbiguity.reserve(1,new boolean[]{true,true},7,7)&&staleAmbiguity.reason()==TrainedFarmSession.Reason.AMBIGUOUS_STATE,"Pre-tap ambiguity includes already-attempted prerequisite states");
        TrainedFarmSession invalidPrecheck=new TrainedFarmSession(close,0,300000,75,5000,12);
        invalidPrecheck.observe(new boolean[]{true,false},1,1);
        check(!invalidPrecheck.reserve(0,new boolean[]{true},2,2)&&invalidPrecheck.reason()==TrainedFarmSession.Reason.INVALID_SCAN,"Truncated pre-tap readiness cannot omit a conflicting phase");

        TrainedFarmSession duplicate=session(job(0,0,100.1,200.1),job(1,0,100.2,200.2),job(2,1,100.2,200.2));
        check(duplicate.jobCount()==2,"Same-action duplicate sample positions collapse without removing the different action");
        ArrayList<TrainedFarmSession.Job> mutable=new ArrayList<>();mutable.add(job(0,0,100,200));
        TrainedFarmSession snapshot=new TrainedFarmSession(mutable,0,10000,1,1000);mutable.clear();
        check(snapshot.jobCount()==1,"Caller mutations cannot rewrite an active session");

        List<TrainedFarmSession.Job> dense=new ArrayList<>();int[] actions={0,2,1,3,11};
        for(int group=0;group<actions.length;group++)for(int i=0;i<50;i++)dense.add(job(dense.size(),actions[group],100+i*10,100+group*100));
        TrainedFarmSession fair=new TrainedFarmSession(dense,0,300000,75,5000);boolean[] ready=new boolean[250];Arrays.fill(ready,true);
        check(fair.jobCount()==250,"All trained candidates survive before fair selection; no first-75 truncation");
        long clock=1;int[] selectedCounts=new int[5];
        for(int attempt=0;attempt<75;attempt++){
            TrainedFarmSession.Decision d=fair.observe(ready,clock,clock);clock++;
            check(d.kind==TrainedFarmSession.Kind.NEXT,"Dense queue supplies a ready unattempted job");
            int group=d.sourceIndex/50;selectedCounts[group]++;
            if(attempt<5)check(d.sourceIndex==attempt*50,"The first five attempts cover every allowed action");
            check(fair.reserve(d.sourceIndex,true,clock,clock),"Dense queue reserves each source once");clock++;
            TrainedFarmSession.Decision outcome=fair.outcome(d.sourceIndex,TrainedFarmSession.Outcome.CHANGED,clock,clock);clock++;
            if(attempt<74)kind(outcome,TrainedFarmSession.Kind.WAIT,"Dense queue requires a fresh scan after each action");
            else reason(outcome,TrainedFarmSession.Reason.ATTEMPT_LIMIT,"Existing 75-attempt ceiling remains final");
        }
        check(Arrays.equals(selectedCounts,new int[]{15,15,15,15,15}),"Harvest and Collect cannot starve Plant, Feed or Restock");
        check(fair.attempts()==75&&fair.changes()==75,"Attempt and appearance counts match recorded evidence");
        kind(fair.observe(ready,clock,clock),TrainedFarmSession.Kind.FINISHED,"More ready candidates cannot automatically reset the budget");
        check(!fair.reserve(200,true,clock+1,clock+1),"No repeated or excess reservation after the ceiling");

        TrainedFarmSession waiting=new TrainedFarmSession(Arrays.asList(job(0,0,10,20),job(1,2,30,40)),100,12100,50,5000);
        TrainedFarmSession.Decision idle=waiting.observe(new boolean[]{false,false},101,101);
        check(idle.kind==TrainedFarmSession.Kind.WAIT&&idle.delayMs==5000,"Empty initial scan waits within the existing foreground budget");
        next(waiting.observe(new boolean[]{false,true},5101,5101),1,"A later fresh frame can make an unattempted target ready");
        waiting.reserve(1,true,5102,5102);waiting.outcome(1,TrainedFarmSession.Outcome.CHANGED,5103,5103);
        reason(waiting.observe(new boolean[]{false,true},5104,5104),TrainedFarmSession.Reason.WAITING_FOR_READY,"An attempted ready target is never tapped again");
        check(waiting.attempts()==1,"Waiting does not reset attempt history");
        TrainedFarmSession.Decision lastWait=waiting.observe(new boolean[]{false,true},12099,12099);
        check(lastWait.kind==TrainedFarmSession.Kind.WAIT&&lastWait.delayMs==1,"Waiting never extends the fixed deadline");
        reason(waiting.observe(new boolean[]{true,true},12100,12100),TrainedFarmSession.Reason.TIME_LIMIT,"A ready target at the deadline cannot run");

        TrainedFarmSession stale=session(job(0,0,10,20),job(1,2,30,40));
        reason(stale.observe(new boolean[]{true,true},1,6002),TrainedFarmSession.Reason.STALE_FRAME,"Old screen evidence cannot select a target");
        reason(stale.observe(new boolean[]{true,true},7000,6003),TrainedFarmSession.Reason.STALE_FRAME,"Future-dated screen evidence cannot select a target");
        next(stale.observe(new boolean[]{true,true},6004,6004),0,"Fresh evidence can follow rejected stale reads");
        check(!stale.reserve(0,true,6004,6005)&&stale.attempts()==0,"Selection frame cannot authorize dispatch");
        stale.observe(new boolean[]{true,true},6006,6006);
        check(stale.reserve(0,true,6007,6007),"A new independent frame authorizes one reservation");
        reason(stale.outcome(1,TrainedFarmSession.Outcome.CHANGED,6008,6008),TrainedFarmSession.Reason.AWAITING_OUTCOME,"Wrong target cannot supply an outcome");
        reason(stale.outcome(0,TrainedFarmSession.Outcome.CHANGED,6007,6009),TrainedFarmSession.Reason.STALE_FRAME,"Pre-dispatch image cannot prove a post-action change");
        check(stale.changes()==0&&stale.pendingSource()==0,"Stale outcome does not invent progress or release the pending attempt");
        stale.outcome(0,TrainedFarmSession.Outcome.CHANGED,6010,6010);
        stale.outcome(0,TrainedFarmSession.Outcome.CHANGED,6011,6011);
        check(stale.changes()==1,"Duplicate result callback cannot count twice");

        TrainedFarmSession delayed=session(job(0,0,10,20),job(1,2,30,40));
        delayed.observe(new boolean[]{true,true},1000,2000);
        check(!delayed.reserve(0,true,1500,2001),"A different cached frame captured before selection is not independent evidence");
        delayed.observe(new boolean[]{true,true},2002,3000);
        check(delayed.reserve(0,true,3001,4000),"A frame captured after selection can reserve within freshness limit");
        reason(delayed.outcome(0,TrainedFarmSession.Outcome.CHANGED,3500,4001),TrainedFarmSession.Reason.STALE_FRAME,"A newer frame captured before reservation is not post-action evidence");
        check(delayed.changes()==0,"Pre-dispatch cached pixels cannot report an outcome");

        for(int action:new int[]{1,3,11}){
            TrainedFarmSession production=session(job(0,action,10,20),job(1,0,30,40));
            production.observe(new boolean[]{true,false},1,1);production.reserve(0,true,2,2);
            reason(production.outcome(0,TrainedFarmSession.Outcome.UNCHANGED,3,3),TrainedFarmSession.Reason.PRODUCTION_UNCONFIRMED,"Every production action stops on unchanged appearance");
        }
        TrainedFarmSession unavailable=session(job(0,0,10,20),job(1,2,30,40));
        unavailable.observe(new boolean[]{true,false},1,1);unavailable.reserve(0,true,2,2);
        reason(unavailable.outcome(0,TrainedFarmSession.Outcome.UNAVAILABLE,-1,3),TrainedFarmSession.Reason.VERIFICATION_UNAVAILABLE,"Unreadable post-action screen stops even a harvest");
        check(unavailable.unconfirmed()==1&&unavailable.changes()==0,"No image cannot be counted as changed pixels");
        TrainedFarmSession phantom=session(job(0,0,10,20));
        phantom.outcome(0,TrainedFarmSession.Outcome.CHANGED,1,1);
        check(phantom.attempts()==0&&phantom.changes()==0,"Outcome without a reservation creates no phantom action");
        phantom.observe(new boolean[]{true},2,2);phantom.reserve(0,true,3,3);phantom.cancel();
        reason(phantom.outcome(0,TrainedFarmSession.Outcome.CHANGED,4,4),TrainedFarmSession.Reason.STOPPED,"STOP ignores an in-flight completion");
        check(phantom.attempts()==1&&phantom.changes()==0&&!phantom.reserve(0,true,5,5),"STOP retains attempt history and prevents any later dispatch");
        TrainedFarmSession cancelled=session(job(0,0,10,20));cancelled.observe(new boolean[]{true},1,1);cancelled.cancel();
        check(!cancelled.reserve(0,true,2,2)&&cancelled.attempts()==0,"STOP between selection and dispatch cancels the action");
        TrainedFarmSession backward=session(job(0,0,10,20));backward.observe(new boolean[]{false},10,10);
        reason(backward.observe(new boolean[]{true},9,9),TrainedFarmSession.Reason.INVALID_TIME,"Clock rollback cannot extend a session");
        reason(session(job(1,0,10,20)).observe(new boolean[]{true},1,1),TrainedFarmSession.Reason.INVALID_SCAN,"Truncated readiness arrays cannot authorize jobs");
        reason(new TrainedFarmSession(Collections.emptyList(),0,10000,1,1000).observe(new boolean[0],1,1),TrainedFarmSession.Reason.COMPLETE,"An empty queue completes without action");

        reject(()->session(job(0,0,10,20),job(0,2,30,40)),"duplicate source identity");
        reject(()->session(job(0,12,10,20)),"unapproved action category");
        reject(()->session(job(-1,0,10,20)),"negative source index");
        reject(()->session(job(250,0,10,20)),"oversized source index");
        reject(()->session(job(0,0,Double.NaN,20)),"NaN coordinate");
        reject(()->session(job(0,0,10,Double.POSITIVE_INFINITY)),"infinite coordinate");
        reject(()->session(job(0,0,-1,20)),"negative coordinate");
        reject(()->session(job(0,0,10000,20)),"out-of-range coordinate");
        reject(()->new TrainedFarmSession(Collections.nCopies(251,job(0,0,1,1)),0,1000,1,1000),"oversized candidate list");
        reject(()->new TrainedFarmSession(dense,0,300001,75,5000),"extended session duration");
        reject(()->new TrainedFarmSession(dense,0,300000,76,5000),"extended attempt budget");
        reject(()->new TrainedFarmSession(dense,-1,1000,1,1000),"negative start time");
        reject(()->new TrainedFarmSession(dense,1000,1000,1,1000),"empty session duration");
        reject(()->new TrainedFarmSession(dense,0,1000,0,1000),"empty attempt budget");
        reject(()->new TrainedFarmSession(dense,0,1000,1,0),"unbounded busy-loop rescan");
        reject(()->new TrainedFarmSession(dense,0,1000,1,1000,Double.NaN),"nonfinite location tolerance");
        reject(()->new TrainedFarmSession(dense,0,1000,1,1000,-1),"negative location tolerance");
        System.out.println(checks+" trained-session queue and fresh-evidence assertions passed");
    }
}
