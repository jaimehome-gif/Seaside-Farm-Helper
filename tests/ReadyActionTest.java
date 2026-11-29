package com.seaside.helper;
import java.util.*;
public final class ReadyActionTest {
    static void check(boolean b){if(!b)throw new AssertionError("Ready action assertion");}
    static boolean screen(String text){
        List<MissionRows.Line> rows=Arrays.asList(new MissionRows.Line(text,10,10,250,40));
        return ReadyAction.safeScreen(ScreenContext.read(rows,500,400),rows,500,400);
    }
    public static void main(String[] args){
        check("harvest ready wheat".equals(ReadyAction.label("Harvest ready wheat",null)));
        check("collect ready milk".equals(ReadyAction.label(null,"Collect ready milk")));
        check(ReadyAction.label("Harvest wheat",null)==null);
        check(ReadyAction.label("Buy wheat",null)==null);
        check(ReadyAction.label("Harvest ready wheat","Spend RC")==null);
        check(ReadyAction.label("Collect ready milk 10 RC",null)==null);
        check(ReadyAction.label("Harvest ready wheat","Harvest ready wheat")!=null);
        check(screen("Seaside"));
        check(!screen("Kitchen"));
        check(!screen("Daily quests"));
        check(!screen("Confirm purchase"));
        check(!screen("Claim"));
        check(ReadyAction.label("Harvest ready strawberries",null)!=null);
        check(ReadyAction.label("Collect ready cheese",null)!=null);
        check(ReadyAction.label("Plant wheat",null)==null);
        System.out.println("15 ready action assertions passed");
    }
}
