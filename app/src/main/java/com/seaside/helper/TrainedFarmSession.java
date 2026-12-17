package com.seaside.helper;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** A bounded queue of approved, trained jobs. It never authorizes a gesture by itself.
 * The service supplies fresh readiness and checks foreground, geometry, landmarks,
 * overlay, and spending warnings independently before reserving each attempt.
 * CHANGED records appearance evidence, not inventory, planting, or production success.
 */
final class TrainedFarmSession {
    static final int MAX_JOBS=250,MAX_ATTEMPTS=75;
    static final long MAX_DURATION_MS=300000,MAX_FRAME_AGE_MS=5000;
    static final int MAX_RECURRING_ATTEMPTS=5000,ROLLING_ATTEMPT_LIMIT=75;
    static final long MAX_RECURRING_DURATION_MS=86400000L,ROLLING_WINDOW_MS=300000L,MIN_REARM_SPACING_MS=1000L;
    private static final int[] ACTION_ORDER={0,2,1,3,11};

    enum Kind {NEXT,WAIT,FINISHED}
    enum Outcome {CHANGED,UNCHANGED,UNAVAILABLE}
    enum Reason {
        READY,WAITING_FOR_READY,WAITING_FOR_REARM,ROLLING_LIMIT,FRESH_SCAN_REQUIRED,AWAITING_OUTCOME,STALE_FRAME,
        COMPLETE,ATTEMPT_LIMIT,TIME_LIMIT,STOPPED,INVALID_TIME,INVALID_SCAN,
        AMBIGUOUS_STATE,PRODUCTION_UNCONFIRMED,VERIFICATION_UNAVAILABLE,ALL_JOBS_BLOCKED
    }
    private enum JobState {UNTRIED,PENDING,WAITING_RETURN,REARMED,BLOCKED}
    static final class Job {
        final int sourceIndex,action;
        final double x,y;
        Job(int sourceIndex,int action,double x,double y){
            this.sourceIndex=sourceIndex;this.action=action;this.x=x;this.y=y;
        }
    }
    static final class Decision {
        final Kind kind;
        final int sourceIndex;
        final long delayMs;
        final Reason reason;
        private Decision(Kind kind,int sourceIndex,long delayMs,Reason reason){
            this.kind=kind;this.sourceIndex=sourceIndex;this.delayMs=delayMs;this.reason=reason;
        }
    }

    private final List<Job> jobs=new ArrayList<>();
    private final Job[] bySource=new Job[MAX_JOBS];
    private final boolean[] attempted=new boolean[MAX_JOBS];
    private final JobState[] states=new JobState[MAX_JOBS];
    private final long[] changedAt=new long[MAX_JOBS],firstReturnFrame=new long[MAX_JOBS];
    private final int[] nextJobPosition=new int[ACTION_ORDER.length];
    private final ArrayDeque<Long> recentAttempts=new ArrayDeque<>();
    private final long startMs,deadlineMs,waitMs;
    private final int maxAttempts;
    private final boolean recurring;
    private final double locationRadiusPx;
    private long lastNow,lastFrame=-1,selectionFrame=-1,selectionAt=-1,reservedFrame=-1,reservedAt=-1;
    private int maxSource=-1,selected=-1,pending=-1,nextAction,attemptCount,changeCount,unconfirmedCount,idleScans;
    private Reason finished;

    TrainedFarmSession(List<Job> candidates,long startMs,long deadlineMs,int maxAttempts,long waitMs){
        this(candidates,startMs,deadlineMs,maxAttempts,waitMs,0);
    }
    TrainedFarmSession(List<Job> candidates,long startMs,long deadlineMs,int maxAttempts,long waitMs,double locationRadiusPx){
        this(candidates,startMs,deadlineMs,maxAttempts,waitMs,locationRadiusPx,false);
    }

    /** Explicit long-duty opt-in. Keep this object through clean pauses; constructing a
     * replacement would erase the attempt and ambiguous-result ledger. The caller owns
     * foreground supervision and must supply a full, unmasked readiness array.
     */
    static TrainedFarmSession recurring(List<Job> candidates,long startMs,long deadlineMs,int lifetimeAttemptLimit,long waitMs,double locationRadiusPx){
        return new TrainedFarmSession(candidates,startMs,deadlineMs,lifetimeAttemptLimit,waitMs,locationRadiusPx,true);
    }

    private TrainedFarmSession(List<Job> candidates,long startMs,long deadlineMs,int maxAttempts,long waitMs,double locationRadiusPx,boolean recurring){
        require(candidates!=null&&candidates.size()<=MAX_JOBS,"Too many trained candidates");
        require(startMs>=0&&deadlineMs>startMs&&deadlineMs-startMs<=(recurring?MAX_RECURRING_DURATION_MS:MAX_DURATION_MS),"Invalid session duration");
        require(maxAttempts>0&&maxAttempts<=(recurring?MAX_RECURRING_ATTEMPTS:MAX_ATTEMPTS),"Invalid attempt budget");
        require(waitMs>=1000&&waitMs<=30000,"Invalid rescan delay");
        require(Double.isFinite(locationRadiusPx)&&locationRadiusPx>=0&&locationRadiusPx<=1000,"Invalid location tolerance");
        this.startMs=startMs;this.deadlineMs=deadlineMs;this.maxAttempts=maxAttempts;this.waitMs=waitMs;lastNow=startMs;
        this.locationRadiusPx=locationRadiusPx;this.recurring=recurring;
        Set<Integer> sources=new HashSet<>();Set<String> locations=new HashSet<>();
        for(Job job:candidates){
            require(job!=null&&job.sourceIndex>=0&&job.sourceIndex<MAX_JOBS&&sources.add(job.sourceIndex),"Invalid candidate identity");
            require(actionPosition(job.action)>=0&&Double.isFinite(job.x)&&Double.isFinite(job.y)&&job.x>=0&&job.y>=0&&job.x<10000&&job.y<10000,"Invalid trained job");
            maxSource=Math.max(maxSource,job.sourceIndex);
            // Distinct actions at one place are necessary for harvest -> plant and collect -> feed/restock.
            String key=job.action+":"+Math.round((float)job.x)+":"+Math.round((float)job.y);
            if(!locations.add(key))continue;
            Job copy=new Job(job.sourceIndex,job.action,job.x,job.y);jobs.add(copy);bySource[copy.sourceIndex]=copy;
            states[copy.sourceIndex]=JobState.UNTRIED;firstReturnFrame[copy.sourceIndex]=-1;
        }
    }

    Decision observe(boolean[] readyBySource,long frameMs,long nowMs){
        return observe(readyBySource,readyBySource,frameMs,nowMs);
    }

    /** fullReady is unmasked visual evidence; selectable only excludes unsafe tap
     * positions (for example, under the helper panel). A masked false must never be
     * treated as evidence that a previously attempted target changed state.
     */
    Decision observe(boolean[] fullReady,boolean[] selectable,long frameMs,long nowMs){
        if(!checkTime(nowMs))return terminal();
        if(pending>=0)return waiting(waitMs,Reason.AWAITING_OUTCOME,nowMs);
        if(attemptCount>=maxAttempts)return finish(Reason.ATTEMPT_LIMIT);
        if(jobs.isEmpty()||(!recurring&&!hasUnattempted()))return finish(Reason.COMPLETE);
        if(recurring&&blockedJobs()==jobs.size())return finish(Reason.ALL_JOBS_BLOCKED);
        if(!validScan(fullReady)||!validScan(selectable)||fullReady.length!=selectable.length)return finish(Reason.INVALID_SCAN);
        clearSelection();
        if(!fresh(frameMs,nowMs)||frameMs<=lastFrame)return waiting(waitMs,Reason.STALE_FRAME,nowMs);
        lastFrame=frameMs;
        // Conflicting learned states at the same place are not a usable prerequisite.
        if(ambiguous(fullReady))return finish(Reason.AMBIGUOUS_STATE);
        if(recurring){
            updateReturnEvidence(fullReady,frameMs);
            long rateWait=rollingWait(nowMs);
            if(rateWait>0)return waiting(Math.min(30000L,rateWait),Reason.ROLLING_LIMIT,nowMs);
        }
        for(int offset=0;offset<ACTION_ORDER.length;offset++){
            int position=(nextAction+offset)%ACTION_ORDER.length,action=ACTION_ORDER[position];
            for(int i=0;i<jobs.size();i++){
                Job job=jobs.get((i+(recurring?nextJobPosition[position]:0))%jobs.size());
                if(job.action==action&&canAttempt(job.sourceIndex)&&fullReady[job.sourceIndex]&&selectable[job.sourceIndex]){
                    selected=job.sourceIndex;selectionFrame=frameMs;selectionAt=nowMs;
                    idleScans=0;
                    return new Decision(Kind.NEXT,selected,0,Reason.READY);
                }
            }
        }
        return waiting(idleDelay(),recurring&&!hasUnattempted()?Reason.WAITING_FOR_REARM:Reason.WAITING_FOR_READY,nowMs);
    }

    /** Call only after an independent current-image and safety check, immediately before dispatch.
     * A refused/cancelled gesture remains attempted. Recurring duty requires the whole
     * readiness array so the independent frame also checks conflicting phases.
     */
    boolean reserve(int sourceIndex,boolean readyNow,long freshFrameMs,long nowMs){
        if(recurring){clearSelection();return false;}
        if(!reservationFrame(sourceIndex,freshFrameMs,nowMs))return false;
        return reserveReady(sourceIndex,readyNow,freshFrameMs,nowMs);
    }

    /** Production integration uses the whole fresh readiness array so a newly
     * ambiguous phase cannot pass merely because the selected template matches.
     */
    boolean reserve(int sourceIndex,boolean[] readyBySource,long freshFrameMs,long nowMs){
        if(!reservationFrame(sourceIndex,freshFrameMs,nowMs))return false;
        if(!validScan(readyBySource)){finish(Reason.INVALID_SCAN);return false;}
        if(ambiguous(readyBySource)){finish(Reason.AMBIGUOUS_STATE);return false;}
        if(recurring)invalidateAbsentReturns(readyBySource);
        return reserveReady(sourceIndex,readyBySource[sourceIndex],freshFrameMs,nowMs);
    }

    private boolean reservationFrame(int sourceIndex,long freshFrameMs,long nowMs){
        if(!checkTime(nowMs)||pending>=0||attemptCount>=maxAttempts||sourceIndex!=selected||sourceIndex<0||sourceIndex>=MAX_JOBS)return false;
        if(recurring&&rollingWait(nowMs)>0){clearSelection();return false;}
        if(!fresh(freshFrameMs,nowMs)||freshFrameMs<=selectionAt||freshFrameMs<=selectionFrame||freshFrameMs<=lastFrame){clearSelection();return false;}
        lastFrame=freshFrameMs;
        return true;
    }
    private boolean reserveReady(int sourceIndex,boolean readyNow,long freshFrameMs,long nowMs){
        if(!readyNow){clearSelection();return false;}
        Job job=bySource[sourceIndex];if(job==null||!canAttempt(sourceIndex))return false;
        attempted[sourceIndex]=true;attemptCount++;pending=sourceIndex;reservedFrame=freshFrameMs;reservedAt=nowMs;
        states[sourceIndex]=JobState.PENDING;firstReturnFrame[sourceIndex]=-1;idleScans=0;
        if(recurring)recentAttempts.addLast(nowMs);
        int action=actionPosition(job.action);
        if(recurring)nextJobPosition[action]=(jobs.indexOf(job)+1)%jobs.size();
        clearSelection();nextAction=(action+1)%ACTION_ORDER.length;
        return true;
    }

    /** Post-action evidence must come from a newer frame. An old or unrelated callback is ignored. */
    Decision outcome(int sourceIndex,Outcome outcome,long frameMs,long nowMs){
        if(!checkTime(nowMs))return terminal();
        if(pending<0||sourceIndex!=pending)return waiting(waitMs,pending<0?Reason.FRESH_SCAN_REQUIRED:Reason.AWAITING_OUTCOME,nowMs);
        if(outcome==null||outcome==Outcome.UNAVAILABLE){unconfirmedCount++;return finish(Reason.VERIFICATION_UNAVAILABLE);}
        if(!fresh(frameMs,nowMs)||frameMs<=reservedAt||frameMs<=reservedFrame||frameMs<=lastFrame)return waiting(waitMs,Reason.STALE_FRAME,nowMs);
        lastFrame=frameMs;
        Job job=bySource[pending];pending=-1;reservedFrame=reservedAt=-1;
        if(outcome==Outcome.CHANGED){
            changeCount++;states[sourceIndex]=JobState.WAITING_RETURN;changedAt[sourceIndex]=nowMs;firstReturnFrame[sourceIndex]=-1;idleScans=0;
        }
        else {
            unconfirmedCount++;states[sourceIndex]=JobState.BLOCKED;
            if(production(job.action))return finish(Reason.PRODUCTION_UNCONFIRMED);
        }
        if(attemptCount>=maxAttempts)return finish(Reason.ATTEMPT_LIMIT);
        if(!recurring&&!hasUnattempted())return finish(Reason.COMPLETE);
        if(recurring&&blockedJobs()==jobs.size())return finish(Reason.ALL_JOBS_BLOCKED);
        // Read every candidate again; the pre-action list cannot establish a dependent job's new state.
        return waiting(0,Reason.FRESH_SCAN_REQUIRED,nowMs);
    }

    /** A clean pause keeps all budgets and blocked jobs. On resumption two new ready
     * reads are required for an attempted target, even if it was previously rearmed.
     * An interruption while an action awaits verification requires manual review.
     */
    void pause(){
        if(finished!=null)return;
        clearSelection();
        if(pending>=0){unconfirmedCount++;finish(Reason.VERIFICATION_UNAVAILABLE);return;}
        if(recurring)for(Job job:jobs){
            int source=job.sourceIndex;firstReturnFrame[source]=-1;
            if(states[source]==JobState.REARMED)states[source]=JobState.WAITING_RETURN;
        }
    }

    void cancel(){if(finished==null)finish(Reason.STOPPED);}
    int attempts(){return attemptCount;}
    int changes(){return changeCount;}
    int unconfirmed(){return unconfirmedCount;}
    int jobCount(){return jobs.size();}
    int pendingSource(){return pending;}
    boolean isRecurring(){return recurring;}
    int blockedJobs(){int count=0;for(Job job:jobs)if(states[job.sourceIndex]==JobState.BLOCKED)count++;return count;}
    boolean attempted(int sourceIndex){return sourceIndex>=0&&sourceIndex<MAX_JOBS&&attempted[sourceIndex];}
    boolean finished(){return finished!=null;}
    Reason reason(){return finished;}

    private boolean checkTime(long nowMs){
        if(finished!=null)return false;
        if(nowMs<startMs||nowMs<lastNow){finish(Reason.INVALID_TIME);return false;}
        lastNow=nowMs;
        if(nowMs>=deadlineMs){finish(Reason.TIME_LIMIT);return false;}
        return true;
    }
    private boolean hasUnattempted(){for(Job job:jobs)if(!attempted[job.sourceIndex])return true;return false;}
    private boolean canAttempt(int source){return !attempted[source]||(recurring&&states[source]==JobState.REARMED);}
    private boolean validScan(boolean[] ready){return ready!=null&&ready.length>maxSource&&ready.length<=MAX_JOBS;}
    private void clearSelection(){selected=-1;selectionFrame=selectionAt=-1;}
    private void updateReturnEvidence(boolean[] fullReady,long frameMs){
        invalidateAbsentReturns(fullReady);
        for(Job job:jobs){
            int source=job.sourceIndex;
            if(states[source]!=JobState.WAITING_RETURN||!fullReady[source]||frameMs<=changedAt[source])continue;
            if(firstReturnFrame[source]<0)firstReturnFrame[source]=frameMs;
            else if(frameMs-firstReturnFrame[source]>=MIN_REARM_SPACING_MS)states[source]=JobState.REARMED;
        }
    }
    private void invalidateAbsentReturns(boolean[] fullReady){
        for(Job job:jobs){
            int source=job.sourceIndex;
            if(!fullReady[source]&&(states[source]==JobState.WAITING_RETURN||states[source]==JobState.REARMED)){
                states[source]=JobState.WAITING_RETURN;firstReturnFrame[source]=-1;
            }
        }
    }
    private long rollingWait(long nowMs){
        while(!recentAttempts.isEmpty()&&nowMs-recentAttempts.peekFirst()>=ROLLING_WINDOW_MS)recentAttempts.removeFirst();
        return recentAttempts.size()<ROLLING_ATTEMPT_LIMIT?0:ROLLING_WINDOW_MS-(nowMs-recentAttempts.peekFirst());
    }
    private long idleDelay(){
        if(!recurring)return waitMs;
        if(idleScans<6)idleScans++;
        return Math.max(waitMs,idleScans<=2?5000L:idleScans<=5?10000L:30000L);
    }
    private Decision waiting(long delay,Reason reason,long nowMs){return new Decision(Kind.WAIT,-1,Math.min(delay,deadlineMs-nowMs),reason);}
    private Decision finish(Reason reason){if(finished==null)finished=reason;selected=pending=-1;selectionFrame=selectionAt=reservedFrame=reservedAt=-1;return terminal();}
    private Decision terminal(){return new Decision(Kind.FINISHED,-1,0,finished);}
    private static boolean fresh(long frameMs,long nowMs){return frameMs>=0&&frameMs<=nowMs&&nowMs-frameMs<=MAX_FRAME_AGE_MS;}
    private boolean samePlace(Job a,Job b){
        if(locationRadiusPx>0)return Math.hypot(a.x-b.x,a.y-b.y)<=locationRadiusPx;
        return Math.round((float)a.x)==Math.round((float)b.x)&&Math.round((float)a.y)==Math.round((float)b.y);
    }
    private boolean ambiguous(boolean[] readyBySource){
        for(int i=0;i<jobs.size();i++){
            Job a=jobs.get(i);if(!readyBySource[a.sourceIndex])continue;
            for(int j=i+1;j<jobs.size();j++){
                Job b=jobs.get(j);
                if(a.action!=b.action&&readyBySource[b.sourceIndex]&&samePlace(a,b))return true;
            }
        }
        return false;
    }
    private static boolean production(int action){return action==1||action==3||action==11;}
    private static int actionPosition(int action){for(int i=0;i<ACTION_ORDER.length;i++)if(ACTION_ORDER[i]==action)return i;return -1;}
    private static void require(boolean condition,String message){if(!condition)throw new IllegalArgumentException(message);}
}
