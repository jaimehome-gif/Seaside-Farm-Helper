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
        // Two separate trees remain stable while the original wheat becomes bare soil.
        int[] before=new int[w*h];Arrays.fill(before,0x85bc34);
        draw(before,w,FarmObjects.T[0],282,123);
        draw(before,w,FarmObjects.T[2],170,85);
        draw(before,w,FarmObjects.T[3],355,80);
        FarmObjects.Result old=FarmObjects.inspect(before,w,h);
        FarmObjects.Match wheat=old.get("wheat");
        check(wheat!=null&&FarmObjects.stableAnchors(old,old,wheat)>=2);
        check(!FarmObjects.changedToSoil(old,old,wheat));
        int[] after=new int[w*h];Arrays.fill(after,0x85bc34);
        draw(after,w,FarmObjects.T[2],170,85);
        draw(after,w,FarmObjects.T[3],355,80);
        draw(after,w,FarmObjects.T[1],282,137);
        // A different wheat patch can remain: original plot verification must be local.
        draw(after,w,FarmObjects.T[0],110,135);
        FarmObjects.Result newer=FarmObjects.inspect(after,w,h);
        check(newer.get("wheat")!=null);
        check(newer.nearby("wheat",wheat.cx(),wheat.cy(),7,192*12)==null);
        check(FarmObjects.changedToSoil(old,newer,wheat));
        check(!FarmObjects.changedToSoil(old,FarmObjects.inspect(new int[w*h],w,h),wheat));
        int[] many=new int[w*h];Arrays.fill(many,0x85bc34);
        draw(many,w,FarmObjects.T[0],282,123);
        draw(many,w,FarmObjects.T[0],110,135);
        draw(many,w,FarmObjects.T[2],170,85);
        draw(many,w,FarmObjects.T[3],355,80);
        FarmObjects.Result multiple=FarmObjects.inspect(many,w,h);
        check(multiple.wheatPlots.size()==2);
        FarmObjects.Match first=FarmObjects.nextWheat(multiple,new java.util.ArrayList<>());
        check(first!=null);
        java.util.List<FarmObjects.Match> used=new java.util.ArrayList<>();used.add(first);
        FarmObjects.Match second=FarmObjects.nextWheat(multiple,used);
        check(second!=null&&!first.same(second));
        used.add(second);check(FarmObjects.nextWheat(multiple,used)==null);
        int[] orchard=new int[w*h];Arrays.fill(orchard,0x85bc34);
        draw(orchard,w,FarmObjects.T[3],285,85);
        draw(orchard,w,FarmObjects.T[2],160,80);
        draw(orchard,w,FarmObjects.T[1],100,155);
        draw(orchard,w,FarmObjects.T[5],375,150);
        FarmObjects.Result orchardBefore=FarmObjects.inspect(orchard,w,h);
        FarmObjects.Match apple=orchardBefore.get("apple tree");
        check(apple!=null&&FarmObjects.appleReady(orchardBefore,apple));
        check(FarmObjects.nextHarvest(orchardBefore,new java.util.ArrayList<>())!=null);
        check(!FarmObjects.fruitCollected(orchardBefore,orchardBefore,apple));
        int[] picked=orchard.clone();
        for(int y=apple.y;y<apple.y+apple.h;y++)for(int x=apple.x;x<apple.x+apple.w;x++){
            int i=y*w+x,v=picked[i],red=(v>>16)&255,green=(v>>8)&255,blue=v&255;
            if(red>100&&red*4>green*5&&red*20>blue*27)picked[i]=0x4b9e1c;
        }
        check(FarmObjects.fruitCollected(orchardBefore,FarmObjects.inspect(picked,w,h),apple));
        int[] obscured=orchard.clone();
        for(int i=0;i<picked.length;i++)if(picked[i]!=orchard[i])obscured[i]=0x282830;
        check(!FarmObjects.fruitCollected(orchardBefore,FarmObjects.inspect(obscured,w,h),apple));
        check(!FarmObjects.fruitCollected(orchardBefore,FarmObjects.inspect(new int[w*h],w,h),apple));
        // Synthetic fruit changes exercise the local policy; not physical gameplay evidence.
        for(int index:new int[]{2,4}){
            int[] field=new int[w*h];Arrays.fill(field,0x85bc34);
            draw(field,w,FarmObjects.T[index],285,85);
            draw(field,w,FarmObjects.T[3],160,80);
            draw(field,w,FarmObjects.T[1],100,155);
            draw(field,w,FarmObjects.T[5],375,150);
            FarmObjects.Result original=FarmObjects.inspect(field,w,h);
            FarmObjects.Match fruit=original.get(FarmObjects.T[index].name);
            check(fruit!=null&&FarmObjects.harvestReady(original,fruit));
            check(!FarmObjects.harvestChanged(original,original,fruit));
            int[] collected=field.clone();
            for(int y=fruit.y;y<fruit.y+fruit.h;y++)for(int x=fruit.x;x<fruit.x+fruit.w;x++){
                int i=y*w+x,v=collected[i],red=(v>>16)&255,green=(v>>8)&255,blue=v&255;
                boolean isFruit=index==2?red>=110&&green>=130&&red*100>=green*65&&red*100<=green*105&&blue*2<green:red>=50&&blue>=45&&red*10>green*12&&blue*10>green*11;
                if(isFruit)collected[i]=0x25822c;
            }
            check(FarmObjects.harvestChanged(original,FarmObjects.inspect(collected,w,h),fruit));
            check(!FarmObjects.harvestChanged(original,FarmObjects.inspect(new int[w*h],w,h),fruit));
            check(FarmObjects.missionPriority(fruit,java.util.Arrays.asList(MissionGoal.of(0,index==2?"pears":"grapes",0,3)))==0);
            check(FarmObjects.nextHarvest(original,new java.util.ArrayList<>(),java.util.Collections.emptyList(),m->false)==null);
        }
        // The closest pear is the target. A second pear and an apple can anchor the view.
        int[] trees=before.clone();
        draw(trees,w,FarmObjects.T[2],70,65);
        FarmObjects.Result grove=FarmObjects.inspect(trees,w,h);
        FarmObjects.Match pear=grove.get("pear tree");
        check(grove.matches("pear tree").size()==2);
        check(FarmObjects.stableAnchors(grove,grove,pear)==2);
        int[] missingApple=trees.clone();
        for(int y=80;y<80+FarmObjects.T[3].h;y++)
            Arrays.fill(missingApple,y*w+355,y*w+355+FarmObjects.T[3].w,0x85bc34);
        check(FarmObjects.stableAnchors(grove,FarmObjects.inspect(missingApple,w,h),wheat)==1);
        FarmObjects.Match bigger=new FarmObjects.Match(wheat.name,wheat.x-3,wheat.y-3,wheat.w+6,wheat.h+6,0);
        check(!wheat.same(bigger));
        int[] pair=FarmObjects.harvestPair(orchardBefore,FarmObjects.inspect(picked,w,h),apple);
        check(pair!=null&&pair.length==2*apple.w*apple.h);
        for(int y=0;y<apple.h;y++)for(int x=0;x<apple.w;x++){
            int source=(apple.y+y)*w+apple.x+x,destination=y*2*apple.w+x;
            check(pair[destination]==orchard[source]&&pair[destination+apple.w]==picked[source]);
        }
        check(FarmObjects.harvestPair(orchardBefore,orchardBefore,new FarmObjects.Match("wheat",479,10,24,23,0))==null);
        check(FarmObjects.harvestPair(orchardBefore,orchardBefore,new FarmObjects.Match("machine",10,10,24,23,0))==null);
        FarmObjects.Match soil=orchardBefore.get("empty soil");
        FarmObjects.Match alreadyBare=new FarmObjects.Match("wheat",soil.cx()-12,soil.cy()-20,24,23,0);
        check(!FarmObjects.harvestReady(orchardBefore,alreadyBare));
        System.out.println("Farm object and fruit occlusion checks passed");
    }
}
