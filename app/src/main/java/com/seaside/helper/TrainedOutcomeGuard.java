package com.seaside.helper;

/**
 * Requires two separate, stable post-action samples before calling a trained
 * action visually changed. An animation, covering overlay or flat colour is
 * not proof of a completed production task or inventory gain.
 *
 * All samples are local RGB pixels captured by the existing guarded pipeline.
 * This class does not inspect the app or authorize a new tap.
 */
final class TrainedOutcomeGuard {
    enum State { CHANGED, UNCHANGED, UNSTABLE, UNAVAILABLE }
    private static final int CELLS=64;

    static State compare(int[] before,int[] learned,int[] firstAfter,int[] secondAfter){
        if(!valid(before)||!valid(learned)||!valid(firstAfter)||!valid(secondAfter)
                ||!textured(before)||!textured(learned)||!similar(before,learned))
            return State.UNAVAILABLE;
        if(!settled(firstAfter,secondAfter))return State.UNSTABLE;
        boolean firstOriginal=similar(firstAfter,before)||similar(firstAfter,learned);
        boolean secondOriginal=similar(secondAfter,before)||similar(secondAfter,learned);
        if(firstOriginal&&secondOriginal)return State.UNCHANGED;
        if(!firstOriginal&&!secondOriginal&&textured(firstAfter)&&textured(secondAfter))
            return State.CHANGED;
        return State.UNSTABLE;
    }

    private static boolean valid(int[] pixels){return pixels!=null&&pixels.length==CELLS;}
    /** Keep the existing native matcher tolerance; do not accept a more permissive result. */
    static boolean similar(int[] a,int[] b){
        if(!valid(a)||!valid(b))return false;
        long sum=0;int large=0;
        for(int i=0;i<CELLS;i++){
            int rgbA=a[i],rgbB=b[i];
            int d=Math.abs(((rgbA>>16)&255)-((rgbB>>16)&255))
                +Math.abs(((rgbA>>8)&255)-((rgbB>>8)&255))
                +Math.abs((rgbA&255)-(rgbB&255));
            sum+=d;if(d>105)large++;
        }
        return sum<=CELLS*42&&large<=5;
    }

    /** A completed action must settle more tightly than a single learned-state match. */
    private static boolean settled(int[] a,int[] b){
        if(!valid(a)||!valid(b))return false;
        long sum=0;int large=0;
        for(int i=0;i<CELLS;i++){
            int d=Math.abs(((a[i]>>16)&255)-((b[i]>>16)&255))
                +Math.abs(((a[i]>>8)&255)-((b[i]>>8)&255))
                +Math.abs((a[i]&255)-(b[i]&255));
            sum+=d;
            if(d>65)large++;
        }
        return sum<=CELLS*22&&large<=1;
    }

    static boolean textured(int[] pixels){
        if(!valid(pixels))return false;
        long r=0,g=0,b=0;
        for(int v:pixels){r+=(v>>16)&255;g+=(v>>8)&255;b+=v&255;}
        r/=CELLS;g/=CELLS;b/=CELLS;
        long deviation=0;
        for(int v:pixels)deviation+=Math.abs(((v>>16)&255)-r)
            +Math.abs(((v>>8)&255)-g)+Math.abs((v&255)-b);
        return deviation>=CELLS*45;
    }
}
