package com.seaside.helper;
import java.util.*;
/** Read-only, local next-job suggestions. OCR alone never authorizes a tap. */
final class FarmNext {
    static List<String> hints(ScreenContext screen,List<MissionRows.Line> lines,int w,int h){
        LinkedHashSet<String> out=new LinkedHashSet<>();
        if(screen==null||lines==null||lines.size()>250)return new ArrayList<>();
        for(MissionRows.Line line:lines){
            if(line==null||!line.valid(w,h))continue;
            String s=line.text.toLowerCase(Locale.ROOT).trim();
            if(screen.kind==ScreenContext.Kind.UNKNOWN){
                String ready=ReadyAction.label(s,null);
                if(ready!=null)out.add("Visible ready job: "+ready);
                else if(s.matches("^(?:empty plot|plot ready to plant|planting available)$"))out.add("Planting may be available; use stocked approved routine.");
                else if(s.matches("^(?:cow|hen|chicken|sheep|bee) (?:hungry|ready to feed)$"))out.add("Animal may need feeding; use stocked approved routine.");
                else if(s.matches("^(?:machine ready for ingredients|machine idle|production ready to start)$"))out.add("Production may be available; check ingredients.");
            }
            if(screen.kind==ScreenContext.Kind.FISHING&&s.matches("^(?:auto fishing|start fishing|cast|fish ready to collect)$"))out.add("Fishing control visible; check bait and energy before using.");
            if(out.size()>=3)break;
        }
        switch(screen.kind){
            case ORDER:case HELICOPTER:case KITCHEN:case TRADE:
                out.add(screen.shortages>0?"Prepare missing stock first.":"Check product quantities before submitting.");
                break;
            case REWARDS:case DAILY_QUEST:case ARCHIVE:case PASS:
                out.add("Review earned coin, RC and XP rewards; never buy or skip tasks.");
                break;
            case FISHING:out.add("Use the game's own Auto Fishing when unlocked.");break;
            case MISSION:out.add("Prepare the remaining mission items using approved routines.");break;
            case SHOP:case FOUNTAIN:case MARINE:out.add("Resource screen: return to farm manually.");break;
            default:break;
        }
        return new ArrayList<>(out);
    }
    static String report(ScreenContext screen,List<MissionRows.Line> lines,int w,int h){
        return String.join("\n",hints(screen,lines,w,h));
    }
    static int priority(String label,String previous){
        if(label==null)return 99;
        boolean harvest=label.startsWith("harvest ")||label.contains("ready to harvest");
        boolean lastHarvest=previous!=null&&(previous.startsWith("harvest ")||previous.contains("ready to harvest"));
        return previous==null?(harvest?0:1):(harvest==lastHarvest?1:0);
    }
}
