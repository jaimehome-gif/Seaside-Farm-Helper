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
        System.out.println(checks+" strict farm-tool appearance assertions passed");
    }
}
