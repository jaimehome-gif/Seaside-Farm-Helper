package com.seaside.helper;

import java.util.List;

/**
 * Fail-closed exception for text-free main-farm screenshots. An image-only
 * game should not be rejected merely because ML Kit finds no words, but this
 * fallback is ONLY for a strongly confirmed visual farm and never extends
 * semantic clicks, reward collection, planting, purchases or trained tasks.
 *
 * A no-text match is an additional hypothesis, not proof that every game
 * overlay is absent. The caller must still check game foreground, screenshot
 * freshness, Android warnings, two independent frames and target landmarks.
 */
final class FarmVisualGate {
    enum Reason { STRONG_FARM, TEXT_PRESENT, WRONG_SCREEN, WEAK_IMAGE,
                  WEAK_LANDMARKS, UNSAFE_UI, POSSIBLE_MODAL }
    private FarmVisualGate(){}

    static Reason assess(ScreenContext screen,List<MissionRows.Line> ocr,
                         FarmObjects.Result scene,int[] pixels,int width,int height,
                         int nodeCount,int clickableCount){
        Reason common=common(screen,ocr,pixels,width,height,nodeCount,clickableCount);
        if(common!=Reason.STRONG_FARM)return common;
        if(!hasStrongFarm(scene,width,height))return Reason.WEAK_LANDMARKS;
        if(likelyLargeCentralPanel(pixels,width,height))return Reason.POSSIBLE_MODAL;
        return Reason.STRONG_FARM;
    }

    /** During the independent pre-tap read, the native matcher searches only
     * near the old crop/landmarks. Its scene intentionally contains fewer object
     * kinds than the full image, so require the prior strong full farm AND a
     * current successful local two-landmark recheck.
     */
    static Reason assessLocal(ScreenContext screen,List<MissionRows.Line> ocr,
                              FarmObjects.Result reference,FarmObjects.Recheck current,
                              int[] pixels,int width,int height,
                              int nodeCount,int clickableCount){
        Reason common=common(screen,ocr,pixels,width,height,nodeCount,clickableCount);
        if(common!=Reason.STRONG_FARM)return common;
        if(!hasStrongFarm(reference,width,height)||current==null||!current.ready
                ||current.scene==null||current.target==null||current.stableLandmarks<2)
            return Reason.WEAK_LANDMARKS;
        if(likelyLargeCentralPanel(pixels,width,height))return Reason.POSSIBLE_MODAL;
        return Reason.STRONG_FARM;
    }

    private static Reason common(ScreenContext screen,List<MissionRows.Line> ocr,
                                 int[] pixels,int width,int height,
                                 int nodeCount,int clickableCount){
        if(screen==null||screen.kind!=ScreenContext.Kind.UNKNOWN)return Reason.WRONG_SCREEN;
        if(ocr==null||ocr.size()>250)return Reason.UNSAFE_UI;
        for(MissionRows.Line line:ocr){
            if(line!=null&&line.text!=null&&!line.text.trim().isEmpty())
                return Reason.TEXT_PRESENT;
        }
        if(pixels==null||width!=480||height<180||height>280
                ||pixels.length!=(long)width*height||!VisualFarm.clear(pixels,width,height))
            return Reason.WEAK_IMAGE;
        if(nodeCount<1||nodeCount>80||clickableCount<0||clickableCount>2)
            return Reason.UNSAFE_UI;
        return Reason.STRONG_FARM;
    }

    private static boolean hasStrongFarm(FarmObjects.Result scene,int width,int height){
        if(scene==null||!scene.farm()||scene.width!=width||scene.height!=height
                ||scene.found.size()<5)return false;
        FarmObjects.Match crop=scene.get("wheat");
        if(crop==null)crop=scene.get("empty soil");
        if(crop==null)crop=scene.get("grapes");
        if(crop==null)crop=scene.get("apple tree");
        if(crop==null||FarmObjects.stableAnchors(scene,scene,crop)<2)return false;
        int left=width,right=0,top=height,bottom=0,strong=0;
        for(FarmObjects.Match match:scene.found){
            if(match.error>=192*10)continue;
            strong++;
            left=Math.min(left,match.cx());right=Math.max(right,match.cx());
            top=Math.min(top,match.cy());bottom=Math.max(bottom,match.cy());
        }
        return strong>=5&&right-left>=115&&bottom-top>=42;
    }

    /** Reject a large, relatively flat non-grass panel in the middle of the farm.
     * This is intentionally conservative: a visible dialog may have no OCR.
     */
    static boolean likelyLargeCentralPanel(int[] pixels,int width,int height){
        if(pixels==null||width!=480||height<180||height>280
                ||pixels.length!=(long)width*height)return true;
        final int boxW=80,boxH=52;
        for(int y=(int)(height*.23);y+boxH<(int)(height*.79);y+=17)
            for(int x=140;x+boxW<=335;x+=17){
                long rs=0,gs=0,bs=0,rsq=0,gsq=0,bsq=0;
                int n=0;
                for(int yy=y;yy<y+boxH;yy+=5)
                    for(int xx=x;xx<x+boxW;xx+=7){
                        int v=pixels[yy*width+xx],
                            r=(v>>16)&255,g=(v>>8)&255,b=v&255;
                        rs+=r;gs+=g;bs+=b;
                        rsq+=(long)r*r;gsq+=(long)g*g;bsq+=(long)b*b;
                        n++;
                    }
                long meanR=rs/n,meanG=gs/n,meanB=bs/n;
                // Broad quiet green areas are legitimate farm grass.
                if(meanG>meanR*118/100&&meanG>meanB*118/100)continue;
                long variance=(rsq/n-meanR*meanR)
                    +(gsq/n-meanG*meanG)+(bsq/n-meanB*meanB);
                if(variance<260)return true;
            }
        return false;
    }
}
