package com.seaside.helper;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.SystemClock;
import android.util.Base64;
import java.security.MessageDigest;
import java.security.SecureRandom;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

/** Local convenience lock, not a substitute for device parental controls. */
final class FamilyAccess {
    private static long advancedUntil,helpUntil;
    private static int approvedProduction;
    private static int approvedProfile=-1;
    private static MissionGoal approvedMission;
    private static boolean approvedNavigation,approvedCoin;
    private static final java.util.ArrayList<MissionGoal> detected=new java.util.ArrayList<>();
    private static long detectedUntil;
    private static int failures;
    private static long retryAfter;
    private static SharedPreferences prefs(Context c){return c.getSharedPreferences("family-access-v1",Context.MODE_PRIVATE);}
    static boolean hasPin(Context c){return prefs(c).contains("hash");}
    static boolean advanced(){return advancedUntil>SystemClock.elapsedRealtime();}
    static void lock(){advancedUntil=0;helpUntil=0;approvedProduction=0;approvedProfile=-1;approvedMission=null;approvedNavigation=false;approvedCoin=false;}
    static boolean helpReady(){return helpUntil>SystemClock.elapsedRealtime();}
    static boolean consumeHelp(){if(!helpReady())return false;helpUntil=0;approvedMission=null;approvedNavigation=false;approvedCoin=false;return true;}
    static int production(){return helpReady()?approvedProduction:0;}
    static int profile(){return helpReady()?approvedProfile:-1;}
    static MissionGoal mission(){return helpReady()?approvedMission:null;}
    static void replaceDetected(java.util.List<MissionGoal> goals){detected.clear();if(advanced())detected.addAll(goals);detectedUntil=SystemClock.elapsedRealtime()+600000;}
    static java.util.ArrayList<MissionGoal> detectedMissions(){return advanced()&&SystemClock.elapsedRealtime()<detectedUntil?new java.util.ArrayList<>(detected):new java.util.ArrayList<>();}
    static boolean coinJob(){return helpReady()&&approvedCoin;}
    static boolean approveCoin(MissionGoal job,int profile){if(job==null||(job.action!=0&&job.action!=2)||job.remaining()>30||!approveMission(job,profile,false))return false;approvedCoin=true;return true;}
    static boolean missionNavigation(){return helpReady()&&approvedNavigation;}
    static boolean approveMission(MissionGoal goal,int profile,boolean navigation){if(goal==null||!approveHelp(0,profile))return false;approvedMission=goal;approvedNavigation=navigation;return true;}
    static boolean approveHelp(int production,int profile){if(!advanced()||profile<0||profile>2)return false;advancedUntil=0;approvedProduction=production&7;approvedProfile=profile;approvedMission=null;approvedNavigation=false;approvedCoin=false;helpUntil=SystemClock.elapsedRealtime()+120000;return true;}
    // Version 1 remembered permission was Harvest/Collect only. Preserve that exact
    // scope; production requires a new explicit approval and a version 2 signature.
    private static String legacyQuickSignature(Context c,int profile){
        if(profile<0||profile>2)return "";
        String prefix=profile==0?"":profile==1?"Island_":"Cloud_";
        SharedPreferences p=c.getSharedPreferences("farm-routines-v1",Context.MODE_PRIVATE);
        try{
            String points=p.getString(prefix+"points","[]"),visuals=p.getString(prefix+"visuals","{}"),anchors=p.getString(prefix+"autoAnchors","[]");
            int rotation=p.getInt(prefix+"rotation",-1),width=p.getInt(prefix+"width",-1),height=p.getInt(prefix+"height",-1);
            org.json.JSONArray rows=new org.json.JSONArray(points);
            if(rotation<0||width<=0||height<=0||new org.json.JSONArray(anchors).length()!=2||rows.length()<3)return "";
            org.json.JSONObject samples=new org.json.JSONObject(visuals);
            boolean learned=false;
            for(int action:new int[]{0,2}){
                org.json.JSONArray spots=rows.getJSONArray(action);
                for(int i=0;i<spots.length();i++){
                    org.json.JSONArray q=spots.getJSONArray(i);
                    String key=action+":"+Math.round((float)q.getDouble(0))+":"+Math.round((float)q.getDouble(1));
                    org.json.JSONArray sample=samples.optJSONArray(key);
                    if(sample!=null&&sample.length()==64)learned=true;
                }
            }
            if(!learned)return "";
            String input=profile+"|"+rotation+"|"+width+"|"+height+"|"+points+"|"+visuals+"|"+anchors;
            return Base64.encodeToString(MessageDigest.getInstance("SHA-256").digest(input.getBytes(java.nio.charset.StandardCharsets.UTF_8)),Base64.NO_WRAP);
        }catch(Exception e){return "";}
    }
    static String scopeSignature(Context c,int profile,int mask){
        if(profile<0||profile>2||!FarmScopePolicy.validMask(mask))return "";
        String prefix=profile==0?"":profile==1?"Island_":"Cloud_";
        SharedPreferences p=c.getSharedPreferences("farm-routines-v1",Context.MODE_PRIVATE);
        try{
            String points=p.getString(prefix+"points","[]"),visuals=p.getString(prefix+"visuals","{}"),anchors=p.getString(prefix+"autoAnchors","[]");
            int rotation=p.getInt(prefix+"rotation",-1),width=p.getInt(prefix+"width",-1),height=p.getInt(prefix+"height",-1);
            org.json.JSONArray rows=new org.json.JSONArray(points),landmarks=new org.json.JSONArray(anchors);
            if(landmarks.length()!=2||rows.length()<3)return "";
            for(int i=0;i<2;i++){
                org.json.JSONArray landmark=landmarks.getJSONArray(i);
                if(landmark.length()!=66||!validPoint(landmark,width,height))return "";
            }
            org.json.JSONObject samples=new org.json.JSONObject(visuals);
            boolean learned=false;
            for(int action:new int[]{0,2,1,3,11}){
                if(!FarmScopePolicy.permits(mask,action)||action>=rows.length())continue;
                org.json.JSONArray spots=rows.getJSONArray(action);
                for(int i=0;i<spots.length();i++){
                    org.json.JSONArray q=spots.getJSONArray(i);
                    if(q.length()!=2||!validPoint(q,width,height))return "";
                    String key=action+":"+Math.round((float)q.getDouble(0))+":"+Math.round((float)q.getDouble(1));
                    org.json.JSONArray sample=samples.optJSONArray(key);
                    if(sample!=null&&sample.length()==64)learned=true;
                }
            }
            return learned?FarmScopePolicy.signature(profile,mask,rotation,width,height,points,visuals,anchors):"";
        }catch(Exception e){return "";}
    }
    private static boolean validPoint(org.json.JSONArray point,int width,int height)throws org.json.JSONException{
        double x=point.getDouble(0),y=point.getDouble(1);
        return Double.isFinite(x)&&Double.isFinite(y)&&x>=0&&y>=0&&x<width&&y<height;
    }
    static boolean quickConfigured(Context c){return !quickScopeSignature(c).isEmpty();}
    static String quickScopeSignature(Context c){
        try{
            SharedPreferences p=prefs(c);
            int profile=p.getInt("quickFarmProfile",-1),mask=p.getInt("quickFarmProductionMask",0),version=p.getInt("quickFarmScopeVersion",1);
            String current=scopeSignature(c,profile,mask);
            return FarmScopePolicy.accepts(version,mask,p.getString("quickFarmSignature",""),
                    version==1?legacyQuickSignature(c,profile):"",current)?current:"";
        }catch(Exception e){return "";}
    }
    static boolean configureQuick(Context c,int profile,boolean enable){return configureQuick(c,profile,enable,0);}
    static boolean configureQuick(Context c,int profile,boolean enable,int productionMask){
        if(!advanced())return false;
        if(!enable)return prefs(c).edit().remove("quickFarmSignature").remove("quickFarmProfile")
                .remove("quickFarmProductionMask").remove("quickFarmScopeVersion").commit();
        String signature=scopeSignature(c,profile,productionMask);
        if(signature.isEmpty())return false;
        return prefs(c).edit().putString("quickFarmSignature",signature).putInt("quickFarmProfile",profile)
                .putInt("quickFarmProductionMask",productionMask).putInt("quickFarmScopeVersion",FarmScopePolicy.VERSION).commit();
    }
    static boolean openQuickHelp(Context c){
        if(advanced()||helpReady()||quickScopeSignature(c).isEmpty())return false;
        SharedPreferences p=prefs(c);
        approvedProduction=p.getInt("quickFarmProductionMask",0);approvedProfile=p.getInt("quickFarmProfile",-1);approvedMission=null;approvedNavigation=false;approvedCoin=false;
        helpUntil=SystemClock.elapsedRealtime()+120000;
        return true;
    }
    private static byte[] derive(char[] pin,byte[] salt)throws Exception{
        PBEKeySpec spec=new PBEKeySpec(pin,salt,60000,256);
        try{return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded();}
        finally{spec.clearPassword();java.util.Arrays.fill(pin,'\0');}
    }
    static boolean create(Context c,String pin)throws Exception{
        if(hasPin(c)||pin==null||!pin.matches("[0-9]{6}"))return false;
        byte[] salt=new byte[16];new SecureRandom().nextBytes(salt);
        byte[] hash=derive(pin.toCharArray(),salt);
        if(!prefs(c).edit().putString("salt",Base64.encodeToString(salt,Base64.NO_WRAP)).putString("hash",Base64.encodeToString(hash,Base64.NO_WRAP)).commit())return false;
        advancedUntil=SystemClock.elapsedRealtime()+600000;return true;
    }
    static boolean unlock(Context c,String pin)throws Exception{
        if(SystemClock.elapsedRealtime()<retryAfter||!hasPin(c)||pin==null||!pin.matches("[0-9]{6}"))return false;
        SharedPreferences p=prefs(c);
        byte[] salt=Base64.decode(p.getString("salt",""),Base64.NO_WRAP),hash=Base64.decode(p.getString("hash",""),Base64.NO_WRAP);
        if(!MessageDigest.isEqual(hash,derive(pin.toCharArray(),salt))){
            if(++failures>=5){retryAfter=SystemClock.elapsedRealtime()+60000;failures=0;}return false;
        }
        failures=0;retryAfter=0;helpUntil=0;advancedUntil=SystemClock.elapsedRealtime()+600000;return true;
    }
}
