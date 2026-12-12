package com.seaside.helper;

public final class TrainedOutcomeGuardTest {
    private static int checks;
    private static void check(boolean ok,String msg){checks++;if(!ok)throw new AssertionError(msg);}
    private static int[] pattern(int seed) {
        int[] p=new int[64];
        for(int i=0;i<p.length;i++){
            int v=(i%2==0?24:170)+seed;
            p[i]=((v&255)<<16)|(((v+20)&255)<<8)|((v+10)&255);
        }
        return p;
    }
    public static void main(String[] args){
        int[] before=pattern(0),learned=pattern(0),changed=pattern(55);
        check(TrainedOutcomeGuard.compare(before,learned,before,before)==TrainedOutcomeGuard.State.UNCHANGED,"Two unchanged reads do not count progress");
        check(TrainedOutcomeGuard.compare(before,learned,changed,changed)==TrainedOutcomeGuard.State.CHANGED,"Two stable changed samples can count appearance");
        check(TrainedOutcomeGuard.compare(before,learned,before,changed)==TrainedOutcomeGuard.State.UNSTABLE,"Slow animation cannot claim a change");
        check(TrainedOutcomeGuard.compare(before,learned,changed,before)==TrainedOutcomeGuard.State.UNSTABLE,"Temporary popup or animation cannot count progress");
        check(TrainedOutcomeGuard.compare(before,learned,pattern(55),pattern(-50))==TrainedOutcomeGuard.State.UNSTABLE,"Two different non-ready appearances must settle");
        check(TrainedOutcomeGuard.compare(before,learned,new int[64],new int[64])==TrainedOutcomeGuard.State.UNSTABLE,"Black overlay cannot count as completion");
        check(TrainedOutcomeGuard.compare(before,learned,changed,null)==TrainedOutcomeGuard.State.UNAVAILABLE,"Missing second screenshot stops");
        check(TrainedOutcomeGuard.compare(before,learned,null,changed)==TrainedOutcomeGuard.State.UNAVAILABLE,"Missing first screenshot stops");
        check(TrainedOutcomeGuard.compare(before,learned,changed,new int[2])==TrainedOutcomeGuard.State.UNAVAILABLE,"Wrong frame length stops");
        check(TrainedOutcomeGuard.compare(before,pattern(55),changed,changed)==TrainedOutcomeGuard.State.UNAVAILABLE,"Invalid precondition cannot authorize outcome");
        check(TrainedOutcomeGuard.similar(before,before)&&!TrainedOutcomeGuard.similar(before,changed),"Similarity uses existing tight threshold");
        check(TrainedOutcomeGuard.textured(before)&&!TrainedOutcomeGuard.textured(new int[64]),"Flat pixels are not a confirmed changed target");
        int[] slightlyDifferent=before.clone();slightlyDifferent[7]^=0x00010101;
        check(TrainedOutcomeGuard.compare(before,learned,slightlyDifferent,slightlyDifferent)==TrainedOutcomeGuard.State.UNCHANGED,"Tiny visual noise is not progress");
        int[] unstable=changed.clone();unstable[0]^=0x00ffffff;unstable[1]^=0x00ffffff;
        check(TrainedOutcomeGuard.compare(before,learned,changed,unstable)==TrainedOutcomeGuard.State.UNSTABLE,"Localized violent motion cannot count as a settled result");
        System.out.println(checks+" trained post-action stability assertions passed");
    }
}
