package com.seaside.helper;
public final class MissionGoalTest {
    private static void check(boolean ok,String msg){if(!ok)throw new AssertionError(msg);}
    public static void main(String[] args){
        MissionGoal a=MissionGoal.parse("Harvest Wheat: 3/10");
        check(a!=null&&a.action==0&&a.item.equals("Wheat")&&a.remaining()==7,"harvest");
        MissionGoal b=MissionGoal.parse("Collect 2/8 Milk");
        check(b!=null&&b.action==2&&b.remaining()==6,"collect");
        check(MissionGoal.parse("Plant 0/20 Corn").action==1,"plant");
        check(MissionGoal.parse("Feed Cows 1/5").action==3,"feed");
        check(MissionGoal.parse("Restock 0/100 Flour").tapLimit()==50,"limit");
        check(MissionGoal.parse("Harvest Wheat 10/10")==null,"complete");
        check(MissionGoal.parse("Harvest Wheat 11/10")==null,"bad progress");
        check(MissionGoal.parse("Buy 0/10 RC")==null,"purchase");
        check(MissionGoal.parse("Collect 0/5 coins")==null,"currency");
        check(MissionGoal.parse("Deliver 0/5 Milk")==null,"delivery");
        check(MissionGoal.parse("Produce 0/5 Cheese")==null,"no inferred production");
        check(MissionGoal.parse("Harvest Wheat")==null,"missing quantity");
        check(MissionGoal.of(12,"Wheat",0,5)==null,"unsupported action");
        check(MissionGoal.of(0,"Wheat",-1,5)==null,"negative progress");
        System.out.println("14 mission parser and action-budget assertions passed.");
    }
}
