package com.seaside.helper;
import java.util.*;
public final class FarmCurrencyTest {
    static void check(boolean b){if(!b)throw new AssertionError("Currency policy assertion");}
    static List<MissionRows.Line> lines(String... labels){
        List<MissionRows.Line> out=new ArrayList<>();
        for(int i=0;i<labels.length;i++)out.add(new MissionRows.Line(labels[i],10,10+i*30,250,35+i*30));
        return out;
    }
    public static void main(String[] args){
        FarmCurrency.Offer wheat=FarmCurrency.offer("Plant wheat for 20 coins");
        FarmCurrency.Offer feed=FarmCurrency.offer("Feed cow for 1 RC");
        check(wheat!=null&&wheat.amount==20&&!wheat.rc);
        check(feed!=null&&feed.rc);
        check(FarmCurrency.offer("Produce cheese for 10 coins")!=null);
        check(FarmCurrency.offer("Buy 20 RC for £1.99")==null);
        check(FarmCurrency.offer("Plant wheat for 0 coins")==null);
        check(FarmCurrency.offer("Plant wheat for 20")==null);
        check(FarmCurrency.offer("Plant wheat for 20 coins and 1 RC")==null);
        check(FarmCurrency.balance(wheat,lines("Coins balance: 800","Plant wheat for 20 coins"),500,400)==800);
        check(FarmCurrency.balance(wheat,lines("Coins balance: 800","Coins balance: 800"),500,400)==-1);
        check(FarmCurrency.balance(wheat,lines("Coins balance: 800","Buy now"),500,400)==-1);
        check(FarmCurrency.balance(wheat,lines("Coins balance: 800","£1.99"),500,400)==-1);
        check(FarmCurrency.balance(wheat,lines("800"),500,400)==-1);
        check(FarmCurrency.balance(feed,lines("Ranch Cash balance: 4"),500,400)==4);
        FarmCurrency.Budget b=new FarmCurrency.Budget();
        check(!b.can(wheat,119));check(b.can(wheat,120));
        check(!b.verify(wheat,800,800));check(b.verify(wheat,800,780));
        check(!b.can(FarmCurrency.offer("Plant wheat for 481 coins"),900));
        check(!b.can(feed,1));check(b.verify(feed,4,3));check(b.verify(feed,3,2));check(!b.can(feed,2));
        check(AutonomousJob.kind(wheat.label)==AutonomousJob.Kind.FUNDED);
        check(AutonomousJob.allowed(wheat.label,ScreenContext.read(lines("Seaside"),500,400),true));
        check(!AutonomousJob.allowed(wheat.label,ScreenContext.read(lines("Seaside"),500,400),false));
        System.out.println("24 currency policy assertions passed");
    }
}
