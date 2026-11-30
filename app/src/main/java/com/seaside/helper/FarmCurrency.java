package com.seaside.helper;
import java.util.*;
import java.util.regex.*;

/** Only explicitly labelled existing-currency farm jobs. Only exact required-item shop offers; no payment or confirmation automation. */
final class FarmCurrency {
    private static final Pattern JOB=Pattern.compile("^(plant (?:wheat|corn|clover|carrots?|grapes?|tomatoes?|potatoes?|rice|soybeans?|strawberr(?:y|ies)|sunflowers?)|feed (?:cow|hen|chicken|sheep|bee)|produce (?:cheese|flour|bread|yogurt|butter|juice|jam)) for ([1-9][0-9]{0,5}) (coins?|rc|ranch cash)$");
    private static final Pattern SHOP=Pattern.compile("^buy required (?:wheat seeds|corn seeds|clover seeds|carrot seeds|cow|hen|sheep|goat|bee hive|cheese machine|flour mill|bread machine|juice machine|farm expansion) for ([1-9][0-9]{0,5}) (coins?|rc|ranch cash)$");
    private static final Pattern BAL=Pattern.compile("^(coins?|rc|ranch cash) balance: ([0-9]{1,9}|[1-9][0-9]{0,2}(?:,[0-9]{3}){1,2})$");
    private static final Pattern RISK=Pattern.compile("[£$€¥]|\\b(?:billing|google play|credit card|usd|gbp|eur|payment|purchase|top up|buy|subscription|confirm|offer|price|real money|advertisement)\\b");
    static final class Offer {
        final String label; final boolean rc,shop; final int amount;
        Offer(String label,boolean rc,int amount,boolean shop){this.label=label;this.rc=rc;this.amount=amount;this.shop=shop;}
    }
    static Offer offer(String label){
        String s=AutonomousJob.norm(label); Matcher m=JOB.matcher(s);
        if(m.matches())return new Offer(s,!m.group(3).startsWith("coin"),Integer.parseInt(m.group(2)),false);
        m=SHOP.matcher(s);
        if(m.matches())return new Offer(s,!m.group(2).startsWith("coin"),Integer.parseInt(m.group(1)),true);
        return null;
    }
    static int balance(Offer offer,List<MissionRows.Line> lines,int w,int h){
        if(offer==null||lines==null||lines.isEmpty()||lines.size()>250)return -1;
        int found=-1;
        for(MissionRows.Line line:lines){
            if(line==null||!line.valid(w,h))continue;
            String s=AutonomousJob.norm(line.text);
            if(RISK.matcher(s).find()&&offer(s)==null)return -1;
            Matcher m=BAL.matcher(s);
            if(m.matches()&&offer.rc==!m.group(1).startsWith("coin")){
                if(found!=-1)return -1;
                found=Integer.parseInt(m.group(2).replace(",",""));
            }
        }
        return found;
    }
    static final class Budget {
        // No fixed session cap or reserve. The current verified game balance
        // is the sole affordability limit. Never assume a balance or top it up.
        boolean can(Offer o,int balance){
            return o!=null&&o.amount>0&&balance>=o.amount;
        }
        boolean verify(Offer o,int before,int after){
            return can(o,before)&&after>=0&&after==before-o.amount;
        }
    }
}
