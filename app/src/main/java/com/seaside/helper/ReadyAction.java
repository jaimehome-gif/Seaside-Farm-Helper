package com.seaside.helper;
import java.util.*;
import java.util.regex.*;
/** Narrow semantic allowlist; these are accepted label patterns, not confirmed game labels. */
final class ReadyAction {
    private static final Pattern HARVEST=Pattern.compile("^(?:harvest ready (wheat|corn|clover|carrot|carrots|grape|grapes|tomato|tomatoes|potato|potatoes|rice|soybean|soybeans|strawberry|strawberries|apple|apples|sunflower|sunflowers|pear|pears|orange|oranges|peach|peaches|cherry|cherries|blueberry|blueberries|cucumber|cucumbers|pumpkin|pumpkins|lettuce|sugar cane)|(?:ripe|ready) (wheat|corn|clover|carrot|carrots|grape|grapes|tomato|tomatoes|potato|potatoes|rice|soybean|soybeans|strawberry|strawberries|apple|apples|sunflower|sunflowers|pear|pears|orange|oranges|peach|peaches|cherry|cherries|blueberry|blueberries|cucumber|cucumbers|pumpkin|pumpkins|lettuce|sugar cane) ready to harvest)$");
    private static final Pattern COLLECT=Pattern.compile("^(?:collect ready (milk|egg|eggs|wool|honey|cheese|flour|bread|butter|yogurt|juice|jam|cream|sugar|cloth|fish|goat milk)|(?:milk|egg|eggs|wool|honey|cheese|flour|bread|butter|yogurt|juice|jam|cream|sugar|cloth|fish|goat milk) ready to collect)$");
    private static final Pattern RISK=Pattern.compile("\\b(buy|purchase|purchases|spend|payment|shop|store|sale|offer|confirm|claim|upgrade|sell|trade|deliver|reward|rewards|fertilise|fertilize|speed up|skip|unlock)\\b");
    private static String norm(CharSequence s){return s==null?"":s.toString().trim().toLowerCase(Locale.ROOT).replaceAll("\\s+"," ");}
    static String label(CharSequence text,CharSequence description){
        String a=norm(text),b=norm(description);
        if(!a.isEmpty()&&!b.isEmpty()&&!a.equals(b))return null;
        String value=a.isEmpty()?b:a;
        return HARVEST.matcher(value).matches()||COLLECT.matcher(value).matches()?value:null;
    }
    static boolean safeScreen(ScreenContext context,List<MissionRows.Line> rows,int w,int h){
        if(context==null||context.kind!=ScreenContext.Kind.UNKNOWN||rows==null||rows.isEmpty()||rows.size()>250)return false;
        int readable=0;
        for(MissionRows.Line row:rows){
            if(row==null||!row.valid(w,h))continue;
            String t=norm(row.text);
            if(t.isEmpty())continue;
            readable++;
            if(RISK.matcher(t).find())return false;
        }
        return readable>0;
    }
}
