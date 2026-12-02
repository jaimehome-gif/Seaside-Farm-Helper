package com.seaside.helper;
import java.util.*;
public final class ScreenContextTest {
    static ScreenContext read(String... strings){
        List<MissionRows.Line> rows=new ArrayList<>();int y=20;
        for(String s:strings){rows.add(new MissionRows.Line(s,10,y,500,y+20));y+=30;}
        return ScreenContext.read(rows,1000,1000);
    }
    static void check(boolean ok,String msg){if(!ok)throw new AssertionError(msg);}
    public static void main(String[] args){
        ScreenContext h=read("Helicopter Order","2/2","91/3","0/3","0/6","915/1","0/2");
        check(h.kind==ScreenContext.Kind.HELICOPTER&&!h.mayReadMission()&&h.counters==6&&h.shortages==3,"helicopter stock fields");
        ScreenContext k=read("Honey Syrup","702/2","429/2","You have: 43","Make");
        check(k.kind==ScreenContext.Kind.KITCHEN&&k.complete==2&&!k.mayReadMission(),"recipe stock");
        check(read("Fork Needed","Make","43/1").kind==ScreenContext.Kind.KITCHEN,"recipe tools");
        check(read("Refresh all orders!","0/14","Sell","9/9").kind==ScreenContext.Kind.ORDER,"order panel");
        check(read("Refresh all orders!","0/0","Preview").counters==0,"finished order count");
        check(read("Trade","Skip: 12","19/19","0/6").kind==ScreenContext.Kind.TRADE,"trade panel");
        check(read("Crops","Farm Aides","Consumables","Harvest Wheat 2/6").kind==ScreenContext.Kind.SHOP,"shop exclusion");
        check(read("Animals","Machines","Farm Aides").kind==ScreenContext.Kind.SHOP,"animal store");
        check(read("Daily Quests","0/12","0/1").kind==ScreenContext.Kind.DAILY_QUEST,"icon daily");
        check(read("Seaside Pass","5/5").kind==ScreenContext.Kind.PASS,"pass");
        check(read("Fish harvested: 0/70","793/14000").kind==ScreenContext.Kind.FISHING,"fish capacity");
        check(read("Best Catch:","Biggest Catch:").kind==ScreenContext.Kind.FISHING,"fish log");
        check(read("Marine Factory","Start").kind==ScreenContext.Kind.MARINE,"boost");
        check(read("Fountain of Plenty","65/75").kind==ScreenContext.Kind.FOUNTAIN,"fountain");
        check(read("Finish all parts of mission to light up").kind==ScreenContext.Kind.ARCHIVE,"archive");
        check(read("Harvest Wheat 2/6").kind==ScreenContext.Kind.MISSION,"ordinary mission");
        check(read("0/6").kind==ScreenContext.Kind.UNKNOWN&&read("0/6").counters==0,"bare count ambiguous");
        check(!read("Helicopter Order","Harvest Wheat 2/6").mayReadMission(),"known context overrides false mission");
        check(read("12 chests will show each day","8/12","7").kind==ScreenContext.Kind.CHESTS,"daily chest screenshot wording");
        check(!read("12 chests will show each day","Harvest Wheat 2/6").mayReadMission(),"chest panel not mission");
        System.out.println("20 screen-context assertions passed (synthetic OCR labels).");
    }
}
