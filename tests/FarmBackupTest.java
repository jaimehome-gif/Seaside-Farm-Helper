package com.seaside.helper;

import java.util.*;
import java.util.function.Consumer;

public final class FarmBackupTest {
    private static int checks;
    private static void check(boolean pass,String message){checks++;if(!pass)throw new AssertionError(message);}
    private static Map<String,Object> map(Object... entries){Map<String,Object> out=new LinkedHashMap<>();for(int i=0;i<entries.length;i+=2)out.put((String)entries[i],entries[i+1]);return out;}
    private static List<Object> list(Object... values){return new ArrayList<>(Arrays.asList(values));}
    private static List<Object> sample(){List<Object> out=new ArrayList<>();for(int i=0;i<64;i++)out.add(i%2==0?0x102030:0xe0d0c0);return out;}
    private static List<Object> anchor(double x,double y){List<Object> out=list(x,y);out.addAll(sample());return out;}
    private static Map<String,Object> profile(){
        List<Object> points=new ArrayList<>();for(int i=0;i<15;i++)points.add(list());
        points.set(0,list(list(120.25,240.4)));
        Map<String,Object> visuals=map("0:120:240",sample());
        Map<String,Object> items=map("0",map("name","wheat","signature",FarmBackup.signature(0,FarmBackup.array(points.get(0),50),visuals)));
        return map("rotation",1,"width",2400,"height",1080,"points",points,"swipe",list(list(300,500),list(500,500)),"swipeDuration",450L,"visuals",visuals,"autoAnchors",list(anchor(600,300),anchor(900,700)),"items",items);
    }
    private static Map<String,Object> allPlanner(){
        Map<String,Object> data=map();
        data.put("seaside-helper-v1",map(
            "timers",list(map("id","timer","name","Wheat","note","Ready soon","duration",60000,"start",100000,"end",160000,"alerted",false)),
            "profits",list(map("id","profit","name","Milk","cost",1.5,"sale",5,"duration",20,"quantity",3)),
            "stock",list(map("id","stock","name","Wheat","have",4,"need",8)),
            "tasks",list(map("id","task","name","Collect","done",false))));
        data.put("seaside-resource-plans-v1",map("goals",map("Coins",map("balance",200,"target",500)),"log",list(map("currency","Coins","amount",10,"note","Harvest","at",20000)),"rewards",list(map("id","daily","name","Daily","currency","Coins","amount",10,"interval",3600000,"next",10000000))));
        data.put("seaside-official-bonus-guide-v1",map("day",2,"date","2026-12-09","checked",list("Task"),"codes",list(map("code","WELCOME","redeemed",false))));
        data.put("seaside-extra-checks-v1",map("day","2026-12-09","done",list("Checked")));
        data.put("seaside-daily-v3",map("day","2026-12-09","flowers",list(0,1,2),"claims",list("Daily login reward")));
        data.put("seaside-cloud-unlocks-v1",list("Cloud"));
        data.put("seaside-rates-v1",list(map("name","Wheat","minutes",2,"xp",1,"coins",2)));
        data.put("seaside-game-file-checks-v1",map("day","2026-12-09","done",list("Done")));
        data.put("seaside-blueprints-v1",list(map("name","Blueprint","unit","piece","limit",5,"used",1,"cost",2,"reward",10)));
        data.put("seaside-chain-v1",list("cheese 1","milk 2","cheese = milk"));
        data.put("seaside-claim-board-v1",list(map("id","reward","name","Chest","day","2026-12-09","area","Other","status","ready")));
        data.put("seaside-cycle-plans-v1",list(map("name","Cheese","machines",1,"minutes",10,"yield",1,"stock",4,"input",2,"reserve",0,"goal",2)));
        data.put("seaside-missions-v1",map("rows",list(map("id","mission","name","Milk delivery","item","milk","type","order","mode","deliver","goal",5,"done",2,"due",0)),"stock","milk 2"));
        data.put("seaside-money-v1",list(map("name","Milk","gross",5,"cost",1,"minutes",10,"batches",5,"action","2","item","milk")));
        Map<String,Object> raw=map();for(Map.Entry<String,Object> e:data.entrySet())raw.put(e.getKey(),FarmBackup.json(e.getValue()));return raw;
    }
    private static Map<String,Object> complete(){
        return map("format",FarmBackup.FORMAT,"appVersion","3.45 (60)","exportedAt",1790000000000L,
            "planner",allPlanner(),"routines",map("Seaside",profile(),"Island",profile(),"Cloud",profile()),
            "labels",map("slot8","Orchard","slot9","Flowers"),"icons",map("HELICOPTER",list(map("name","Milk","sample",sample())),"KITCHEN",list(map("name","Cheese","sample",sample()))));
    }
    private static Map<String,Object> copy(Map<String,Object> data){return FarmBackup.object(FarmBackup.parse(FarmBackup.json(data)));}
    private static Map<String,Object> seaside(Map<String,Object> data){return FarmBackup.object(FarmBackup.object(data.get("routines")).get("Seaside"));}
    private static void reject(Consumer<Map<String,Object>> change,String reason){Map<String,Object> data=complete();change.accept(data);rejectJson(FarmBackup.json(data),reason);}
    private static void rejectJson(String json,String reason){try{FarmBackup.read(json);throw new AssertionError("Accepted "+reason);}catch(IllegalArgumentException expected){checks++;}}
    private static void changePlanner(Map<String,Object> data,String key,Consumer<Object> mutate){Map<String,Object> planner=FarmBackup.object(data.get("planner"));Object value=FarmBackup.parse((String)planner.get(key));mutate.accept(value);planner.put(key,FarmBackup.json(value));}

    public static void main(String[] args){
        Map<String,Object> source=complete();String before=FarmBackup.json(source);
        FarmBackup.Data restored=FarmBackup.read(before);
        check(!restored.legacy&&restored.planner.size()==14,"Every planner store survives a complete migration");
        check(restored.routines.get("visuals").equals(FarmBackup.json(seaside(source).get("visuals"))),"Learned samples survive exactly");
        check(restored.routines.get("autoAnchors").equals(FarmBackup.json(seaside(source).get("autoAnchors"))),"Both sampled anchors survive exactly");
        check(restored.routines.containsKey("Island_visuals")&&restored.routines.containsKey("Cloud_autoAnchors"),"All three farms retain visual data");
        check(restored.routines.get("itemName0").equals("wheat")&&restored.routines.containsKey("itemSignature0"),"Item bindings survive only with matching samples");
        check(restored.routines.containsKey("icons-v1-HELICOPTER")&&restored.routines.containsKey("icons-v1-KITCHEN"),"Both product-picture libraries survive");
        check(restored.labels.get("slot8").equals("Orchard")&&restored.labels.get("slot9").equals("Flowers"),"Custom routine names survive");
        check(restored.routines.get("rotation") instanceof Integer&&restored.routines.get("swipeDuration") instanceof Long,"Restored preference number types match service readers");
        check(before.equals(FarmBackup.json(source)),"Validation does not modify its source");
        check(!restored.routines.containsKey("quickFarmSignature")&&!restored.routines.containsKey("hash"),"No consent or PIN is imported");
        FarmBackup.Data again=FarmBackup.read(FarmBackup.json(restored.document));
        check(restored.routines.equals(again.routines)&&restored.planner.equals(again.planner),"Serialized backup round trip is stable");

        Map<String,Object> legacy=copy(source);legacy.put("format",FarmBackup.LEGACY);legacy.remove("appVersion");legacy.remove("exportedAt");legacy.remove("icons");
        for(Object p:FarmBackup.object(legacy.get("routines")).values()){Map<String,Object> profile=FarmBackup.object(p);profile.remove("visuals");profile.remove("autoAnchors");profile.remove("items");}
        FarmBackup.Data old=FarmBackup.read(FarmBackup.json(legacy));
        check(old.legacy&&old.planner.size()==14&&old.routines.containsKey("points"),"Legacy backups retain planner and saved positions");
        check(!old.routines.containsKey("visuals")&&!old.routines.containsKey("autoAnchors")&&!old.routines.containsKey("icons-v1-KITCHEN"),"Legacy data cannot invent learned images");
        Map<String,Object> empty=map("format",FarmBackup.LEGACY,"planner",map(),"routines",map("Seaside",map("rotation",-1,"width",-1,"height",-1,"points",list(list()),"swipe",list(),"swipeDuration",450)),"labels",map());
        check(FarmBackup.read(FarmBackup.json(empty)).routines.isEmpty(),"An unused legacy profile is supported");

        reject(x->x.put("format","future"),"unknown format");
        reject(x->x.put("approvedProduction",7),"imported approval");
        reject(x->x.put("family-access-v1",map("hash","fake")),"imported PIN state");
        reject(x->FarmBackup.object(x.get("planner")).put("unrelated-account","{}"),"unknown localStorage key");
        reject(x->seaside(x).put("width","2400"),"numeric string coercion");
        reject(x->seaside(x).put("rotation",1.5),"fractional rotation");
        reject(x->seaside(x).put("width",10001),"oversized display");
        reject(x->seaside(x).put("height",0),"empty display with learned data");
        reject(x->seaside(x).put("rotation",-1),"uninitialized geometry with saved actions");
        reject(x->seaside(x).put("points",list(list(list(2400,240)))),"point at right display boundary");
        reject(x->seaside(x).put("points",list(list(list(120,-1)))),"negative point");
        reject(x->seaside(x).put("points",list(list(list(120,240,3)))),"point with extra coordinate");
        reject(x->seaside(x).put("points",new ArrayList<>(Collections.nCopies(16,list()))),"too many actions");
        reject(x->seaside(x).put("points",list(new ArrayList<>(Collections.nCopies(51,list(120,240))))),"too many saved spots");
        reject(x->FarmBackup.object(seaside(x).get("visuals")).put("0:999:999",sample()),"orphan learned sample");
        reject(x->FarmBackup.object(seaside(x).get("visuals")).put("0:120:240",sample().subList(0,63)),"short RGB sample");
        reject(x->{List<Object> s=sample();s.set(0,0x1000000);FarmBackup.object(seaside(x).get("visuals")).put("0:120:240",s);},"out-of-range RGB sample");
        reject(x->{List<Object> s=sample();s.set(0,0.5);FarmBackup.object(seaside(x).get("visuals")).put("0:120:240",s);},"fractional RGB sample");
        reject(x->FarmBackup.object(seaside(x).get("visuals")).put("0:120:240",new ArrayList<>(Collections.nCopies(64,0x112233))),"flat image sample");
        reject(x->seaside(x).put("autoAnchors",list(anchor(500,500))),"single landmark");
        reject(x->seaside(x).put("autoAnchors",list(anchor(500,500),anchor(500,500))),"duplicate landmarks");
        reject(x->seaside(x).put("autoAnchors",list(anchor(500,500),anchor(501,500))),"near-duplicate landmarks");
        reject(x->seaside(x).put("autoAnchors",list(anchor(500,500),anchor(585,500))),"landmarks at minimum separation");
        Map<String,Object> dense=complete();seaside(dense).put("autoAnchors",list(anchor(500,500),anchor(700,500)));
        try{FarmBackup.read(FarmBackup.json(dense),255);throw new AssertionError("Accepted anchors too close for display density");}catch(IllegalArgumentException expected){checks++;}
        check(FarmBackup.read(before,255).routines.containsKey("autoAnchors"),"Well-separated anchors survive a dense display import");
        seaside(dense).put("autoAnchors",list(anchor(500,500),anchor(570,500)));
        check(FarmBackup.read(FarmBackup.json(dense),64).routines.containsKey("autoAnchors"),"Valid low-density anchors retain the service's rounded threshold");
        seaside(dense).put("autoAnchors",list(anchor(500,500),anchor(606.1,500)));
        check(FarmBackup.read(FarmBackup.json(dense),106).routines.containsKey("autoAnchors"),"Fractional-density threshold matches the service's rounded dp value");
        reject(x->seaside(x).put("autoAnchors",list(anchor(500,500),anchor(900,1080))),"landmark outside display");
        reject(x->seaside(x).put("swipe",list(list(500,500))),"single-point swipe");
        reject(x->seaside(x).put("swipe",new ArrayList<>(Collections.nCopies(81,list(500,500)))),"too many swipe points");
        reject(x->seaside(x).put("swipeDuration",199),"too-short swipe");
        reject(x->seaside(x).put("swipeDuration",2001),"too-long swipe");
        reject(x->FarmBackup.object(FarmBackup.object(seaside(x).get("items")).get("0")).put("signature","wrong"),"mismatched item binding");
        reject(x->FarmBackup.object(FarmBackup.object(seaside(x).get("items")).get("0")).put("name","buy coins"),"payment item label");
        reject(x->FarmBackup.object(x.get("icons")).put("SHOP",list()),"unknown icon context");
        reject(x->FarmBackup.object(x.get("icons")).put("KITCHEN",new ArrayList<>(Collections.nCopies(101,map("name","Milk","sample",sample())))),"oversized picture library");
        reject(x->FarmBackup.object(x.get("icons")).put("KITCHEN",list(map("name","RC","sample",sample()))),"currency icon example");
        reject(x->FarmBackup.object(x.get("labels")).put("slot8","x".repeat(19)),"oversized custom name");
        reject(x->changePlanner(x,"seaside-helper-v1",v->FarmBackup.object(v).put("tasks",list(map("id","x","name","x","done","yes")))),"malformed task state");
        reject(x->changePlanner(x,"seaside-helper-v1",v->FarmBackup.object(v).put("timers",list(map("id","x","name","x","note","","duration",10,"start",50,"end",40)))),"inconsistent timer");
        reject(x->changePlanner(x,"seaside-cycle-plans-v1",v->FarmBackup.object(FarmBackup.array(v,100).get(0)).put("machines",0)),"zero production machines");
        reject(x->changePlanner(x,"seaside-missions-v1",v->FarmBackup.object(FarmBackup.array(FarmBackup.object(v).get("rows"),100).get(0)).put("done",6)),"mission progress above goal");
        reject(x->changePlanner(x,"seaside-daily-v3",v->FarmBackup.object(v).put("flowers",list(0,0,11))),"invalid daily count");
        reject(x->FarmBackup.object(x.get("planner")).put("seaside-helper-v1","[]"),"wrong planner structure");
        rejectJson(before+"{}","trailing JSON");
        rejectJson(before.replaceFirst("\\\"format\\\":","\"format\":\"ignored\",\"format\":"),"duplicate JSON field");
        rejectJson(before.replace("\"rotation\":1","\"rotation\":01"),"leading-zero number");
        rejectJson(before.replace("\"rotation\":1","\"rotation\":NaN"),"non-JSON NaN");
        rejectJson(before.replace("\"rotation\":1","\"rotation\":1e999"),"infinite exponent");
        rejectJson(before.replace("\"format\"","'format'"),"single-quoted JSON");
        rejectJson("[".repeat(30)+"0"+"]".repeat(30),"excessive nesting");
        rejectJson(" ".repeat(FarmBackup.MAX_BYTES+1),"oversized input");
        check(FarmBackup.parse(FarmBackup.json("Wheat\nÉté \"quoted\" \\ path")).equals("Wheat\nÉté \"quoted\" \\ path"),"Unicode and escapes round trip");
        check(FarmBackup.parse("-0.25e+2").equals(-25.0),"Valid finite decimal exponent parses");
        System.out.println(checks+" complete backup and migration validation assertions passed");
    }
}
