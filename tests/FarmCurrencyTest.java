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
        check(FarmCurrency.balance(wheat,lines("Coins balance: 2,373"),500,400)==2373);
        check(FarmCurrency.balance(wheat,lines("Coins balance: 2,37"),500,400)==-1);
        check(FarmCurrency.balance(feed,lines("Coins balance: 2,373"),500,400)==-1);
        FarmCurrency.Budget b=new FarmCurrency.Budget();
        check(!b.can(wheat,-1));check(!b.can(wheat,0));check(!b.can(wheat,19));
        check(b.can(wheat,20));check(b.verify(wheat,20,0));check(b.can(wheat,119));
        check(!b.verify(wheat,800,800));check(b.verify(wheat,800,780));
        check(b.can(FarmCurrency.offer("Plant wheat for 600 coins"),900));
        check(b.verify(FarmCurrency.offer("Plant wheat for 900 coins"),900,0));
        check(!b.can(feed,0));check(b.can(feed,1));check(b.verify(feed,1,0));
        check(b.verify(feed,4,3));check(b.verify(feed,3,2));check(b.verify(feed,2,1));check(b.verify(feed,1,0));
        check(b.can(FarmCurrency.offer("Feed cow for 10 RC"),10));
        check(!b.can(FarmCurrency.offer("Feed cow for 10 RC"),9));
        check(!b.verify(feed,1,-1));check(!b.verify(feed,4,2));
        check(b.can(wheat,1000)); // newly earned currency is available immediately
        check(b.can(FarmCurrency.offer("Buy required farm expansion for 50000 coins"),50000));
        check(AutonomousJob.kind(wheat.label)==AutonomousJob.Kind.FUNDED);
        check(AutonomousJob.allowed(wheat.label,ScreenContext.read(lines("Seaside"),500,400),true));
        check(!AutonomousJob.allowed(wheat.label,ScreenContext.read(lines("Seaside"),500,400),false));
        FarmCurrency.Offer cow=FarmCurrency.offer("Buy required cow for 100 coins");
        check(cow!=null&&cow.shop&&!cow.rc);
        check(FarmCurrency.offer("Buy cow for 100 coins")==null);
        check(FarmCurrency.offer("Buy required cow for 100 USD")==null);
        check(FarmCurrency.offer("Buy required RC for 100 coins")==null);
        List<MissionRows.Line> shop=lines("Crops","Farm aides","Coins balance: 800","Buy required cow for 100 coins");
        ScreenContext sc=ScreenContext.read(shop,500,400);
        check(sc.kind==ScreenContext.Kind.SHOP);
        check(AutonomousJob.safeScreen(sc,shop,500,400));
        check(AutonomousJob.allowed(cow.label,sc,true));
        check(!AutonomousJob.allowed(cow.label,sc,false));
        check(!AutonomousJob.allowed(cow.label,ScreenContext.read(lines("Seaside"),500,400),true));
        check(FarmCurrency.balance(cow,shop,500,400)==800);
        check(FarmCurrency.balance(cow,lines("Coins balance: 800","Confirm payment"),500,400)==-1);
        check(FarmCurrency.balance(cow,lines("Coins balance: 800","1.99 USD"),500,400)==-1);
        check(!AutonomousJob.safeScreen(sc,lines("Crops","Farm aides","Buy now"),500,400));
        System.out.println("Currency policy assertions passed");
    }
}
