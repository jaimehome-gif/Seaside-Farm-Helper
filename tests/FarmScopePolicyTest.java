package com.seaside.helper;

public final class FarmScopePolicyTest {
    private static int checks;
    private static void check(boolean result,String message){checks++;if(!result)throw new AssertionError(message);}
    private static String scope(int profile,int mask,int rotation,int width,int height,String points,String visuals,String anchors){
        return FarmScopePolicy.signature(profile,mask,rotation,width,height,points,visuals,anchors);
    }
    public static void main(String[] args){
        String points="[[[100,200]],[],[]]",visuals="{\"0:100:200\":[1,2]}",anchors="[[500,200],[900,200]]";
        String current=scope(0,0,1,2400,1080,points,visuals,anchors);
        check(!current.isEmpty(),"A complete validated layout can be fingerprinted");
        check(current.equals(scope(0,0,1,2400,1080,points,visuals,anchors)),"An unchanged layout keeps its approval");
        check(FarmScopePolicy.accepts(1,0,"old","old",current),"Legacy approval still permits harvest and collect");
        for(int mask=1;mask<8;mask++)check(!FarmScopePolicy.accepts(1,mask,"old","old",current),"Legacy approval cannot silently gain production");
        check(!FarmScopePolicy.accepts(1,0,"old","changed",current),"A changed legacy layout requires renewed approval");
        check(FarmScopePolicy.accepts(2,0,current,"",current),"Current approval validates");
        for(int mask=1;mask<8;mask++){
            String production=scope(0,mask,1,2400,1080,points,visuals,anchors);
            check(!production.equals(current),"Every selected production scope has its own binding");
            check(FarmScopePolicy.accepts(2,mask,production,"",production),"Explicitly approved production validates");
            check(!FarmScopePolicy.accepts(2,mask,current,"",production),"Changing the saved production mask invalidates approval");
        }
        check(!current.equals(scope(1,0,1,2400,1080,points,visuals,anchors)),"Changing farm profile invalidates approval");
        check(!current.equals(scope(0,0,2,2400,1080,points,visuals,anchors)),"Rotation is bound");
        check(!current.equals(scope(0,0,1,1920,1080,points,visuals,anchors)),"Width is bound");
        check(!current.equals(scope(0,0,1,2400,1200,points,visuals,anchors)),"Height is bound");
        check(!current.equals(scope(0,0,1,2400,1080,points+" ",visuals,anchors)),"Points are bound");
        check(!current.equals(scope(0,0,1,2400,1080,points,visuals+" ",anchors)),"Learned images are bound");
        check(!current.equals(scope(0,0,1,2400,1080,points,visuals,anchors+" ")),"Landmarks are bound");
        check(!scope(0,0,1,2400,1080,"a|b","c","d").equals(scope(0,0,1,2400,1080,"a","b|c","d")),"Serialized field boundaries cannot collide");
        for(int mask=-1;mask<=8;mask++)for(int action=-1;action<=15;action++){
            boolean expected=mask>=0&&mask<=7&&(action==0||action==2||action==1&&(mask&1)!=0||action==3&&(mask&2)!=0||action==11&&(mask&4)!=0);
            check(FarmScopePolicy.permits(mask,action)==expected,"Only explicitly allowed farm jobs are permitted");
        }
        for(int version:new int[]{-1,0,3,100})check(!FarmScopePolicy.accepts(version,0,current,current,current),"Unknown approval version rejected");
        check(!FarmScopePolicy.accepts(2,0,"","",""),"Empty approval rejected");
        check(!FarmScopePolicy.accepts(1,0,"old","old",""),"Legacy approval still requires a currently valid layout");
        check(scope(-1,0,1,2400,1080,points,visuals,anchors).isEmpty(),"Invalid farm rejected");
        check(scope(0,8,1,2400,1080,points,visuals,anchors).isEmpty(),"Invalid production mask rejected");
        check(scope(0,0,4,2400,1080,points,visuals,anchors).isEmpty(),"Invalid rotation rejected");
        check(scope(0,0,1,0,1080,points,visuals,anchors).isEmpty(),"Unknown geometry rejected");
        check(scope(0,0,1,2400,1080,null,visuals,anchors).isEmpty(),"Missing layout rejected");
        System.out.println(checks+" remembered farm scope assertions passed");
    }
}
