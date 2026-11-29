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
        System.out.println("5 visual matcher assertions passed");
    }
}
