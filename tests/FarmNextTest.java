package com.seaside.helper;
import java.util.*;
public final class FarmNextTest {
    static void check(boolean b){if(!b)throw new AssertionError("Next job assertion");}
    static String hint(String... labels){
        List<MissionRows.Line> lines=new ArrayList<>();
        for(int i=0;i<labels.length;i++)lines.add(new MissionRows.Line(labels[i],10,10+i*30,250,35+i*30));
        return FarmNext.report(ScreenContext.read(lines,500,400),lines,500,400);
    }
    public static void main(String[] args){
        check(hint("Harvest ready wheat").contains("Visible ready job"));
        check(hint("Empty plot").contains("Planting"));
        check(hint("Cow hungry").contains("feeding"));
        check(hint("Machine idle").contains("Production"));
        check(hint("Daily orders","1/5").contains("missing stock"));
        check(hint("Achievements").contains("RC"));
        check(hint("Fish harvested: 1","Auto fishing").contains("Fishing control"));
        check(hint("Buy wheat").isEmpty());
        check(hint("Kitchen","Harvest ready wheat").indexOf("Visible ready job")==-1);
        check(FarmNext.priority("collect ready milk","harvest ready wheat")==0);
        check(FarmNext.priority("harvest ready wheat","collect ready milk")==0);
        check(FarmNext.priority("collect ready milk","collect ready eggs")==1);
        System.out.println("12 next job assertions passed");
    }
}
