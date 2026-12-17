package com.seaside.helper;
import java.util.*;
import java.util.regex.Pattern;

/** Experimental exact-label policy. Patterns are hypotheses, not verified game UI labels.
 * No coordinate guessing, purchases, advertisements, currency spending or repeat-on-failure.
 */
final class AutonomousJob {
    enum Kind {HARVEST,COLLECT,PLANT,FEED,PRODUCE,FISH,REWARD,ORDER,OPEN,RETURN}
    private static final String CROP="(?:wheat|corn|clover|carrots?|grapes?|tomatoes?|potatoes?|rice|soybeans?|strawberr(?:y|ies)|apples?|sunflowers?)";
    private static final Pattern PLANT=Pattern.compile("^plant "+CROP+" (?:from owned seeds|from stock) free$");
    private static final Pattern FEED=Pattern.compile("^feed (?:cow|hen|chicken|sheep|bee) (?:with owned feed|from stock) free$");
    private static final Pattern PRODUCE=Pattern.compile("^produce (?:cheese|flour|bread|yogurt|butter|juice|jam) (?:with owned ingredients|from stock) free$");
    private static final Pattern REWARD=Pattern.compile("^(?:claim free|collect earned) [1-9][0-9]{0,8} (?:coins?|rc|ranch cash|xp)(?: free)?$");
    private static final Pattern DANGER=Pattern.compile("\\b(?:buy|purchase|purchases|spend|payment|shop|store|sale|offer|confirm|upgrade|sell|trade|fertilise|fertilize|speed up|skip|unlock|premium|advertisement|watch ad|watch video|real money|insufficient|connection lost|network error|subscription|subscribe|cost|price|pay|paid|exchange|redeem|top up|top-up)\\b");
    static String norm(CharSequence s){return s==null?"":s.toString().trim().toLowerCase(Locale.ROOT).replaceAll("\\s+"," ");}
    static boolean danger(CharSequence s){return DANGER.matcher(norm(s)).find();}
    static Kind kind(String raw){
        String s=norm(raw);
        String ready=ReadyAction.label(s,null);
        if(ready!=null)return ready.startsWith("harvest ")||ready.endsWith("ready to harvest")?Kind.HARVEST:Kind.COLLECT;
        if(PLANT.matcher(s).matches())return Kind.PLANT;
        if(FEED.matcher(s).matches())return Kind.FEED;
        if(PRODUCE.matcher(s).matches())return Kind.PRODUCE;
        if(REWARD.matcher(s).matches()||FreeResources.reward(s))return Kind.REWARD;
        if(s.equals("start free fishing with owned bait")||s.equals("collect caught fish free"))return Kind.FISH;
        if(s.equals("deliver stocked order free"))return Kind.ORDER;
        if(FreeResources.navigation(s)||s.equals("open missions")||s.equals("open daily orders")||s.equals("open fishing")||s.equals("open rewards"))return Kind.OPEN;
        if(s.equals("return to farm"))return Kind.RETURN;
        return null;
    }
    static String label(CharSequence text,CharSequence desc){
        String a=norm(text),b=norm(desc);
        if(!a.isEmpty()&&!b.isEmpty()&&!a.equals(b))return null;
        String s=a.isEmpty()?b:a;
        return kind(s)==null?null:s;
    }
    static boolean safeScreen(ScreenContext screen,List<MissionRows.Line> lines,int w,int h){
        return screenBlock(screen,lines,w,h).isEmpty();
    }
    static String screenBlock(ScreenContext screen,List<MissionRows.Line> lines,int w,int h){
        if(screen==null)return "No screen classification";
        if(lines==null||lines.isEmpty()||lines.size()>250)return "No usable OCR lines or too many lines";
        switch(screen.kind){case SHOP:case TRADE:case MARINE:case FOUNTAIN:case KITCHEN:case PASS:case CHESTS:return "Panel not enabled for automatic actions: "+screen.kind;default:break;}
        int readable=0;
        for(MissionRows.Line line:lines){
            if(line==null||!line.valid(w,h))continue;
            String s=norm(line.text);
            if(s.isEmpty())continue;
            readable++;
            if(danger(s))return "Spending or warning text detected: "+s.substring(0,Math.min(70,s.length()));
            if(screen.kind==ScreenContext.Kind.UNKNOWN&&kind(s)==null&&s.matches(".*\\b(?:claim|reward|rewards|deliver)\\b.*"))return "Unverified reward or delivery text: "+s.substring(0,Math.min(70,s.length()));
        }
        return readable>0?"":"No readable game text";
    }
    static boolean allowed(String label,ScreenContext screen,boolean corroborated){
        Kind k=kind(label);
        if(k==null||screen==null)return false;
        if(k==Kind.HARVEST||k==Kind.COLLECT)return screen.kind==ScreenContext.Kind.UNKNOWN;
        if(!corroborated)return false;
        switch(k){
            case PLANT:case FEED:case PRODUCE:case OPEN:return screen.kind==ScreenContext.Kind.UNKNOWN;
            case REWARD:return screen.kind==ScreenContext.Kind.REWARDS||screen.kind==ScreenContext.Kind.DAILY_QUEST||screen.kind==ScreenContext.Kind.MISSION||screen.kind==ScreenContext.Kind.ARCHIVE;
            case FISH:return screen.kind==ScreenContext.Kind.FISHING;
            case ORDER:return (screen.kind==ScreenContext.Kind.ORDER||screen.kind==ScreenContext.Kind.HELICOPTER)&&screen.counters>0&&screen.shortages==0&&screen.complete==screen.counters;
            case RETURN:return screen.kind==ScreenContext.Kind.MISSION||screen.kind==ScreenContext.Kind.DAILY_QUEST||screen.kind==ScreenContext.Kind.REWARDS||screen.kind==ScreenContext.Kind.ORDER||screen.kind==ScreenContext.Kind.HELICOPTER||screen.kind==ScreenContext.Kind.FISHING||screen.kind==ScreenContext.Kind.ARCHIVE;
            default:return false;
        }
    }
    /** Accept one exact OCR line wholly inside an actual game-owned clickable node.
     * Multiple overlapping text lines, partial containment or ambiguity are rejected.
     */
    static String ocrLabel(List<MissionRows.Line> lines,int l,int t,int r,int b,int w,int h){
        if(lines==null||lines.size()>250)return null;
        String match=null;
        int overlap=0;
        for(MissionRows.Line line:lines){
            if(line==null||!line.valid(w,h))continue;
            if(line.right<=l||line.left>=r||line.bottom<=t||line.top>=b)continue;
            if(++overlap!=1||line.left<l||line.top<t||line.right>r||line.bottom>b)return null;
            match=label(line.text,null);
        }
        return overlap==1?match:null;
    }
    static int priority(String label,String previous,List<MissionGoal> goals){
        Kind k=kind(label);
        if(k==null)return 100;
        if(goals!=null){
            for(MissionGoal g:goals){
                if(g==null||g.remaining()==0)continue;
                boolean action=(g.action==0&&k==Kind.HARVEST)||(g.action==2&&k==Kind.COLLECT)||(g.action==1&&k==Kind.PLANT)||(g.action==3&&k==Kind.FEED)||(g.action==11&&k==Kind.PRODUCE);
                if(action&&(" "+norm(label)+" ").contains(" "+g.itemKey()+" "))return -2;
            }
        }
        switch(k){
            case HARVEST:case COLLECT:return k==kind(previous)?1:0;
            case REWARD:return -10+FreeResources.priority(label);
            case PLANT:case FEED:case PRODUCE:return k==kind(previous)?4:3;
            case FISH:case ORDER:return 5;
            case RETURN:return 6;
            case OPEN:return 7;
            default:return 100;
        }
    }
}
