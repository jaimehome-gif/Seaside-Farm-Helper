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
        int[] orchard=new int[w*h];Arrays.fill(orchard,0x85bc34);
        draw(orchard,w,FarmObjects.T[3],205,80);
        // Ripe fruit in separate parts of the crown, plus two fixed landmarks.
        for(int y:new int[]{87,103})for(int x:new int[]{210,231})
            for(int yy=y;yy<y+3;yy++)Arrays.fill(orchard,yy*w+x,yy*w+x+3,0xc85410);
        draw(orchard,w,FarmObjects.T[1],275,180);draw(orchard,w,FarmObjects.T[2],145,130);
        FarmObjects.Result ripe=FarmObjects.inspect(orchard,w,h);
        FarmObjects.Match tree=ripe.harvestTarget(java.util.Collections.emptyList());
        check(tree!=null&&tree.name.equals("apple tree"));
        check(!ripe.fruitCleared(ripe,tree));
        int[] picked=orchard.clone();
        for(int y=tree.y;y<tree.y+tree.h;y++)for(int x=tree.x;x<tree.x+tree.w;x++){
            int i=y*w+x,c=picked[i],red=(c>>16)&255,green=(c>>8)&255;
            if(red>=105 && red>green*1.55 && green>(c&255)*1.25)picked[i]=0x439115;
        }
        check(ripe.fruitCleared(FarmObjects.inspect(picked,w,h),tree));
        Arrays.fill(picked,0x448811);
        check(!ripe.fruitCleared(FarmObjects.inspect(picked,w,h),tree));
        FarmObjects.Match next=ripe.harvestTarget(java.util.Collections.singletonList(tree));
        check(next==null||!tree.same(next));
        System.out.println("Farm reference assertions passed");
    }
}
