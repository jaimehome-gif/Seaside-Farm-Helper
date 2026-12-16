package com.seaside.helper;

/**
 * Evidence gate for one foreground visual harvest. A single screenshot, a
 * temporary animation, an unchanged crop or a delayed old frame cannot prove
 * harvesting. This policy never dispatches a gesture or checks inventory.
 */
final class VisualHarvestSequence<T> {
    enum Decision { READ_AGAIN, VERIFIED_CHANGE, STILL_RIPE, UNCERTAIN }
    static final class FramePair<T> {
        final T previous,latest;
        private FramePair(T previous,T latest){this.previous=previous;this.latest=latest;}
    }
    private static final int MAX_READS=3;
    private static final long MAX_AGE_MS=5000;
    private final long gestureAt;
    private long latestFrame;
    private int reads,changedStreak,unchangedStreak;
    private FarmObjects.HarvestOutcome previous;
    private T previousImage,latestImage;
    private Decision terminal;
    private String explanation="Awaiting the first post-action screenshot";

    VisualHarvestSequence(long gestureAt){
        if(gestureAt<0)throw new IllegalArgumentException("Invalid gesture clock");
        this.gestureAt=gestureAt;this.latestFrame=gestureAt;
    }
    synchronized Decision observe(FarmObjects.HarvestOutcome state,long capturedAt,long now){
        return observe(state,capturedAt,now,null);
    }
    synchronized Decision observe(FarmObjects.HarvestOutcome state,long capturedAt,long now,T image){
        if(terminal!=null)return terminal;
        if(capturedAt<=gestureAt||capturedAt<=latestFrame||capturedAt>now
            ||now-capturedAt>MAX_AGE_MS){
            return fail("Post-action image was stale, duplicate, future-dated or pre-gesture");
        }
        latestFrame=capturedAt;reads++;
        // Keep the consecutive accepted images, not the first image of a
        // three-read sequence. An initial animation can be UNKNOWN while the
        // following two images show the same ready crop and stable tool.
        previousImage=latestImage;latestImage=image;
        if(state==null||state==FarmObjects.HarvestOutcome.NO_FRAME
            ||state==FarmObjects.HarvestOutcome.NOT_READY
            ||state==FarmObjects.HarvestOutcome.SCENE_CHANGED)
            return fail("Original crop, captured game view or landmarks were not verified");
        if(state==FarmObjects.HarvestOutcome.UNKNOWN){
            changedStreak=unchangedStreak=0;
            if(reads>=MAX_READS)return fail("Crop appearance never settled to a known state");
            explanation="Unknown post-action appearance; requiring another independent read";
            previous=state;return Decision.READ_AGAIN;
        }
        if(state.changed){
            changedStreak=state==previous?changedStreak+1:1;
            unchangedStreak=0;
            if(changedStreak>=2){
                explanation="Same locally changed crop state confirmed in two newer screenshots; inventory still unverified";
                return terminal=Decision.VERIFIED_CHANGE;
            }
        }else if(state==FarmObjects.HarvestOutcome.CROP_UNCHANGED){
            if(previous!=null&&previous.changed)
                return fail("Apparently changed crop returned to its ready appearance");
            unchangedStreak++;
            changedStreak=0;
            if(unchangedStreak>=2){
                explanation="Ready crop still present in two newer screenshots; selection may have opened a tool";
                return terminal=Decision.STILL_RIPE;
            }
        }else return fail("Unsupported harvest state");
        previous=state;
        if(reads>=MAX_READS)return fail("No two matching post-action crop states within three reads");
        explanation="Waiting for the crop image to settle before claiming a harvest";
        return Decision.READ_AGAIN;
    }
    synchronized void cancel(){if(terminal==null)fail("Session was stopped");}
    synchronized int reads(){return reads;}
    synchronized String reason(){return explanation;}
    synchronized Decision result(){return terminal;}
    synchronized FramePair<T> toolFrames(){
        return terminal==Decision.STILL_RIPE&&previousImage!=null&&latestImage!=null
            ?new FramePair<>(previousImage,latestImage):null;
    }
    private Decision fail(String why){
        previousImage=latestImage=null;
        explanation=why;return terminal=Decision.UNCERTAIN;
    }
}
