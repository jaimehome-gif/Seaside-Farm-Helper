package com.seaside.helper;
import java.util.*;
/** Local diagnostic, not permission to tap a visual object. */
final class ScreenReadReport {
    static String captureError(int code){
        switch(code){
            case 1:return "Android screenshot internal error";
            case 2:return "Android screenshot permission unavailable";
            case 3:return "Android screenshot rate limited";
            case 4:return "Android screenshot display unavailable";
            case 5:return "Android screenshot window unavailable";
            case 6:return "Android screenshot blocked by secure window";
            default:return "Android screenshot error "+code;
        }
    }
    static String summary(List<MissionRows.Line> lines,int w,int h,int nodes,int clickable){
        ArrayList<String> preview=new ArrayList<>();
        int count=0;
        if(lines!=null)for(MissionRows.Line row:lines){
            if(row==null||!row.valid(w,h)||row.text.isEmpty())continue;
            count++;
            if(preview.size()<4){
                String value=row.text.replaceAll("[\\p{Cntrl}]"," ").trim();
                preview.add(value.substring(0,Math.min(65,value.length())));
            }
        }
        String result="Read "+count+" text lines; "+nodes+" game nodes; "+clickable+" clickable.";
        if(count==0)result+=" No readable text on this screen.";
        if(clickable==0)result+=" No exposed game buttons.";
        if(!preview.isEmpty())result+="\n"+String.join(" | ",preview);
        return result;
    }
}
