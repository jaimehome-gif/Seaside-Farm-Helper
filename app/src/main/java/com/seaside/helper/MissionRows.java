package com.seaside.helper;

import java.util.*;
import java.util.regex.*;

/** Mission panels display a written requirement and a separate progress fraction.
 * Match only unique same-row counters with the exact requested total. */
final class MissionRows {
    private static final Pattern TITLE=Pattern.compile("^(harvest|collect|plant|feed|restock)\\s+(\\d{1,9})\\s+([\\p{L}][\\p{L} '\\-]{0,59})$",Pattern.CASE_INSENSITIVE);
    private static final Pattern COUNT=Pattern.compile("^(\\d{1,9})\\s*/\\s*(\\d{1,9})$");
    static final class Line {
        final String text; final int left,top,right,bottom;
        Line(String text,int left,int top,int right,int bottom){this.text=text==null?"":text.trim().replaceAll("\\s+"," ");this.left=left;this.top=top;this.right=right;this.bottom=bottom;}
        int height(){return bottom-top;}
        boolean valid(int w,int h){return left>=0&&top>=0&&right<=w&&bottom<=h&&right>left&&bottom>top;}
    }
    static ArrayList<MissionGoal> read(List<Line> lines,int width,int height){
        ArrayList<MissionGoal> out=new ArrayList<>();if(lines==null||lines.size()>250||width<1||height<1)return out;
        ArrayList<Line> titles=new ArrayList<>(),counts=new ArrayList<>();
        HashSet<String> seen=new HashSet<>();
        for(Line line:lines){if(!line.valid(width,height))continue;
            MissionGoal complete=MissionGoal.readProgress(line.text);if(complete!=null&&seen.add(complete.key())&&out.size()<20)out.add(complete);
            if(TITLE.matcher(line.text).matches())titles.add(line);
            if(COUNT.matcher(line.text).matches())counts.add(line);
        }
        for(Line title:titles){
            Matcher t=TITLE.matcher(title.text);if(!t.matches())continue;
            int action=-1;for(int a:new int[]{0,2,1,3,11})if(MissionGoal.verb(a).equalsIgnoreCase(t.group(1)))action=a;
            int total=Integer.parseInt(t.group(2));String item=t.group(3);
            Line candidate=null;int matches=0;
            for(Line count:counts){
                if(!sameRow(title,count,width))continue;
                // Do not let a counter be borrowed from a different objective,
                // even when that objective happens to have the same total.
                int owners=0;for(Line other:titles)if(sameRow(other,count,width))owners++;
                if(owners!=1){matches+=2;continue;}
                matches++;candidate=count;
            }
            if(matches!=1||candidate==null)continue;
            Matcher counter=COUNT.matcher(candidate.text);if(!counter.matches()||Integer.parseInt(counter.group(2))!=total)continue;
            MissionGoal g=MissionGoal.checked(action,item,Integer.parseInt(counter.group(1)),total);
            if(g!=null&&seen.add(g.key())&&out.size()<20)out.add(g);
        }
        return out;
    }
    private static boolean sameRow(Line title,Line count,int width){
        int overlap=Math.min(title.bottom,count.bottom)-Math.max(title.top,count.top);
        return count.left>=title.right&&count.left-title.right<=width*0.65&&overlap>0&&overlap*2>=Math.min(title.height(),count.height())
            &&Math.abs((title.top+title.bottom)-(count.top+count.bottom))<=Math.max(title.height(),count.height());
    }
}
