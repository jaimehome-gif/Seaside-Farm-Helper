package com.seaside.helper;
import java.util.*;
public final class RewardReaderTest {
    static MissionRows.Line row(String text){return new MissionRows.Line(text,10,10,400,40);}
    static List<String> read(String... texts){List<MissionRows.Line> rows=new ArrayList<>();for(String s:texts)rows.add(row(s));return RewardReader.read(rows,1000,600);}
    static void check(boolean ok,String message){if(!ok)throw new AssertionError(message);}
    public static void main(String[] args){
        check(read("Ready to claim: 2 RC").equals(Arrays.asList("Possible claim: 2 RC")),"ready RC");
        check(read("Claimable 400 coins").equals(Arrays.asList("Possible claim: 400 coins")),"coins");
        check(read("1 Ranch Cash claimable").equals(Arrays.asList("Possible claim: 1 RC")),"reverse");
        check(read("Unclaimed reward 1 RC","Unclaimed reward 1 RC").size()==1,"dedup");
        check(read("Buy 20 RC","Price 5 RC","Chance of 1 RC","100 coins","0 RC claimable").isEmpty(),"no prices or chance or bare amounts");
        check(read("Ready to claim: 1 RC for 5000 coins").isEmpty(),"exchange not grant");
        check(RewardReader.eligible(ScreenContext.Kind.DAILY_QUEST),"daily");
        check(!RewardReader.eligible(ScreenContext.Kind.SHOP)&&!RewardReader.eligible(ScreenContext.Kind.TRADE),"exclude stores");
        check(RewardReader.eligible(ScreenContext.Kind.REWARDS),"earned reward panels");
        System.out.println("9 reward-reader assertions passed (synthetic OCR text).");
    }
}
