package com.seaside.helper;

import java.util.Arrays;

/** Composed pixels, not a real sickle or witnessed harvest. */
public final class HarvestToolLocatorTest {
    private static int checks;
    private static void check(boolean result,String message){checks++;if(!result)throw new AssertionError(message);}
    private static final int W=480,H=221,TX=282,TY=123,TW=24,TH=23;
    private static int[] scenery(){
        int[] pixels=new int[W*H];
        for(int y=0;y<H;y++)for(int x=0;x<W;x++){
            int v=(x*3+y*5)%39;
            pixels[y*W+x]=((50+v)<<16)|((105+v)<<8)|(45+v);
        }
        return pixels;
    }
    private static int[] tool(int[] original,int x,int y,int w,int h){
        int[] pixels=original.clone();
        for(int yy=y;yy<y+h;yy++)for(int xx=x;xx<x+w;xx++){
            int v=((xx/3+yy/3)&1)==0?0xb0b6bd:0xa46e37;
            pixels[yy*W+xx]=v;
        }
        return pixels;
    }
    private static HarvestToolLocator.Candidate find(int[] b,int[] a,int[] c){
        return HarvestToolLocator.locate(b,a,c,W,H,TX,TY,TW,TH);
    }
    public static void main(String[] args){
        int[] before=scenery(),selected=tool(before,334,87,24,32);
        HarvestToolLocator.Candidate picked=find(before,selected,selected.clone());
        check(picked!=null,"One stable newly visible icon in the farm can be located");
        check(Math.abs(picked.cx()-346)<=4&&Math.abs(picked.cy()-103)<=4,"Icon coordinates stay local");
        check(picked.w>=20&&picked.h>=25&&picked.changedCells>=10,"Icon size and density meet strict gate");
        check(find(before,before,before)==null,"No appearance change is not a tool");
        check(find(before,selected,before)==null,"A flashing icon is not stable evidence");
        check(find(before,selected,tool(before,345,87,24,32))==null,"Moving icon is not stable");
        int[] two=tool(selected,220,88,24,32);
        check(find(before,two,two)==null,"Sickle plus another control is ambiguous");
        int[] cropOnly=tool(before,TX,TY,TW,TH);
        check(find(before,cropOnly,cropOnly)==null,"Changing crop pixels cannot invent a tool");
        int[] global=scenery();
        for(int y=0;y<H;y++)for(int x=0;x<W;x++)global[y*W+x]^=0x00778866;
        check(find(before,global,global)==null,"Map transition or broad modal cannot authorize drag");
        int[] purple=before.clone();
        for(int y=87;y<119;y++)for(int x=334;x<358;x++)
            purple[y*W+x]=((x/3+y/3)&1)==0?0xca31e2:0x334ed5;
        check(find(before,purple,purple)==null,"Purple-only fertilizer-like icon is not a confirmed sickle");
        int[] flat=before.clone();
        for(int y=87;y<119;y++)for(int x=334;x<358;x++)flat[y*W+x]=0xffffff;
        check(find(before,flat,flat)==null,"Flat untextured rectangle is not a confirmed tool");
        check(find(before,selected,null)==null,"Missing second screenshot rejected");
        check(HarvestToolLocator.locate(before,selected,selected,W,H,TX,TY,-1,TH)==null,"Bad crop size rejected");
        check(HarvestToolLocator.locate(before,selected,selected,W,H,0,0,480,221)==null,"Full-screen target rejected");
        int[] hud=tool(before,20,10,24,32);
        check(find(before,hud,hud)==null,"Top-left HUD change is not a harvest tool");
        int[] noise=selected.clone();
        noise[90*W+338]^=0x00020202;
        check(find(before,selected,noise)!=null,"Tiny harmless pixel noise tolerated");

        final FarmObjects.HarvestOutcome ready=FarmObjects.HarvestOutcome.CROP_UNCHANGED;
        final FarmObjects.HarvestOutcome unknown=FarmObjects.HarvestOutcome.UNKNOWN;
        // Reproduce the service's old three-read failure. The first image has
        // not settled; only reads two and three contain the stable new tool.
        int[] settledOne=selected.clone(),settledTwo=selected.clone();
        check(find(before,before,settledTwo)==null,"The old first-image latch misses a delayed tool");
        VisualHarvestSequence<int[]> delayed=new VisualHarvestSequence<>(100);
        check(delayed.observe(unknown,200,210,before)==VisualHarvestSequence.Decision.READ_AGAIN,
            "An unsettled first image permits a bounded new read");
        check(delayed.toolFrames()==null,"One image never supplies a tool pair");
        check(delayed.observe(ready,300,310,settledOne)==VisualHarvestSequence.Decision.READ_AGAIN,
            "First settled crop still requires an independent image");
        check(delayed.toolFrames()==null,"An unknown plus one settled image cannot authorize a tool");
        check(delayed.observe(ready,400,410,settledTwo)==VisualHarvestSequence.Decision.STILL_RIPE,
            "Two later matching crop states complete the permitted three-read sequence");
        VisualHarvestSequence.FramePair<int[]> pair=delayed.toolFrames();
        check(pair!=null&&pair.previous==settledOne&&pair.latest==settledTwo,
            "The locator receives the latest two accepted images, not the initial animation");
        check(find(before,pair.previous,pair.latest)!=null,
            "A tool that settles after the first read is detected from both settled images");
        delayed.observe(ready,500,510,before);
        pair=delayed.toolFrames();
        check(pair.previous==settledOne&&pair.latest==settledTwo,
            "A late callback cannot replace the completed evidence pair");

        VisualHarvestSequence<int[]> immediate=new VisualHarvestSequence<>(100);
        immediate.observe(ready,200,210,settledOne);
        check(immediate.observe(ready,300,310,settledTwo)==VisualHarvestSequence.Decision.STILL_RIPE,
            "Ordinary two-read confirmation remains available");
        pair=immediate.toolFrames();
        check(pair!=null&&find(before,pair.previous,pair.latest)!=null,
            "Immediate stable tools use the existing strict locator unchanged");

        VisualHarvestSequence<int[]> vanished=new VisualHarvestSequence<>(100);
        vanished.observe(unknown,200,210,selected);
        vanished.observe(ready,300,310,before);
        vanished.observe(ready,400,410,before.clone());
        pair=vanished.toolFrames();
        check(pair!=null&&find(before,pair.previous,pair.latest)==null,
            "An icon seen only during the first animation is not retained as tool evidence");

        VisualHarvestSequence<int[]> moving=new VisualHarvestSequence<>(100);
        moving.observe(unknown,200,210,before);
        moving.observe(ready,300,310,selected);
        moving.observe(ready,400,410,tool(before,345,87,24,32));
        pair=moving.toolFrames();
        check(pair!=null&&find(before,pair.previous,pair.latest)==null,
            "Two ready crop states still cannot authorize a moving tool icon");

        VisualHarvestSequence<int[]> duplicate=new VisualHarvestSequence<>(100);
        duplicate.observe(ready,200,210,selected);
        check(duplicate.observe(ready,200,220,selected)==VisualHarvestSequence.Decision.UNCERTAIN,
            "Duplicate capture time remains ineligible even with matching pixels");
        check(duplicate.toolFrames()==null,"Rejected duplicate frames cannot escape as tool evidence");
        VisualHarvestSequence<int[]> stale=new VisualHarvestSequence<>(100);
        stale.observe(ready,200,210,selected);
        stale.observe(ready,300,6000,selected);
        check(stale.toolFrames()==null,"Stale frames cannot supply a tool pair");

        VisualHarvestSequence<int[]> missing=new VisualHarvestSequence<>(100);
        missing.observe(ready,200,210,null);
        missing.observe(ready,300,310,selected);
        check(missing.toolFrames()==null,"Missing screenshot payload cannot invent a second image");
        VisualHarvestSequence<int[]> stopped=new VisualHarvestSequence<>(100);
        stopped.observe(ready,200,210,selected);
        stopped.cancel();
        check(stopped.observe(ready,300,310,selected)==VisualHarvestSequence.Decision.UNCERTAIN,
            "STOP prevents a pending screenshot from completing the tool sequence");
        check(stopped.toolFrames()==null,"STOP clears retained tool evidence");
        System.out.println(checks+" strict farm-tool appearance assertions passed");
    }
}
