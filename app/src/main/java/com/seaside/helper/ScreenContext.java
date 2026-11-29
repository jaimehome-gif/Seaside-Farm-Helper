package com.seaside.helper;

import java.util.*;
import java.util.regex.*;

/** Classifies visible English panel text. Never authorizes taps or spending. */
final class ScreenContext {
    enum Kind {UNKNOWN,MISSION,DAILY_QUEST,PASS,ORDER,HELICOPTER,TRADE,KITCHEN,SHOP,FISHING,MARINE,ARCHIVE,FOUNTAIN,REWARDS,CHESTS}
    final Kind kind;
    final int counters,shortages,complete;
    private ScreenContext(Kind k,int n,int s,int c){kind=k;counters=n;shortages=s;complete=c;}
    static ScreenContext read(List<MissionRows.Line> rows,int width,int height){
        Set<String> labels=new HashSet<>();ArrayList<String> lines=new ArrayList<>();
        if(rows!=null&&rows.size()<=250)for(MissionRows.Line row:rows)if(row.valid(width,height)){
            String t=row.text.toLowerCase(Locale.ROOT).trim().replaceAll("\\s+"," ");
            labels.add(t);lines.add(t);
        }
        Kind k=Kind.UNKNOWN;
        if(lines.stream().anyMatch(t->t.matches("^[0-9]{1,3} chests will show each day[.!]?$")))k=Kind.CHESTS;
        else if(labels.contains("marine factory"))k=Kind.MARINE;
        else if(labels.contains("fountain of plenty"))k=Kind.FOUNTAIN;
        else if(labels.contains("helicopter order")||labels.contains("helicopter orders"))k=Kind.HELICOPTER;
        else if(labels.contains("refresh all orders!")||labels.contains("daily orders")||labels.contains("order board"))k=Kind.ORDER;
        else if(labels.contains("trade voyage")||labels.contains("trade")&&lines.stream().anyMatch(t->t.startsWith("skip:")))k=Kind.TRADE;
        else if(labels.contains("kitchen")||labels.contains("fork needed")||labels.contains("make")&&lines.stream().anyMatch(t->t.startsWith("you have:")))k=Kind.KITCHEN;
        else if(labels.contains("mystery store"))k=Kind.SHOP;
        else if(labels.contains("crops")&&(labels.contains("farm aides")||labels.contains("consumables"))||labels.contains("animals")&&labels.contains("machines")&&labels.contains("farm aides"))k=Kind.SHOP;
        else if(lines.stream().anyMatch(t->t.startsWith("fish harvested:"))||labels.contains("best catch:")&&labels.contains("biggest catch:"))k=Kind.FISHING;
        else if(labels.contains("achievements")||labels.contains("gallery")||labels.contains("fish book")||labels.contains("level up")||labels.contains("daily login rewards")||labels.contains("daily login")||labels.contains("daily rewards")||labels.contains("country club")||labels.contains("lighthouse rewards")||labels.contains("pet chest rewards")||labels.contains("helicopter rewards"))k=Kind.REWARDS;
        else if(labels.contains("seaside pass"))k=Kind.PASS;
        else if(labels.contains("daily quests")||labels.contains("daily quest"))k=Kind.DAILY_QUEST;
        else if(labels.contains("special mission archive")||lines.stream().anyMatch(t->t.startsWith("finish all parts of mission")))k=Kind.ARCHIVE;
        else if(!MissionRows.read(rows,width,height).isEmpty())k=Kind.MISSION;
        int n=0,s=0,c=0;
        Pattern fraction=Pattern.compile("^(\\d{1,9})\\s*/\\s*(\\d{1,9})$");
        if(k==Kind.ORDER||k==Kind.HELICOPTER||k==Kind.TRADE||k==Kind.KITCHEN){
            for(String t:lines){Matcher m=fraction.matcher(t);if(!m.matches())continue;int a=Integer.parseInt(m.group(1)),b=Integer.parseInt(m.group(2));if(b<=0)continue;n++;if(a<b)s++;else c++;}
        }
        return new ScreenContext(k,n,s,c);
    }
    boolean mayReadMission(){return kind==Kind.UNKNOWN||kind==Kind.MISSION;}
    String summary(){
        switch(kind){
            case ORDER:case HELICOPTER:case TRADE:case KITCHEN:
                return kindName()+": "+counters+" readable stock/count fields; "+shortages+" below requirement. Review item icons in game. No delivery, trade or cooking started.";
            case CHESTS:return "Daily chest event detected. Chest icons need visual recognition; no reward assumed or tapped.";
            case DAILY_QUEST:case PASS:return kindName()+": picture-based tasks need item identification. No taps.";
            case SHOP:case MARINE:case FOUNTAIN:return kindName()+": resource or purchase controls may be present. No taps.";
            case FISHING:return "Fishing screen: catch and capacity counters are not farming mission progress.";
            case ARCHIVE:return "Mission archive: select an individual mission to read its requirements.";
            case REWARDS:return "Reward panel: check available earned rewards in the game.";
            case MISSION:return "Written mission requirements detected.";
            default:return "Screen not identified. Open a written mission or supported panel.";
        }
    }
    String kindName(){switch(kind){case ORDER:return "Daily orders";case HELICOPTER:return "Helicopter orders";case TRADE:return "Trade Voyage";case KITCHEN:return "Kitchen";case DAILY_QUEST:return "Daily quests";case PASS:return "Seaside Pass";case SHOP:return "Store";case MARINE:return "Marine Factory";case FOUNTAIN:return "Fountain of Plenty";default:return kind.name();}}
}
