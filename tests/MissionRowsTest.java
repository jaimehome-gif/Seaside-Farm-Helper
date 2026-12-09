package com.seaside.helper;
import java.util.*;
public class MissionRowsTest {
    static MissionRows.Line row(String s,int x,int y,int w,int h){return new MissionRows.Line(s,x,y,x+w,y+h);}
    static void check(boolean ok,String name){if(!ok)throw new AssertionError(name);}
    static ArrayList<MissionGoal> read(MissionRows.Line... lines){return MissionRows.read(Arrays.asList(lines),1000,600);}
    public static void main(String[] args){
        MissionRows.Line corn=row("Harvest 6 Corn",100,100,220,30),plant=row("Plant 6 Corn",100,220,220,30);
        MissionRows.Line c=row("2/6",750,104,60,22),p=row("1/6",750,222,60,22);
        ArrayList<MissionGoal> g=read(corn,plant,c,p);
        check(g.size()==2&&g.get(0).action==0&&g.get(0).done==2&&g.get(1).action==1&&g.get(1).done==1,"separate same total rows");
        check(read(corn).isEmpty(),"missing progress is not zero");
        check(read(corn,row("2/7",750,104,60,22)).isEmpty(),"wrong denominator");
        check(read(corn,row("2/6",750,160,60,22)).isEmpty(),"different row");
        check(read(corn,c,row("3/6",850,103,50,24)).isEmpty(),"ambiguous counters");
        check(read(corn,row("Plant 6 Corn",350,103,220,25),c).isEmpty(),"ambiguous owners");
        check(read(corn,row("7/6",750,104,60,22)).isEmpty(),"invalid progress");
        check(read(row("Buy 6 Corn",100,100,220,30),c).isEmpty(),"unsupported spending");
        check(read(corn,row("6/6",750,104,60,22)).get(0).remaining()==0,"completed");
        check(read(row("Harvest Corn 2/6",100,100,220,30)).size()==1,"legacy inline");
        check(read(corn,row("2/6",990,104,60,22)).isEmpty(),"outside image");
        check(read(row("Collect 6 Coins",100,100,220,30),c).isEmpty(),"currency rejected");
        System.out.println("12 screenshot-layout mission assertions passed (synthetic OCR rectangles).");
    }
}
