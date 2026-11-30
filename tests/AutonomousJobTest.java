package com.seaside.helper;
import java.util.*;
public final class AutonomousJobTest {
    static void check(boolean b){if(!b)throw new AssertionError("Autonomous job assertion");}
    static List<MissionRows.Line> lines(String... labels){
        List<MissionRows.Line> out=new ArrayList<>();
        for(int i=0;i<labels.length;i++)out.add(new MissionRows.Line(labels[i],10,10+i*30,250,35+i*30));
        return out;
    }
    static ScreenContext screen(String... labels){return ScreenContext.read(lines(labels),500,400);}
    static boolean safe(String... labels){return AutonomousJob.safeScreen(screen(labels),lines(labels),500,400);}
    public static void main(String[] args){
        check(AutonomousJob.kind("Harvest ready wheat")==AutonomousJob.Kind.HARVEST);
        check(AutonomousJob.kind("Collect ready milk")==AutonomousJob.Kind.COLLECT);
        check(AutonomousJob.kind("Plant wheat from stock free")==AutonomousJob.Kind.PLANT);
        check(AutonomousJob.kind("Feed cow with owned feed free")==AutonomousJob.Kind.FEED);
        check(AutonomousJob.kind("Produce cheese with owned ingredients free")==AutonomousJob.Kind.PRODUCE);
        check(AutonomousJob.kind("Plant wheat")==null);
        check(AutonomousJob.kind("Feed cow")==null);
        check(AutonomousJob.kind("Buy wheat free")==null);
        check(AutonomousJob.kind("Claim free 10 RC")==AutonomousJob.Kind.REWARD);
        check(AutonomousJob.kind("Claim reward")==null);
        check(AutonomousJob.kind("Watch ad for free RC")==null);
        check(AutonomousJob.label("Harvest ready wheat","Spend RC")==null);
        check(safe("Seaside","Plant wheat from stock free"));
        check(!safe("Seaside","Buy now"));
        check(!safe("Seaside","Confirm purchase"));
        check(!safe("Daily orders","Skip"));
        check(!safe("Seaside","Claim reward"));
        check(!safe("Trade Voyage","Return to farm"));
        check(safe("Achievements","Claim free 10 RC"));
        check(AutonomousJob.allowed("Claim free 10 RC",screen("Achievements"),true));
        check(!AutonomousJob.allowed("Claim free 10 RC",screen("Achievements"),false));
        check(!AutonomousJob.allowed("Claim free 10 RC",screen("Seaside"),true));
        check(AutonomousJob.allowed("Plant wheat from stock free",screen("Seaside"),true));
        check(!AutonomousJob.allowed("Plant wheat from stock free",screen("Seaside"),false));
        check(AutonomousJob.allowed("Deliver stocked order free",screen("Daily orders","4/4"),true));
        check(!AutonomousJob.allowed("Deliver stocked order free",screen("Daily orders","3/4"),true));
        check(!AutonomousJob.allowed("Deliver stocked order free",screen("Daily orders"),true));
        check(AutonomousJob.allowed("Start free fishing with owned bait",screen("Fish harvested: 1"),true));
        check(!AutonomousJob.allowed("Start free fishing with owned bait",screen("Seaside"),true));
        check(AutonomousJob.allowed("Return to farm",screen("Achievements"),true));
        check(!AutonomousJob.allowed("Return to farm",screen("Store"),true));
        check(AutonomousJob.allowed("Open missions",screen("Seaside"),true));
        check("harvest ready wheat".equals(AutonomousJob.ocrLabel(lines("Harvest ready wheat"),0,0,260,40,500,400)));
        check(AutonomousJob.ocrLabel(lines("Harvest ready wheat","Buy"),0,0,260,80,500,400)==null);
        check(AutonomousJob.ocrLabel(lines("Harvest ready wheat"),20,0,260,40,500,400)==null);
        check(AutonomousJob.priority("Plant wheat from stock free",null,Arrays.asList(MissionGoal.of(1,"wheat",0,5)))==-2);
        check(AutonomousJob.priority("Collect ready milk","Harvest ready wheat",null)==0);
        check(AutonomousJob.priority("Open missions",null,null)>AutonomousJob.priority("Collect ready milk",null,null));
        check(!safe("12 chests will show each day","8/12"));
        check(!AutonomousJob.allowed("Claim free 1 RC",screen("12 chests will show each day"),true));
        check(AutonomousJob.kind("Harvest ready pears")==AutonomousJob.Kind.HARVEST);
        check(AutonomousJob.kind("Collect ready bread")==AutonomousJob.Kind.COLLECT);
        check(AutonomousJob.kind("Feed duck from stock free")==AutonomousJob.Kind.FEED);
        check(AutonomousJob.kind("Produce cream from stock free")==AutonomousJob.Kind.PRODUCE);
        check(AutonomousJob.kind("Water wheat with owned water free")==AutonomousJob.Kind.TEND);
        check(safe("Seaside","Water wheat with owned water free"));
        check(!safe("Seaside","Water wheat","£1.99"));
        check(!safe("Seaside","Confirm payment"));
        check(AutonomousJob.kind("Open farm shop")==AutonomousJob.Kind.OPEN);
        check(AutonomousJob.kind("Deliver stocked helicopter order free")==AutonomousJob.Kind.ORDER);
        check(AutonomousJob.allowed("Deliver stocked helicopter order free",screen("Helicopter orders","4/4"),true));
        check(!AutonomousJob.allowed("Deliver stocked helicopter order free",screen("Helicopter orders","3/4"),true));
        check(AutonomousJob.allowed("Produce cheese from stock free",screen("Kitchen","4/4"),true));
        check(!AutonomousJob.allowed("Produce cheese from stock free",screen("Kitchen","3/4"),true));
        check(AutonomousJob.kind("Open kitchen")==AutonomousJob.Kind.OPEN);
        System.out.println("Autonomous job assertions passed");
    }
}
