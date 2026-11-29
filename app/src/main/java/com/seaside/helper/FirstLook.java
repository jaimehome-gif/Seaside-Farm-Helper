package com.seaside.helper;
import java.util.*;
/** Read-only first-run guidance. Never chooses a coordinate or authorizes a tap. */
final class FirstLook {
    static String describe(ScreenContext screen,List<MissionGoal> rows,String icons,String rewards){
        if(screen==null)return "Screen unavailable. Try again.";
        StringBuilder out=new StringBuilder();
        if(screen.mayReadMission()&&rows!=null){
            LinkedHashMap<String,MissionGoal> unique=new LinkedHashMap<>();
            HashSet<String> conflicts=new HashSet<>();
            for(MissionGoal g:rows){
                if(g==null)continue;
                String key=g.action+":"+g.itemKey()+":"+g.total;
                MissionGoal old=unique.putIfAbsent(key,g);
                if(old!=null&&old.done!=g.done)conflicts.add(key);
            }
            int count=0;
            for(Map.Entry<String,MissionGoal> e:unique.entrySet()){
                if(conflicts.contains(e.getKey()))continue;
                MissionGoal g=e.getValue();
                if(count++>=3)break;
                if(out.length()>0)out.append("\n");
                out.append(g.remaining()==0?"Screen reads complete: ":MissionGoal.verb(g.action)+" "+g.remaining()+" more ").append(g.item);
            }
            if(out.length()==0&&!conflicts.isEmpty())out.append("Mission readings differ. Check the mission in game.");
        }
        if(out.length()==0)out.append(screen.summary());
        if(icons!=null&&!icons.isEmpty()&&(screen.kind==ScreenContext.Kind.HELICOPTER||screen.kind==ScreenContext.Kind.KITCHEN))out.append("\n").append(icons);
        if(rewards!=null&&!rewards.isEmpty()&&RewardReader.eligible(screen.kind))out.append("\n").append(rewards);
        return out.append("\nRecognition only — no farm actions run.").toString();
    }
}
