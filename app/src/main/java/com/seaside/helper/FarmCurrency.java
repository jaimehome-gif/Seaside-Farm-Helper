package com.seaside.helper;
import java.util.*;
import java.util.regex.*;

/** Only explicitly labelled existing-currency farm jobs. No shop, payment or confirmation automation. */
final class FarmCurrency {
    private static final Pattern JOB=Pattern.compile("^(plant (?:wheat|corn|clover|carrots?|grapes?|tomatoes?|potatoes?|rice|soybeans?|strawberr(?:y|ies)|sunflowers?)|feed (?:cow|hen|chicken|sheep|bee)|produce (?:cheese|flour|bread|yogurt|butter|juice|jam)) for ([1-9][0-9]{0,5}) (coins?|rc|ranch cash)$");
    private static final Pattern BAL=Pattern.compile("^(coins?|rc|ranch cash) balance: ([0-9]{1,9})$");
    private static final Pattern RISK=Pattern.compile("[£$€¥]|\\b(?:billing|google play|credit card|payment|purchase|top up|buy|subscription|confirm|offer|price|real money|advertisement)\\b");
    static final class Offer {
        final String label; final boolean rc; final int amount;
        Offer(String label,boolean rc,int amount){this.label=label;this.rc=rc;this.amount=amount;}
    }
    static Offer offer(String label){
        String s=AutonomousJob.norm(label); Matcher m=JOB.matcher(s);
        if(!m.matches())return null;
        return new Offer(s,!m.group(3).startsWith("coin"),Integer.parseInt(m.group(2)));
    }
    static int balance(Offer offer,List<MissionRows.Line> lines,int w,int h){
        if(offer==null||lines==null||lines.isEmpty()||lines.size()>250)return -1;
        int found=-1;
        for(MissionRows.Line line:lines){
            if(line==null||!line.valid(w,h))continue;
            String s=AutonomousJob.norm(line.text);
            if(RISK.matcher(s).find())return -1;
            Matcher m=BAL.matcher(s);
            if(m.matches()&&offer.rc==!m.group(1).startsWith("coin")){
                if(found!=-1)return -1;
                found=Integer.parseInt(m.group(2));
            }
        }
        return found;
    }
    static final class Budget {
        // Conservative trial defaults; only spending from the visible existing balance.
        static final int COIN_CAP=500,RC_CAP=2,COIN_RESERVE=100,RC_RESERVE=1;
        private int coins,rc;
        boolean can(Offer o,int balance){
            if(o==null||balance<0)return false;
            int cap=o.rc?RC_CAP:COIN_CAP,used=o.rc?rc:coins,reserve=o.rc?RC_RESERVE:COIN_RESERVE;
            return o.amount<=cap-used&&balance-o.amount>=reserve;
        }
        boolean verify(Offer o,int before,int after){
            if(!can(o,before)||after!=before-o.amount)return false;
            if(o.rc)rc+=o.amount;else coins+=o.amount;
            return true;
        }
    }
}
