package com.seaside.helper;

import java.nio.charset.StandardCharsets;
import java.util.*;

/** Bounded, strict migration format. Data never contains permission or approval state. */
final class FarmBackup {
    static final String FORMAT="seaside-helper-backup-2", LEGACY="seaside-helper-backup-1";
    static final int MAX_BYTES=4*1024*1024;
    static final String[] KEYS={"seaside-helper-v1","seaside-resource-plans-v1","seaside-official-bonus-guide-v1","seaside-extra-checks-v1","seaside-daily-v3","seaside-cloud-unlocks-v1","seaside-rates-v1","seaside-game-file-checks-v1","seaside-blueprints-v1","seaside-chain-v1","seaside-claim-board-v1","seaside-cycle-plans-v1","seaside-missions-v1","seaside-money-v1"};
    static final String[] PROFILES={"Seaside","Island","Cloud"}, PREFIXES={"","Island_","Cloud_"};
    private static final long SAFE_INTEGER=9007199254740991L;

    static final class Data {
        final Map<String,Object> document, routines=new LinkedHashMap<>(), labels=new LinkedHashMap<>();
        final Map<String,String> planner=new LinkedHashMap<>();
        final boolean legacy;
        final double minimumAnchorSeparation;
        Data(Map<String,Object> document,boolean legacy,double minimumAnchorSeparation){this.document=document;this.legacy=legacy;this.minimumAnchorSeparation=minimumAnchorSeparation;}
    }

    static Data read(String json){return read(json,85);}
    static Data read(String json,double minimumAnchorSeparation){return validate(object(parse(json)),minimumAnchorSeparation);}
    static Data validate(Map<String,Object> root){return validate(root,85);}
    static Data validate(Map<String,Object> root,double minimumAnchorSeparation){
        require(Double.isFinite(minimumAnchorSeparation)&&minimumAnchorSeparation>0&&minimumAnchorSeparation<=10000,"Invalid anchor separation");
        String format=string(root.get("format"),40);
        boolean legacy=LEGACY.equals(format);
        require(legacy||FORMAT.equals(format),"Unsupported backup format");
        keys(root,legacy?new String[]{"format","planner","routines","labels"}:new String[]{"format","appVersion","exportedAt","planner","routines","labels","icons"});
        if(!legacy){string(root.get("appVersion"),100);integer(root.get("exportedAt"),1,253402300799999L);}
        Data data=new Data(root,legacy,minimumAnchorSeparation);
        Map<String,Object> planner=object(root.get("planner"));keys(planner,KEYS);
        for(Map.Entry<String,Object> entry:planner.entrySet()){
            Object value=parse(string(entry.getValue(),MAX_BYTES));
            bounded(value,0);planner(entry.getKey(),value);
            data.planner.put(entry.getKey(),json(value));
        }
        Map<String,Object> profiles=object(root.get("routines"));keys(profiles,PROFILES);
        for(int i=0;i<PROFILES.length;i++)if(profiles.containsKey(PROFILES[i]))profile(data,object(profiles.get(PROFILES[i])),PREFIXES[i]);
        Map<String,Object> labels=object(root.get("labels"));keys(labels,"slot8","slot9");
        for(int i=8;i<=9;i++)data.labels.put("slot"+i,string(labels.getOrDefault("slot"+i,"Custom "+(i-7)),18));
        if(!legacy){
            Map<String,Object> icons=object(root.get("icons"));keys(icons,"HELICOPTER","KITCHEN");
            for(Map.Entry<String,Object> entry:icons.entrySet()){
                List<Object> rows=array(entry.getValue(),100);
                for(Object item:rows){Map<String,Object> icon=object(item);keys(icon,"name","sample");
                    require(ProductIcons.validName(string(icon.get("name"),60)),"Invalid icon name");sample(icon.get("sample"));}
                data.routines.put("icons-v1-"+entry.getKey(),json(rows));
            }
        }
        return data;
    }

    private static void profile(Data data,Map<String,Object> p,String prefix){
        keys(p,data.legacy?new String[]{"points","rotation","width","height","swipe","swipeDuration"}:new String[]{"points","rotation","width","height","swipe","swipeDuration","visuals","autoAnchors","items"});
        int rotation=(int)integer(p.get("rotation"),-1,3),width=(int)integer(p.get("width"),-1,10000),height=(int)integer(p.get("height"),-1,10000);
        List<Object> points=array(p.get("points"),15),swipe=array(p.getOrDefault("swipe",Collections.emptyList()),80);
        long duration=integer(p.getOrDefault("swipeDuration",450L),200,2000);
        require(swipe.isEmpty()||swipe.size()>=2,"Incomplete swipe");
        Map<String,Object> visuals=data.legacy?Collections.emptyMap():object(p.get("visuals"));
        List<Object> anchors=data.legacy?Collections.emptyList():array(p.get("autoAnchors"),2);
        Map<String,Object> items=data.legacy?Collections.emptyMap():object(p.get("items"));
        boolean empty=swipe.isEmpty()&&visuals.isEmpty()&&anchors.isEmpty()&&items.isEmpty();
        for(Object row:points)if(!array(row,50).isEmpty())empty=false;
        if(rotation==-1||width<1||height<1){
            require(empty&&rotation==-1&&width==-1&&height==-1,"Invalid saved display geometry");return;
        }
        Set<String> pointKeys=new HashSet<>();
        for(int action=0;action<points.size();action++)for(Object point:array(points.get(action),50)){
            List<Object> q=point(point,width,height);
            pointKeys.add(action+":"+Math.round(((Number)q.get(0)).floatValue())+":"+Math.round(((Number)q.get(1)).floatValue()));
        }
        for(Object q:swipe)point(q,width,height);
        require(visuals.size()<=750,"Too many learned samples");
        for(Map.Entry<String,Object> entry:visuals.entrySet()){
            require(pointKeys.contains(entry.getKey()),"Learned sample has no matching saved spot");sample(entry.getValue());
        }
        require(anchors.isEmpty()||anchors.size()==2,"Two anchors are required");
        for(Object row:anchors){List<Object> a=array(row,66);require(a.size()==66,"Invalid anchor sample");point(a.subList(0,2),width,height);sample(a.subList(2,66));}
        if(anchors.size()==2){List<Object> a=array(anchors.get(0),66),b=array(anchors.get(1),66);
            require(Math.hypot(number(a.get(0),0,width)-number(b.get(0),0,width),number(a.get(1),0,height)-number(b.get(1),0,height))>data.minimumAnchorSeparation,"Farm anchors are too close together for this display");}
        keys(items,"0","1","2","3","11");
        for(Map.Entry<String,Object> entry:items.entrySet()){
            int action=Integer.parseInt(entry.getKey());Map<String,Object> item=object(entry.getValue());keys(item,"name","signature");
            String name=string(item.get("name"),60),signature=string(item.get("signature"),10000);
            require(MissionGoal.of(action,name,0,1)!=null&&action<points.size()&&!array(points.get(action),50).isEmpty(),"Invalid labelled routine");
            require(signature.equals(signature(action,array(points.get(action),50),visuals)),"Item label does not match saved samples");
            data.routines.put(prefix+"itemName"+action,name);data.routines.put(prefix+"itemSignature"+action,signature);
        }
        data.routines.put(prefix+"points",json(points));data.routines.put(prefix+"rotation",rotation);
        data.routines.put(prefix+"width",width);data.routines.put(prefix+"height",height);
        data.routines.put(prefix+"swipe",json(swipe));data.routines.put(prefix+"swipeDuration",duration);
        if(!data.legacy){data.routines.put(prefix+"visuals",json(visuals));data.routines.put(prefix+"autoAnchors",json(anchors));}
    }

    static String signature(int action,List<Object> points,Map<String,Object> visuals){
        StringBuilder out=new StringBuilder();
        for(Object raw:points){List<Object> p=array(raw,2);require(p.size()==2,"Invalid labelled point");
            String key=action+":"+Math.round(((Number)p.get(0)).floatValue())+":"+Math.round(((Number)p.get(1)).floatValue());
            require(visuals.containsKey(key),"Labelled routine is missing a learned sample");
            out.append(key).append(':').append(Arrays.hashCode(sample(visuals.get(key)))).append(';');}
        return out.toString();
    }
    private static int[] sample(Object value){
        List<Object> a=array(value,64);require(a.size()==64,"A learned sample must have 64 colours");
        int[] pixels=new int[64];for(int i=0;i<64;i++)pixels[i]=(int)integer(a.get(i),0,0xffffff);
        require(ProductIcons.useful(pixels),"Flat or invalid learned sample");return pixels;
    }
    private static List<Object> point(Object value,int width,int height){
        List<Object> p=array(value,2);require(p.size()==2,"Invalid point");
        double x=number(p.get(0),0,width),y=number(p.get(1),0,height);
        require(x<width&&y<height&&Float.isFinite((float)x)&&Float.isFinite((float)y)&&(float)x<width&&(float)y<height,"Point outside saved display");return p;
    }

    private static void planner(String key,Object value){
        switch(key){
            case "seaside-helper-v1":{
                Map<String,Object> p=object(value);keys(p,"timers","profits","stock","tasks");
                for(String kind:new String[]{"timers","profits","stock","tasks"})for(Object raw:array(p.get(kind),1000)){
                    Map<String,Object> row=object(raw);string(row.get("id"),200);string(row.get("name"),20000);
                    if(kind.equals("timers")){string(row.get("note"),20000);number(row.get("duration"),Double.MIN_VALUE,SAFE_INTEGER);number(row.get("start"),0,SAFE_INTEGER);require(number(row.get("end"),0,SAFE_INTEGER)>=((Number)row.get("start")).doubleValue(),"Timer ends before it starts");if(row.containsKey("alerted"))bool(row.get("alerted"));}
                    else if(kind.equals("profits")){number(row.get("cost"),0,SAFE_INTEGER);number(row.get("sale"),0,SAFE_INTEGER);number(row.get("duration"),Double.MIN_VALUE,SAFE_INTEGER);number(row.get("quantity"),1,SAFE_INTEGER);}
                    else if(kind.equals("stock")){integer(row.get("have"),0,SAFE_INTEGER);integer(row.get("need"),0,SAFE_INTEGER);}
                    else bool(row.get("done"));
                }break;
            }
            case "seaside-resource-plans-v1":{
                Map<String,Object> p=object(value),goals=object(p.get("goals"));String[] currencies={"Coins","RC","OP","Energy","XP"};keys(goals,currencies);
                for(Object raw:goals.values()){Map<String,Object> g=object(raw);integer(g.get("balance"),0,1000000000000L);integer(g.get("target"),1,1000000000000L);}
                for(Object raw:array(p.get("log"),1000)){Map<String,Object> r=object(raw);oneOf(r.get("currency"),currencies);integer(r.get("amount"),-1000000000000L,1000000000000L);string(r.get("note"),20000);number(r.get("at"),0,SAFE_INTEGER);}
                for(Object raw:array(p.get("rewards"),200)){Map<String,Object> r=object(raw);string(r.get("id"),200);string(r.get("name"),20000);oneOf(r.get("currency"),currencies);integer(r.get("amount"),0,1000000000000L);number(r.get("interval"),36000,31536000000L);number(r.get("next"),0,SAFE_INTEGER);}break;
            }
            case "seaside-official-bonus-guide-v1":{
                Map<String,Object> p=object(value);integer(p.get("day"),1,100000);string(p.getOrDefault("date",""),100);strings(p.get("checked"),1000,200);
                for(Object raw:array(p.get("codes"),200)){Map<String,Object> r=object(raw);string(r.get("code"),100);bool(r.get("redeemed"));}break;
            }
            case "seaside-extra-checks-v1":case "seaside-game-file-checks-v1":{
                Map<String,Object> p=object(value);string(p.get("day"),100);strings(p.get("done"),1000,200);break;
            }
            case "seaside-daily-v3":{
                Map<String,Object> p=object(value);string(p.get("day"),100);List<Object> flowers=array(p.get("flowers"),3);require(flowers.size()==3,"Three flower counts required");for(Object n:flowers)integer(n,0,10);strings(p.get("claims"),1000,200);break;
            }
            case "seaside-cloud-unlocks-v1":strings(value,1000,200);break;
            case "seaside-rates-v1":for(Object raw:array(value,200)){Map<String,Object> r=object(raw);string(r.get("name"),20000);number(r.get("minutes"),Double.MIN_VALUE,SAFE_INTEGER);number(r.get("xp"),0,SAFE_INTEGER);number(r.get("coins"),-SAFE_INTEGER,SAFE_INTEGER);}break;
            case "seaside-blueprints-v1":for(Object raw:array(value,100)){Map<String,Object> r=object(raw);string(r.get("name"),20000);string(r.get("unit"),20000);long limit=integer(r.get("limit"),0,1000000);integer(r.get("used"),0,limit);integer(r.get("cost"),1,1000000);integer(r.get("reward"),1,1000000000);}break;
            case "seaside-chain-v1":require(array(value,3).size()==3,"Three chain fields required");strings(value,3,20000);break;
            case "seaside-claim-board-v1":for(Object raw:array(value,200)){Map<String,Object> r=object(raw);string(r.get("id"),200);string(r.get("name"),20000);string(r.get("day"),100);oneOf(r.get("area"),"Blueprint daily","Cloud main","Flower Workshop","Other");oneOf(r.get("status"),"ready","working","claimed");}break;
            case "seaside-cycle-plans-v1":for(Object raw:array(value,100)){Map<String,Object> r=object(raw);require(!string(r.get("name"),80).trim().isEmpty(),"Missing plan name");integer(r.get("machines"),1,1000);integer(r.get("minutes"),1,10080);integer(r.get("yield"),1,1000000);integer(r.get("stock"),0,1000000000);integer(r.get("input"),1,1000000);integer(r.get("reserve"),0,1000000000);integer(r.get("goal"),1,1000000000);}break;
            case "seaside-missions-v1":{
                Map<String,Object> p=object(value);string(p.getOrDefault("stock",""),20000);
                for(Object raw:array(p.get("rows"),100)){Map<String,Object> r=object(raw);string(r.get("id"),200);string(r.get("name"),80);string(r.get("item"),60);string(r.get("type"),100);oneOf(r.get("mode"),"deliver","produce","other");long goal=integer(r.get("goal"),1,1000000000);integer(r.get("done"),0,goal);integer(r.get("due"),0,SAFE_INTEGER);}break;
            }
            case "seaside-money-v1":for(Object raw:array(value,100)){Map<String,Object> r=object(raw);require(!string(r.get("name"),60).trim().isEmpty(),"Missing coin-job name");integer(r.get("gross"),0,1000000000);integer(r.get("cost"),0,1000000000);integer(r.get("minutes"),1,10080);integer(r.get("batches"),0,10000);if(r.containsKey("action"))oneOf(r.get("action"),"","0","2");if(r.containsKey("item"))string(r.get("item"),60);}break;
            default:throw new IllegalArgumentException("Unknown planner data");
        }
    }

    private static void bounded(Object value,int depth){
        require(depth<=16,"Planner nesting too deep");
        if(value instanceof Map){Map<String,Object> map=object(value);require(map.size()<=100,"Too many object fields");for(Map.Entry<String,Object> e:map.entrySet()){string(e.getKey(),100);bounded(e.getValue(),depth+1);}}
        else if(value instanceof List){for(Object item:array(value,1000))bounded(item,depth+1);}
        else if(value instanceof String)string(value,20000);
        else if(value instanceof Number)number(value,-SAFE_INTEGER,SAFE_INTEGER);
        else require(value==null||value instanceof Boolean,"Invalid planner value");
    }
    @SuppressWarnings("unchecked") static Map<String,Object> object(Object value){require(value instanceof Map,"Expected an object");return (Map<String,Object>)value;}
    @SuppressWarnings("unchecked") static List<Object> array(Object value,int max){require(value instanceof List,"Expected an array");List<Object> a=(List<Object>)value;require(a.size()<=max,"Too many array entries");return a;}
    static String string(Object value,int max){require(value instanceof String&&((String)value).length()<=max,"Invalid or oversized text");return (String)value;}
    private static void strings(Object value,int max,int length){for(Object x:array(value,max))string(x,length);}
    private static void keys(Map<String,Object> value,String... allowed){Set<String> names=new HashSet<>(Arrays.asList(allowed));for(String key:value.keySet())require(names.contains(key),"Unexpected backup field: "+key);}
    private static void oneOf(Object value,String... allowed){require(Arrays.asList(allowed).contains(string(value,200)),"Unsupported value");}
    private static void bool(Object value){require(value instanceof Boolean,"Expected true or false");}
    private static double number(Object value,double min,double max){require(value instanceof Number,"Expected a number");double n=((Number)value).doubleValue();require(Double.isFinite(n)&&n>=min&&n<=max,"Number outside allowed range");return n;}
    private static long integer(Object value,long min,long max){double n=number(value,min,max);require(n==Math.rint(n),"Expected a whole number");return ((Number)value).longValue();}
    private static void require(boolean ok,String reason){if(!ok)throw new IllegalArgumentException(reason);}

    /** Strict JSON avoids JSONObject's coercions, duplicate keys, and trailing input. */
    static Object parse(String text){
        require(text!=null&&text.getBytes(StandardCharsets.UTF_8).length<=MAX_BYTES,"Backup is too large");
        Json reader=new Json(text);Object result=reader.value(0);reader.space();require(reader.at==text.length(),"Trailing backup data");return result;
    }
    static String json(Object value){StringBuilder out=new StringBuilder();write(value,out);return out.toString();}
    private static void write(Object value,StringBuilder out){
        if(value==null){out.append("null");return;}
        if(value instanceof String){out.append('"');for(char c:((String)value).toCharArray()){switch(c){case '"':out.append("\\\"");break;case '\\':out.append("\\\\");break;case '\n':out.append("\\n");break;case '\r':out.append("\\r");break;case '\t':out.append("\\t");break;default:if(c<32||c==0x2028||c==0x2029)out.append(String.format(Locale.ROOT,"\\u%04x",(int)c));else out.append(c);}}out.append('"');return;}
        if(value instanceof Boolean||value instanceof Number){if(value instanceof Number)require(Double.isFinite(((Number)value).doubleValue()),"Nonfinite JSON number");out.append(value);return;}
        boolean first=true;
        if(value instanceof Map){out.append('{');for(Map.Entry<String,Object> e:object(value).entrySet()){if(!first)out.append(',');first=false;write(e.getKey(),out);out.append(':');write(e.getValue(),out);}out.append('}');return;}
        if(value instanceof List){out.append('[');for(Object item:(List<?>)value){if(!first)out.append(',');first=false;write(item,out);}out.append(']');return;}
        throw new IllegalArgumentException("Unsupported JSON value");
    }
    private static final class Json {
        final String text;int at,nodes;
        Json(String text){this.text=text;}
        void space(){while(at<text.length()&&" \t\r\n".indexOf(text.charAt(at))>=0)at++;}
        boolean take(char c){space();if(at<text.length()&&text.charAt(at)==c){at++;return true;}return false;}
        Object value(int depth){
            require(depth<=20&&++nodes<=250000,"Backup structure too large");space();require(at<text.length(),"Incomplete JSON");char c=text.charAt(at);
            if(c=='"')return quoted();
            if(c=='{'){at++;Map<String,Object> map=new LinkedHashMap<>();if(take('}'))return map;do{space();require(at<text.length()&&text.charAt(at)=='"',"Object key needs quotes");String key=quoted();require(!map.containsKey(key),"Duplicate JSON field");require(take(':'),"Missing colon");map.put(key,value(depth+1));if(take('}'))return map;}while(take(','));throw new IllegalArgumentException("Invalid JSON object");}
            if(c=='['){at++;List<Object> list=new ArrayList<>();if(take(']'))return list;do{list.add(value(depth+1));if(take(']'))return list;}while(take(','));throw new IllegalArgumentException("Invalid JSON array");}
            for(String word:new String[]{"true","false","null"})if(text.startsWith(word,at)){at+=word.length();return word.equals("null")?null:Boolean.valueOf(word);}
            int start=at;if(c=='-')at++;require(at<text.length()&&Character.isDigit(text.charAt(at))&&text.charAt(at)<128,"Invalid JSON number");
            if(text.charAt(at)=='0')at++;else while(at<text.length()&&text.charAt(at)>='0'&&text.charAt(at)<='9')at++;
            boolean floating=false;
            if(at<text.length()&&text.charAt(at)=='.'){floating=true;at++;int digits=at;while(at<text.length()&&text.charAt(at)>='0'&&text.charAt(at)<='9')at++;require(at>digits,"Incomplete decimal");}
            if(at<text.length()&&(text.charAt(at)=='e'||text.charAt(at)=='E')){floating=true;at++;if(at<text.length()&&(text.charAt(at)=='+'||text.charAt(at)=='-'))at++;int digits=at;while(at<text.length()&&text.charAt(at)>='0'&&text.charAt(at)<='9')at++;require(at>digits,"Incomplete exponent");}
            String token=text.substring(start,at);try{if(!floating)return Long.parseLong(token);double number=Double.parseDouble(token);require(Double.isFinite(number),"Nonfinite JSON number");return number;}catch(NumberFormatException e){throw new IllegalArgumentException("Number too large",e);}
        }
        String quoted(){
            require(take('"'),"Missing quote");StringBuilder out=new StringBuilder();
            while(at<text.length()){char c=text.charAt(at++);if(c=='"')return out.toString();require(c>=32,"Unescaped JSON control");
                if(c!='\\'){out.append(c);continue;}require(at<text.length(),"Incomplete escape");char e=text.charAt(at++);
                switch(e){case '"':case '\\':case '/':out.append(e);break;case 'b':out.append('\b');break;case 'f':out.append('\f');break;case 'n':out.append('\n');break;case 'r':out.append('\r');break;case 't':out.append('\t');break;case 'u':require(at+4<=text.length(),"Incomplete unicode escape");int code=0;for(int i=0;i<4;i++){int digit=Character.digit(text.charAt(at++),16);require(digit>=0,"Invalid unicode escape");code=(code<<4)|digit;}out.append((char)code);break;default:throw new IllegalArgumentException("Invalid JSON escape");}
            }throw new IllegalArgumentException("Unclosed JSON string");
        }
    }
}
