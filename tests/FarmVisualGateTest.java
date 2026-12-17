package com.seaside.helper;
import java.util.Arrays;
import java.util.Collections;

/** Synthetic farm and panels; these tests do not prove a real device is safe. */
public final class FarmVisualGateTest {
    private static int checks;
    private static void check(boolean valid,String reason){checks++;if(!valid)throw new AssertionError(reason);}
    private static void draw(int[] pixels,int width,FarmObjects.Template t,int x,int y){
        for(int row=0;row<8;row++)for(int col=0;col<8;col++)
            for(int yy=y+row*t.h/8;yy<y+(row+1)*t.h/8;yy++)
                for(int xx=x+col*t.w/8;xx<x+(col+1)*t.w/8;xx++)
                    pixels[yy*width+xx]=t.p[row*8+col];
    }
    private static final int W=480,H=221;
    private static int[] farm(){
        int[] pixels=new int[W*H];Arrays.fill(pixels,0x85bc34);
        draw(pixels,W,FarmObjects.T[0],282,123);  // wheat
        draw(pixels,W,FarmObjects.T[1],275,185);  // soil
        draw(pixels,W,FarmObjects.T[2],165,72);   // pear
        draw(pixels,W,FarmObjects.T[3],350,75);   // apple
        draw(pixels,W,FarmObjects.T[4],110,120);  // grapes
        draw(pixels,W,FarmObjects.T[5],383,145);  // machine
        draw(pixels,W,FarmObjects.T[6],67,150);   // cow
        return pixels;
    }
    private static FarmVisualGate.Reason assess(int[] pixels,int nodes,int clickable){
        return FarmVisualGate.assess(ScreenContext.read(Collections.emptyList(),W,H),
            Collections.emptyList(),FarmObjects.inspect(pixels,W,H),pixels,W,H,nodes,clickable);
    }
    public static void main(String[] args){
        int[] farm=farm();
        FarmObjects.Result r=FarmObjects.inspect(farm,W,H);
        check(r.farm()&&r.found.size()>=5,"Synthetic farm has enough separate sources");
        check(assess(farm,3,1)==FarmVisualGate.Reason.STRONG_FARM,
              "A clearly structured no-text farm can pass image-only recognition");
        check(assess(farm,3,3)==FarmVisualGate.Reason.UNSAFE_UI,
              "More than two clickable UI nodes may hide an unrecognised menu");
        check(assess(farm,0,0)==FarmVisualGate.Reason.UNSAFE_UI,
              "No active game nodes is not an authorised view");
        check(assess(farm,250,1)==FarmVisualGate.Reason.UNSAFE_UI,
              "Complex unknown UI is rejected");
        check(assess(new int[W*H],3,1)==FarmVisualGate.Reason.WEAK_IMAGE,
              "Flat or absent screenshot cannot pass");
        int[] modal=farm.clone();
        for(int y=76;y<142;y++)Arrays.fill(modal,y*W+190,y*W+290,0xffeadac8);
        check(FarmVisualGate.likelyLargeCentralPanel(modal,W,H),
              "Large central beige dialog is seen even if OCR found no text");
        check(assess(modal,3,1)!=FarmVisualGate.Reason.STRONG_FARM,
              "A central menu must not enable the visual-only bypass");
        int[] dark=farm.clone();
        for(int y=76;y<142;y++)Arrays.fill(dark,y*W+190,y*W+290,0x30343b);
        check(FarmVisualGate.likelyLargeCentralPanel(dark,W,H),
              "Dark purchase or warning panel is seen");
        check(assess(dark,3,1)!=FarmVisualGate.Reason.STRONG_FARM,
              "Dark modal never enables a tap");
        check(!FarmVisualGate.likelyLargeCentralPanel(farm,W,H),
              "Ordinary meadow and crops should not look like a rectangular modal");
        FarmObjects.Recheck local=FarmObjects.recheck(farm,W,H,r,r.get("wheat"));
        check(local.ready&&local.stableLandmarks>=2,"Independently rechecked current wheat has landmarks");
        check(FarmVisualGate.assessLocal(ScreenContext.read(Collections.emptyList(),W,H),
            Collections.emptyList(),r,local,farm,W,H,3,1)==FarmVisualGate.Reason.STRONG_FARM,
            "A local pre-tap scan inherits a strong earlier full-farm view");
        check(FarmVisualGate.assessLocal(ScreenContext.read(Collections.emptyList(),W,H),
            Collections.emptyList(),r,null,farm,W,H,3,1)==FarmVisualGate.Reason.WEAK_LANDMARKS,
            "Missing pre-tap check cannot authorize a gesture");
        check(FarmVisualGate.assessLocal(ScreenContext.read(Collections.emptyList(),W,H),
            Collections.emptyList(),r,local,modal,W,H,3,1)==FarmVisualGate.Reason.POSSIBLE_MODAL,
            "Fresh modal blocks even when prior full scene was good");
        MissionRows.Line word=new MissionRows.Line("buy now",10,10,70,24);
        check(FarmVisualGate.assess(ScreenContext.read(Collections.emptyList(),W,H),
              Arrays.asList(word),r,farm,W,H,3,1)==FarmVisualGate.Reason.TEXT_PRESENT,
              "Any actual OCR text must go through the original spending-screen policy");
        check(FarmVisualGate.assess(ScreenContext.read(Collections.emptyList(),W,H),
              null,r,farm,W,H,3,1)==FarmVisualGate.Reason.UNSAFE_UI,
              "Missing OCR result collection is not an empty valid scan");
        check(FarmVisualGate.assess(null,Collections.emptyList(),r,farm,W,H,3,1)
              ==FarmVisualGate.Reason.WRONG_SCREEN,"Unknown active panel is rejected");
        check(FarmVisualGate.assess(ScreenContext.read(Collections.emptyList(),W,H),
              Collections.emptyList(),r,farm,W,H,3,1)==FarmVisualGate.Reason.STRONG_FARM,
              "Repeated pure validation is stable and has no side effects");
        System.out.println(checks+" strict visual farm no-text fallback assertions passed");
    }
}
