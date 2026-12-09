package com.seaside.helper;
import java.util.*;
import java.util.regex.*;

/** Read-only evidence of explicitly labelled claimable rewards. Never a balance or grant. */
final class RewardReader {
    private static final Pattern READY=Pattern.compile("^(?:ready to claim|claimable|unclaimed reward)\\s*:?\\s*(\\d{1,9})\\s*(rc|ranch cash|coins?)$",Pattern.CASE_INSENSITIVE);
    private static final Pattern REVERSE=Pattern.compile("^(\\d{1,9})\\s*(rc|ranch cash|coins?)\\s*(?:ready to claim|claimable)$",Pattern.CASE_INSENSITIVE);
    static List<String> read(List<MissionRows.Line> lines,int width,int height){
        LinkedHashSet<String> out=new LinkedHashSet<>();
        if(lines==null||lines.size()>250)return new ArrayList<>();
        for(MissionRows.Line line:lines){
            if(!line.valid(width,height))continue;
            Matcher m=READY.matcher(line.text);if(!m.matches()){m=REVERSE.matcher(line.text);if(!m.matches())continue;}
            long amount=Long.parseLong(m.group(1));if(amount<1)continue;
            String currency=m.group(2).toLowerCase(Locale.ROOT).startsWith("coin")?"coins":"RC";
            out.add("Possible claim: "+amount+" "+currency);
            if(out.size()>=8)break;
        }
        return new ArrayList<>(out);
    }
    static boolean eligible(ScreenContext.Kind kind){
        return kind==ScreenContext.Kind.MISSION||kind==ScreenContext.Kind.DAILY_QUEST||kind==ScreenContext.Kind.ARCHIVE||kind==ScreenContext.Kind.REWARDS;
    }
}
