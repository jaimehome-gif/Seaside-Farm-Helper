package com.seaside.helper;
import java.util.Arrays;
public final class VisualFarmTest {
    static void check(boolean b){if(!b)throw new AssertionError("Visual recognition assertion");}
    public static void main(String[] args){
        int w=480,h=220;int[] flat=new int[w*h];Arrays.fill(flat,0x77aa99);
        check(!VisualFarm.inspect(flat,w,h).clear);
        int[] pixels=new int[w*h];
        for(int y=0;y<h;y++)for(int x=0;x<w;x++)pixels[y*w+x]=((x/4+y/4)%2==0)?0x476b44:0x8bac73;
        check(VisualFarm.inspect(pixels,w,h).clear);
        check(!VisualFarm.inspect(pixels,w,h).chest);
        int[] sample=VisualFarm.referenceForTest();
        for(int y=0;y<24;y++)for(int x=0;x<24;x++)pixels[(150+y)*w+78+x]=sample[(y/3)*8+x/3];
        VisualFarm.Result found=VisualFarm.inspect(pixels,w,h);
        check(found.chest&&Math.abs(found.x-90)<=3&&Math.abs(found.y-162)<=3);
        check(!VisualFarm.inspect(null,w,h).clear);
        // A smooth coast on the left must not hide a clear farm elsewhere.
        int[] rightFarm=flat.clone();
        for(int y=h/4;y<3*h/4;y++)for(int x=w/3;x<5*w/6;x++)
            rightFarm[y*w+x]=((x/4+y/4)%2==0)?0x476b44:0x8bac73;
        check(VisualFarm.clear(rightFarm,w,h));
        // One sharp control over a flat/blurred screen is insufficient.
        int[] smallControl=flat.clone();
        for(int y=80;y<120;y++)for(int x=220;x<260;x++)
            smallControl[y*w+x]=((x/4+y/4)%2==0)?0x101010:0xffffff;
        check(!VisualFarm.clear(smallControl,w,h));
        // Crisp system bars outside the farm interior are not evidence of clarity.
        int[] systemBars=flat.clone();
        for(int y=0;y<h/10;y++)for(int x=0;x<w;x++)
            systemBars[y*w+x]=((x/4+y/4)%2==0)?0x101010:0xffffff;
        check(!VisualFarm.clear(systemBars,w,h));
        check(!VisualFarm.clear(new int[10],w,h));
        System.out.println("Visual matcher and distributed clarity checks passed");
    }
}
