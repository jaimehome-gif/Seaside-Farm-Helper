package com.seaside.helper;
import java.util.Arrays;
public final class FarmObjectsTest {
    static void check(boolean b){if(!b)throw new AssertionError("Farm reference assertion");}
    static void draw(int[] p,int w,FarmObjects.Template t,int x,int y){
        for(int j=0;j<8;j++)for(int i=0;i<8;i++)for(int yy=y+j*t.h/8;yy<y+(j+1)*t.h/8;yy++)for(int xx=x+i*t.w/8;xx<x+(i+1)*t.w/8;xx++)p[yy*w+xx]=t.p[j*8+i];
    }
    public static void main(String[] args){
        int w=480,h=221;int[] p=new int[w*h];Arrays.fill(p,0x85bc34);
        check(FarmObjects.inspect(p,w,h).found.isEmpty());
        draw(p,w,FarmObjects.T[0],282,123);draw(p,w,FarmObjects.T[1],275,180);draw(p,w,FarmObjects.T[2],207,120);
        FarmObjects.Result r=FarmObjects.inspect(p,w,h);
        check(r.farm());check(r.get("wheat").cx()==294);check(r.get("empty soil")!=null);check(r.get("pear tree")!=null);
        check(r.get("wheat").same(r.get("wheat")));check(!r.get("wheat").same(r.get("pear tree")));
        FarmObjects.Match wheat=r.get("wheat");
        check(!r.soilAt(wheat));
        Arrays.fill(p,0x85bc34);
        draw(p,w,FarmObjects.T[1],282,135);
        draw(p,w,FarmObjects.T[1],100,100);
        FarmObjects.Result harvested=FarmObjects.inspect(p,w,h);
        check(harvested.soilAt(wheat));
        System.out.println("9 farm reference assertions passed");
    }
}
