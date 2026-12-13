package com.seaside.helper;
import java.util.Arrays;
public final class FarmObjectsTest {
    static void check(boolean b){if(!b)throw new AssertionError("Farm reference assertion");}
    static void outcome(FarmObjects.Result before,FarmObjects.Result after,FarmObjects.Match target,FarmObjects.HarvestOutcome expected){
        FarmObjects.HarvestOutcome actual=FarmObjects.harvestOutcome(before,after,target);
        if(actual!=expected)throw new AssertionError("Expected "+expected+", got "+actual);
        check(FarmObjects.harvestChanged(before,after,target)==expected.changed);
    }
    static void draw(int[] p,int w,FarmObjects.Template t,int x,int y){
        for(int j=0;j<8;j++)for(int i=0;i<8;i++)for(int yy=y+j*t.h/8;yy<y+(j+1)*t.h/8;yy++)for(int xx=x+i*t.w/8;xx<x+(i+1)*t.w/8;xx++)p[yy*w+xx]=t.p[j*8+i];
    }
    static void drawSized(int[] pixels,int screenWidth,FarmObjects.Template t,
                         int x,int y,int width,int height){
        for(int j=0;j<8;j++)for(int i=0;i<8;i++)
            for(int yy=y+j*height/8;yy<y+(j+1)*height/8;yy++)
                for(int xx=x+i*width/8;xx<x+(i+1)*width/8;xx++)
                    pixels[yy*screenWidth+xx]=t.p[j*8+i];
    }
    static void zoomCoverage(){
        // Composed RGB crops, not screenshots from another Android phone.
        int w=480,h=221;
        for(int pct:new int[]{70,130}){
            int[] scene=new int[w*h];Arrays.fill(scene,0x85bc34);
            FarmObjects.Template crop=FarmObjects.T[0];
            int cw=Math.round(crop.w*pct/100f),ch=Math.round(crop.h*pct/100f);
            drawSized(scene,w,crop,282,123,cw,ch);
            draw(scene,w,FarmObjects.T[2],170,85);
            draw(scene,w,FarmObjects.T[3],355,80);
            FarmObjects.Result result=FarmObjects.inspect(scene,w,h);
            FarmObjects.Match found=result.get("wheat");
            check(result.farm());
            check(found!=null&&found.w==cw&&found.h==ch);
            check(FarmObjects.harvestReady(result,found));
            check(FarmObjects.stableAnchors(result,result,found)>=2);
            check(FarmObjects.nextHarvest(result,java.util.Collections.emptyList())!=null);
            int[] empty=scene.clone();for(int y=123;y<123+ch;y++)
                Arrays.fill(empty,y*w+282,y*w+282+cw,0x85bc34);
            FarmObjects.Result missing=FarmObjects.inspect(empty,w,h);
            check(!FarmObjects.harvestReady(missing,found));
        }
    }
    static void consecutiveHarvests(){
        // Synthetic accepted transitions, not independent after-harvest game evidence.
        // Three harvested vines exhaust the first frame's capped anchor candidates.
        int w=480,h=221;int[] pixels=new int[w*h];Arrays.fill(pixels,0x85bc34);
        for(int x:new int[]{90,180,270,360})draw(pixels,w,FarmObjects.T[4],x,85);
        draw(pixels,w,FarmObjects.T[3],140,150);
        draw(pixels,w,FarmObjects.T[0],320,155);
        FarmObjects.Result first=FarmObjects.inspect(pixels,w,h),current=first;
        FarmObjects.Match firstTarget=null,lastTarget=null;
        java.util.List<FarmObjects.Match> attempted=new java.util.ArrayList<>();
        for(int i=0;i<3;i++){
            FarmObjects.Match job=FarmObjects.nextHarvest(current,attempted,
                    java.util.Arrays.asList(MissionGoal.of(2,"grapes",0,20)),m->true);
            check(job!=null&&job.name.equals("grapes"));
            if(firstTarget==null)firstTarget=job;
            lastTarget=job;attempted.add(job);
            for(int y=job.y;y<job.y+job.h;y++)for(int x=job.x;x<job.x+job.w;x++){
                int index=y*w+x,value=pixels[index],r=(value>>16)&255,g=(value>>8)&255,b=value&255;
                if(r>=50&&b>=45&&r*10>g*12&&b*10>g*11)pixels[index]=0x46af0e;
            }
            FarmObjects.Result after=FarmObjects.inspect(pixels,w,h);
            outcome(current,after,job,FarmObjects.HarvestOutcome.FRUIT_REDUCED);
            current=after;
        }
        FarmObjects.Result fresh=FarmObjects.inspect(pixels.clone(),w,h);
        FarmObjects.Match next=FarmObjects.nextHarvest(fresh,attempted);
        check(next!=null&&next.name.equals("wheat")&&FarmObjects.stableAnchors(fresh,fresh,next)>=2);
        check(FarmObjects.stableAnchors(first,fresh,firstTarget)<2);
        check(FarmObjects.stableAnchors(current,fresh,lastTarget)>=2);
        // Updating only after an accepted transition must still reject a later pan.
        int[] moved=new int[w*h];Arrays.fill(moved,0x85bc34);
        for(int y=0;y<h;y++)System.arraycopy(pixels,y*w,moved,y*w+8,w-8);
        check(FarmObjects.stableAnchors(current,FarmObjects.inspect(moved,w,h),lastTarget)<2);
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
        check(FarmObjects.harvestReady(old,wheat));
        FarmObjects.Recheck current=FarmObjects.recheck(before.clone(),w,h,old,wheat);
        check(current.ready&&current.target.same(wheat)&&current.stableLandmarks==2&&current.scene.farm());
        check(!FarmObjects.changedToSoil(old,old,wheat));
        outcome(old,old,wheat,FarmObjects.HarvestOutcome.CROP_UNCHANGED);
        outcome(old,null,wheat,FarmObjects.HarvestOutcome.NO_FRAME);
        outcome(old,new FarmObjects.Result(w,h),wheat,FarmObjects.HarvestOutcome.NO_FRAME);
        // Cached Match.error is not evidence that a crop remains in another frame.
        int[] flat=new int[w*h];Arrays.fill(flat,0x85bc34);
        FarmObjects.Result blank=FarmObjects.inspect(flat,w,h);
        check(!FarmObjects.harvestReady(blank,wheat));
        check(!FarmObjects.harvestReady(new FarmObjects.Result(w,h),wheat));
        check(!FarmObjects.harvestReady(old,new FarmObjects.Match("wheat",-1,wheat.y,wheat.w,wheat.h,0)));
        check(!FarmObjects.harvestReady(old,new FarmObjects.Match("wheat",wheat.x,wheat.y,Integer.MAX_VALUE,wheat.h,0)));
        check(!FarmObjects.harvestReady(old,new FarmObjects.Match("wheat",wheat.x,wheat.y,0,wheat.h,0)));
        check(!FarmObjects.harvestReady(old,new FarmObjects.Match("wheat",wheat.x,wheat.y,wheat.w,wheat.h,-1)));
        outcome(blank,old,wheat,FarmObjects.HarvestOutcome.NOT_READY);
        outcome(old,blank,wheat,FarmObjects.HarvestOutcome.SCENE_CHANGED);
        // A vanished crop with stable landmarks is unknown, not automatically soil/growing.
        int[] hiddenCrop=before.clone();
        for(int y=wheat.y;y<wheat.y+wheat.h;y++)Arrays.fill(hiddenCrop,y*w+wheat.x,y*w+wheat.x+wheat.w,0x85bc34);
        outcome(old,FarmObjects.inspect(hiddenCrop,w,h),wheat,FarmObjects.HarvestOutcome.UNKNOWN);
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
        outcome(old,newer,wheat,FarmObjects.HarvestOutcome.SOIL_APPEARED);
        // The local fresh frame is a complete before-tap image for outcome checks.
        outcome(current.scene,newer,current.target,FarmObjects.HarvestOutcome.SOIL_APPEARED);
        check(!FarmObjects.recheck(after,w,h,old,wheat).ready);
        check(!FarmObjects.harvestReady(newer,wheat));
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
        FarmObjects.Result orchardAfter=FarmObjects.inspect(picked,w,h);
        check(FarmObjects.fruitCollected(orchardBefore,orchardAfter,apple));
        outcome(orchardBefore,orchardAfter,apple,FarmObjects.HarvestOutcome.FRUIT_REDUCED);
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
            outcome(original,FarmObjects.inspect(collected,w,h),fruit,FarmObjects.HarvestOutcome.FRUIT_REDUCED);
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
        FarmObjects.Recheck groveFresh=FarmObjects.recheck(trees,w,h,grove,pear);
        check(groveFresh.ready&&groveFresh.scene.farm()&&groveFresh.scene.get("wheat")!=null);
        check(groveFresh.scene.matches("pear tree").size()==2);
        check(FarmObjects.stableAnchors(groveFresh.scene,grove,groveFresh.target)==2);
        // Two anchors alone cannot replace the existing three-object-kind farm rule.
        int[] missingWheat=trees.clone();
        for(int y=wheat.y;y<wheat.y+wheat.h;y++)Arrays.fill(missingWheat,y*w+wheat.x,y*w+wheat.x+wheat.w,0x85bc34);
        check(!FarmObjects.recheck(missingWheat,w,h,grove,pear).ready);
        int[] missingApple=trees.clone();
        for(int y=80;y<80+FarmObjects.T[3].h;y++)
            Arrays.fill(missingApple,y*w+355,y*w+355+FarmObjects.T[3].w,0x85bc34);
        check(FarmObjects.stableAnchors(grove,FarmObjects.inspect(missingApple,w,h),wheat)==1);
        check(!FarmObjects.recheck(missingApple,w,h,grove,wheat).ready);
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
        boolean cancelled=false;
        Thread.currentThread().interrupt();
        try{FarmObjects.recheck(before,w,h,old,wheat);}catch(java.util.concurrent.CancellationException expected){cancelled=true;}
        finally{Thread.interrupted();}
        check(cancelled);
        zoomCoverage();
        consecutiveHarvests();
        System.out.println("Farm objects, current-frame local recheck, readiness, harvest outcome and fruit occlusion checks passed");
    }
}
