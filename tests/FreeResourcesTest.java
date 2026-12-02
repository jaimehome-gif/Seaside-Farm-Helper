package com.seaside.helper;
import java.util.*;
public final class FreeResourcesTest {
    static void check(boolean b){if(!b)throw new AssertionError("Free resources assertion");}
    static List<MissionRows.Line> lines(String... labels){
        List<MissionRows.Line> out=new ArrayList<>();
        for(int i=0;i<labels.length;i++)out.add(new MissionRows.Line(labels[i],10,10+i*30,260,35+i*30));
        return out;
    }
    static ScreenContext screen(String... labels){return ScreenContext.read(lines(labels),500,400);}
    public static void main(String[] args){
        check(FreeResources.reward("Claim free 1 RC"));
        check(FreeResources.reward("Collect earned 10 OP"));
        check(FreeResources.reward("Claim free 2 fertiliser"));
        check(FreeResources.reward("Claim free 1 country club point"));
        check(FreeResources.reward("Claim free daily login reward"));
        check(FreeResources.reward("Collect earned 4 green mystrons"));
        check(!FreeResources.reward("Claim free 0 RC"));
        check(!FreeResources.reward("Claim free 5 RC watch ad"));
        check(!FreeResources.reward("Buy free RC"));
        check(!FreeResources.reward("Claim reward"));
        check(!FreeResources.reward("Claim free premium membership"));
        check(FreeResources.priority("Claim free 1 RC")<FreeResources.priority("Claim free 100 coins"));
        check(FreeResources.priority("Claim free 1 country club point")<FreeResources.priority("Claim free 10 XP"));
        check(FreeResources.navigation("Open country club"));
        check(!FreeResources.navigation("Open mystery store"));
        check(!FreeResources.inRewardMode("Harvest ready wheat"));
        check(FreeResources.inRewardMode("Return to farm"));
        check(AutonomousJob.kind("Collect earned 10 OP")==AutonomousJob.Kind.REWARD);
        check(AutonomousJob.kind("Open daily login rewards")==AutonomousJob.Kind.OPEN);
        check(AutonomousJob.allowed("Claim free 1 country club point",screen("Country Club"),true));
        check(!AutonomousJob.allowed("Claim free 1 country club point",screen("Country Club"),false));
        check(!AutonomousJob.allowed("Claim free 1 country club point",screen("Seaside"),true));
        check(!AutonomousJob.safeScreen(screen("Country Club","Buy now"),lines("Country Club","Buy now"),500,400));
        check(AutonomousJob.kind("Exchange 5000 coins for 1 RC")==null);
        check(AutonomousJob.danger("Exchange 5000 coins for 1 RC"));
        check(FreeResources.observations(screen("Mystery Store"),lines("Mystery Store","Exchange 5000 coins for 1 RC"),500,400).get(0).contains("Manual review"));
        check(FreeResources.observations(screen("Country Club"),lines("Country Club","Claim free 1 country club point"),500,400).size()==2);
        check(FreeResources.observations(screen("Seaside"),lines("Claim free 1 RC"),500,400).isEmpty());
        System.out.println("28 free resource assertions passed");
    }
}
