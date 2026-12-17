package com.seaside.helper;
import java.util.*;
public final class FirstLookTest {
    static void check(boolean v){if(!v)throw new AssertionError("First look assertion");}
    static ScreenContext screen(String title){return ScreenContext.read(Arrays.asList(new MissionRows.Line(title,10,10,250,40)),500,400);}
    public static void main(String[] args){
        MissionGoal g=MissionGoal.of(0,"wheat",2,6);
        check(FirstLook.describe(screen("Missions"),Arrays.asList(g),"","").contains("Harvest 4 more wheat"));
        check(FirstLook.describe(screen("Kitchen"),Arrays.asList(g),"Possible wheat: 2 missing","").contains("Possible wheat: 2 missing"));
        check(!FirstLook.describe(screen("Kitchen"),Arrays.asList(g),"","").contains("Harvest 4"));
        check(!FirstLook.describe(screen("Kitchen"),Arrays.asList(g),"","Possible claim: 10 RC").contains("10 RC"));
        check(FirstLook.describe(screen("Missions"),Arrays.asList(g,MissionGoal.of(0,"wheat",3,6)),"","").contains("readings differ"));
        check(FirstLook.describe(screen("Missions"),Arrays.asList(MissionGoal.checked(0,"wheat",6,6)),"","").contains("Screen reads complete"));
        check(FirstLook.describe(screen("Daily Quests"),Collections.emptyList(),"","Possible claim: 1 RC").contains("1 RC"));
        check(FirstLook.describe(screen("Missions"),Arrays.asList(g),"","").endsWith("no farm actions run."));
        System.out.println("8 first look assertions passed");
    }
}
