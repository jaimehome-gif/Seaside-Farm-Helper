package com.seaside.helper;
import java.util.*;
public final class FarmQueueTest {
    static void check(boolean v){if(!v)throw new AssertionError("Farm queue assertion failed");}
    public static void main(String[] args){
        ArrayList<Integer> actions=new ArrayList<>();ArrayList<Boolean> ready=new ArrayList<>();
        for(int i=0;i<50;i++){actions.add(0);ready.add(i==49);}
        for(int a:new int[]{2,1,3,11}){actions.add(a);ready.add(true);}
        List<Integer> plan=FarmQueue.select(actions,ready,50);
        check(plan.size()==50);check(new HashSet<>(plan).size()==50);
        check(plan.subList(0,5).equals(Arrays.asList(49,50,51,52,53)));
        check(FarmQueue.select(Arrays.asList(0,0,0),Arrays.asList(false,true,false),2).equals(Arrays.asList(1,0)));
        check(FarmQueue.select(Arrays.asList(0,2),Arrays.asList(true,false),2).equals(Arrays.asList(0,1)));
        check(FarmQueue.select(Arrays.asList(0,2),Arrays.asList(false,true),0).isEmpty());
        check(FarmQueue.select(Arrays.asList(0,2),Arrays.asList(true),2).isEmpty());
        check(FarmQueue.select(Collections.emptyList(),Collections.emptyList(),50).isEmpty());
        System.out.println("8 farm queue assertions passed");
    }
}
