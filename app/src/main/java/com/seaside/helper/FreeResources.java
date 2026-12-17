package com.seaside.helper;
import java.util.*;
import java.util.regex.*;
/** Local policy for explicit earned rewards. No balance edits, payments, or exchanges. */
final class FreeResources {
    private static final String ITEM="(?:coins?|rc|ranch cash|xp|op|fertili[sz]er|gasoline|kitchen power|country club points?|green mystrons?|blue mystrons?|yellow mystrons?|purple mystrons?|red mystrons?)";
    private static final Pattern REWARD=Pattern.compile("^(?:claim free|collect earned) ([1-9][0-9]{0,8}) ("+ITEM+")(?: free)?$");
    private static final Pattern DAILY=Pattern.compile("^(?:claim free|collect earned) (?:daily login reward|daily quest reward|achievement reward|level up reward|lighthouse reward|country club daily point|pet chest reward|gallery reward|fishing book reward|helicopter reward)$");
    private static final Set<String> NAV=new HashSet<>(Arrays.asList("open daily login rewards","open daily quests","open achievements","open lighthouse missions","open country club","open gallery rewards","open pet chest rewards","open fishing book","open helicopter rewards"));
    private static final Pattern EXCHANGE=Pattern.compile("^exchange ([1-9][0-9]{0,8}) (coins|green mystrons) for ([1-9][0-9]{0,8}) (rc|ranch cash)$");
    static boolean reward(String s){s=AutonomousJob.norm(s);return REWARD.matcher(s).matches()||DAILY.matcher(s).matches();}
    static boolean navigation(String s){return NAV.contains(AutonomousJob.norm(s));}
    static boolean rewardPanel(ScreenContext screen){
        if(screen==null)return false;
        switch(screen.kind){case REWARDS:case DAILY_QUEST:case MISSION:case ARCHIVE:return true;default:return false;}
    }
    static int priority(String label){
        String s=AutonomousJob.norm(label);
        Matcher m=REWARD.matcher(s);
        if(m.matches()){
            String item=m.group(2);
            if(item.equals("rc")||item.equals("ranch cash"))return 0;
            if(item.startsWith("country club"))return 1;
            if(item.contains("mystron"))return 2;
            if(item.startsWith("coin")||item.equals("xp"))return 4;
            return 3;
        }
        if(DAILY.matcher(s).matches())return s.contains("country club")?1:3;
        if(navigation(s)||s.equals("open rewards"))return 10;
        if(s.equals("return to farm"))return 9;
        return 50;
    }
    static boolean inRewardMode(String label){
        String s=AutonomousJob.norm(label);
        return reward(s)||navigation(s)||"open rewards".equals(s)||"return to farm".equals(s);
    }
    static List<String> observations(ScreenContext screen,List<MissionRows.Line> lines,int w,int h){
        LinkedHashSet<String> out=new LinkedHashSet<>();
        if(screen==null||lines==null||lines.size()>250)return new ArrayList<>();
        for(MissionRows.Line line:lines){
            if(line==null||!line.valid(w,h))continue;
            String s=AutonomousJob.norm(line.text);
            if(rewardPanel(screen)&&reward(s))out.add("Visible: "+s+" (not yet verified as received)");
            Matcher ex=EXCHANGE.matcher(s);
            if(ex.matches())out.add("Exchange visible: "+ex.group(1)+" "+ex.group(2)+" for "+ex.group(3)+" "+ex.group(4)+". Manual review only.");
            if(s.matches("^(?:official gift code|gift code available|redeem gift code)$"))out.add("Gift code option visible. Use official codes manually.");
            if(s.matches("^(?:country club|country club points|daily country club point)$"))out.add("Check earned daily Country Club points.");
            if(s.matches("^(?:daily login|daily login rewards|daily rewards)$"))out.add("Check today's login rewards.");
            if(s.matches("^(?:free decoration|free machine|free item)$"))out.add("Possible free item visible. Review in game.");
            if(out.size()>=6)break;
        }
        return new ArrayList<>(out);
    }
}
