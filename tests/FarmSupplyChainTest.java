package com.seaside.helper;

import java.util.List;

public final class FarmSupplyChainTest {
    private static int assertions;
    private static void check(boolean value,String reason){assertions++;if(!value)throw new AssertionError(reason);}
    private static void chain(String name,String[] expected){
        List<FarmSupplyChain.Step> steps=FarmSupplyChain.steps(name);
        check(steps.size()==expected.length,"Correct chain size for "+name);
        for(int i=0;i<expected.length;i++)
            check(steps.get(i).description().contains(expected[i]),"Step "+i+" of "+name+" should contain "+expected[i]);
    }
    public static void main(String[] args){
        chain("Wheat",new String[]{"plant wheat","Harvest ripe wheat"});
        chain("Milk",new String[]{"plant clover","Harvest ripe clover","Feed cow","Collect milk"});
        chain("Flour",new String[]{"plant wheat","Harvest ripe wheat","Fill Dutch Mill","Collect flour"});
        chain("Egg",new String[]{"plant corn","Harvest ripe corn","Feed chickens","Collect egg"});
        chain("Cheddar Cheese",new String[]{"plant clover","Harvest ripe clover","Feed cow","Collect milk","Fill cheese maker","Collect cheese"});
        check(FarmSupplyChain.steps("unavailable item").isEmpty(),"Unknown recipe is not invented");
        check(FarmSupplyChain.steps("tomato sauce").isEmpty(),"Unproven recipe is omitted");
        check(FarmSupplyChain.steps("ranch cash").isEmpty(),"Currency cannot be a recipe target");
        check(FarmSupplyChain.normalise("EGGS").equals("egg"),"Plural aliases explicit");
        check(FarmSupplyChain.normalise("Cheddar").equals("cheese"),"Cheese alias explicit");
        check(FarmSupplyChain.summary("milk").contains("not current stock"),"Plan never claims to know inventory");
        check(FarmSupplyChain.summary("milk").contains("Only use actions whose live game state"),"Plan calls out physical verification");
        check(FarmSupplyChain.steps("milk").get(0).spendsCoinsOrNeedsApproval,"Seed step is marked for spending review");
        check(!FarmSupplyChain.steps("milk").get(1).spendsCoinsOrNeedsApproval,"Harvest step has no invented price");
        check(FarmSupplyChain.estimateNativeAutomationOP(3,1)==4,"In-game OP estimate includes every input/output");
        check(FarmSupplyChain.estimateNativeAutomationOP(0,0)==0,"No phantom spending");
        check(FarmSupplyChain.estimateNativeAutomationOP(1_000_000,1_000_000)==2_000_000L,"Bounded input arithmetic");
        for(long n:new long[]{-1,1_000_001,Long.MAX_VALUE}){
            boolean threw=false;
            try{FarmSupplyChain.estimateNativeAutomationOP(n,0);}catch(IllegalArgumentException expected){threw=true;}
            check(threw,"Reject invalid OP inputs "+n);
        }
        boolean blocked=false;
        try{FarmSupplyChain.steps("milk").add(new FarmSupplyChain.Step(FarmSupplyChain.Verb.COLLECT,"free RC","unknown",false));}
        catch(UnsupportedOperationException expected){blocked=true;}
        check(blocked,"Callers cannot silently mutate a validated plan");
        System.out.println(assertions+" farm supply dependency and OP budget assertions passed");
    }
}
