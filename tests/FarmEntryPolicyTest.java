package com.seaside.helper;

public final class FarmEntryPolicyTest {
    private static int checks;
    private static void check(boolean yes,String why){checks++;if(!yes)throw new AssertionError(why);}
    private static void route(boolean approved,boolean safe,boolean geometry,
                              boolean landmarks,boolean jobs,boolean scene,FarmEntryPolicy.Route expected){
        FarmEntryPolicy.Route actual=FarmEntryPolicy.choose(approved,safe,geometry,landmarks,jobs,scene);
        check(actual==expected,"Entry routing: "+approved+","+safe+","+geometry+","+landmarks+","+jobs+","+scene+" -> "+actual+" expected "+expected);
    }
    public static void main(String[] args){
        route(false,true,true,true,true,true,FarmEntryPolicy.Route.TRAINED);
        route(true,true,true,true,true,true,FarmEntryPolicy.Route.TRAINED);
        route(false,true,false,true,true,true,FarmEntryPolicy.Route.VISUAL_ONLY);
        route(false,true,true,false,true,true,FarmEntryPolicy.Route.VISUAL_ONLY);
        route(false,true,true,true,false,true,FarmEntryPolicy.Route.VISUAL_ONLY);
        route(false,true,true,true,true,false,FarmEntryPolicy.Route.VISUAL_ONLY);
        route(true,true,true,false,true,true,FarmEntryPolicy.Route.STOP);
        route(true,true,false,true,true,true,FarmEntryPolicy.Route.STOP);
        route(true,true,true,true,false,true,FarmEntryPolicy.Route.STOP);
        route(true,true,true,true,true,false,FarmEntryPolicy.Route.STOP);
        route(false,false,true,true,true,true,FarmEntryPolicy.Route.STOP);
        route(true,false,true,true,true,true,FarmEntryPolicy.Route.STOP);
        for(int mask=0;mask<16;mask++){
            boolean geometry=(mask&1)!=0,landmarks=(mask&2)!=0,jobs=(mask&4)!=0,scene=(mask&8)!=0;
            route(false,true,geometry,landmarks,jobs,scene,mask==15?FarmEntryPolicy.Route.TRAINED:FarmEntryPolicy.Route.VISUAL_ONLY);
            route(true,true,geometry,landmarks,jobs,scene,mask==15?FarmEntryPolicy.Route.TRAINED:FarmEntryPolicy.Route.STOP);
            route(false,false,geometry,landmarks,jobs,scene,FarmEntryPolicy.Route.STOP);
            route(true,false,geometry,landmarks,jobs,scene,FarmEntryPolicy.Route.STOP);
        }
        System.out.println(checks+" Farm all routing assertions passed");
    }
}
