package com.seaside.helper;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Conservative English mission parser. No inferred progress or currency actions. */
final class MissionGoal {
    private static final String VERB="(harvest|collect|plant|feed|restock)";
    private static final String ITEM="([\\p{L}][\\p{L} '\\-]{0,59})";
    private static final Pattern BEFORE=Pattern.compile("^"+VERB+"\\s+(\\d{1,9})\\s*/\\s*(\\d{1,9})\\s+"+ITEM+"$",Pattern.CASE_INSENSITIVE);
    private static final Pattern AFTER=Pattern.compile("^"+VERB+"\\s+"+ITEM+"\\s*[:\\-]?\\s+(\\d{1,9})\\s*/\\s*(\\d{1,9})$",Pattern.CASE_INSENSITIVE);
    final int action,done,total;
    final String item;
    private MissionGoal(int action,String item,int done,int total){this.action=action;this.item=item;this.done=done;this.total=total;}
    static boolean supported(int action){return action==0||action==2||action==1||action==3||action==11;}
    static String verb(int action){switch(action){case 0:return "Harvest";case 2:return "Collect";case 1:return "Plant";case 3:return "Feed";case 11:return "Restock";default:return "";}}
    static MissionGoal of(int action,String item,int done,int total){MissionGoal g=checked(action,item,done,total);return g!=null&&g.remaining()>0?g:null;}
    private static MissionGoal checked(int action,String item,int done,int total){
        if(!supported(action)||item==null||done<0||total<1||done>total||total>1000000000)return null;
        item=item.trim();
        String lower=item.toLowerCase(Locale.ROOT);
        if(!item.matches("[\\p{L}][\\p{L} '\\-]{0,59}")||lower.matches(".*\\b(buy|purchase|spend|cash|rc|payment|coins|money|diamonds|gems|upgrade|deliver|sell|claim|reward|rewards|produce)\\b.*"))return null;
        return new MissionGoal(action,item,done,total);
    }
    static MissionGoal parse(String text){MissionGoal g=readProgress(text);return g!=null&&g.remaining()>0?g:null;}
    static MissionGoal readProgress(String text){
        if(text==null||text.length()>140)return null;
        text=text.trim().replaceAll("\\s+"," ");
        Matcher m=BEFORE.matcher(text);String verb,item,done,total;
        if(m.matches()){verb=m.group(1);done=m.group(2);total=m.group(3);item=m.group(4);}
        else {m=AFTER.matcher(text);if(!m.matches())return null;verb=m.group(1);item=m.group(2);done=m.group(3);total=m.group(4);}
        int action=-1;for(int a:new int[]{0,2,1,3,11})if(verb(a).equalsIgnoreCase(verb))action=a;
        try{return checked(action,item,Integer.parseInt(done),Integer.parseInt(total));}catch(NumberFormatException e){return null;}
    }
    int remaining(){return total-done;}
    int tapLimit(){return Math.min(remaining(),50);}
    String label(){return verb(action)+" "+item+" ("+done+"/"+total+")";}
    String itemKey(){return item.trim().replaceAll("\\s+"," ").toLowerCase(Locale.ROOT);}
    boolean sameGoal(MissionGoal other){return other!=null&&action==other.action&&total==other.total&&itemKey().equals(other.itemKey());}
    static MissionGoal matchingProgress(MissionGoal expected,java.util.List<MissionGoal> rows){
        if(expected==null||rows==null)return null;
        MissionGoal match=null;
        for(MissionGoal g:rows)if(expected.sameGoal(g)){if(match!=null&&match.done!=g.done)return null;match=g;}
        return match!=null&&match.done>=expected.done?match:null;
    }
    static boolean agree(MissionGoal first,MissionGoal second){
        return first!=null&&first.sameGoal(second)&&first.done==second.done;
    }
    String key(){return action+":"+item.toLowerCase(Locale.ROOT)+":"+done+":"+total;}
}
