package com.seaside.helper;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.GestureDescription;
import android.content.*;
import android.content.res.Configuration;
import android.graphics.*;
import android.os.*;
import android.view.*;
import android.view.accessibility.*;
import android.widget.*;
import java.util.ArrayList;

public class FarmTapService extends AccessibilityService {
    public static final String GAME = "com.funplus.familyfarm";
    private final Handler main = new Handler(Looper.getMainLooper());
    private final String[] actionNames = {"Harvest", "Plant", "Collect", "Feed", "Fertilise", "Clean", "Water", "Fish", "Custom 1", "Custom 2"};
    private final ArrayList<ArrayList<PointF>> actionPoints = new ArrayList<>();
    private int selectedAction = 0;
    private ArrayList<PointF> points = new ArrayList<>();
    private final Button[] actionButtons = new Button[actionNames.length];
    private final ArrayList<PointF> runPoints = new ArrayList<>();
    private boolean editing=false;
    private final String[] profiles={"Seaside","Island","Cloud"};
    private int profile=0, page=0;
    private Button profileButton, pageButton;
    private int recordedWidth=-1, recordedHeight=-1;
    private String runName="";
    private android.content.SharedPreferences saved;
    private WindowManager wm;
    private LinearLayout panel;
    private TextView status;
    private View recorder;
    private boolean running = false, screenOn = true;
    private int index, rounds, completed, generation, delay = 800, repeat = 1;
    private int recordedRotation = -1;
    private final int[] intervals = {500,800,1200,2000};
    private final int[] repeats = {1,3,5,10,20};
    private int delayIndex = 1, repeatIndex = 0;
    private boolean registered;
    private final BroadcastReceiver screenReceiver = new BroadcastReceiver(){
        @Override public void onReceive(Context c,Intent i){
            screenOn = Intent.ACTION_SCREEN_ON.equals(i.getAction());
            if(!screenOn){stop();removeRecorder();hidePanel();}else refresh();
        }
    };
    @Override protected void onServiceConnected(){
        wm=(WindowManager)getSystemService(WINDOW_SERVICE);
        if(actionPoints.isEmpty()){
            for(int i=0;i<actionNames.length;i++)actionPoints.add(new ArrayList<>());
            points=actionPoints.get(0);
            saved=getSharedPreferences("farm-routines-v1",MODE_PRIVATE);
            loadRoutines();
        }
        screenOn=((PowerManager)getSystemService(POWER_SERVICE)).isInteractive();
        IntentFilter f=new IntentFilter(Intent.ACTION_SCREEN_OFF);f.addAction(Intent.ACTION_SCREEN_ON);
        if(!registered){if(Build.VERSION.SDK_INT>=33)registerReceiver(screenReceiver,f,Context.RECEIVER_NOT_EXPORTED);else registerReceiver(screenReceiver,f);registered=true;}
        refresh();
    }
    private int rotation(){return wm.getDefaultDisplay().getRotation();}
    private Point dimensions(){Point p=new Point();wm.getDefaultDisplay().getRealSize(p);return p;}
    private boolean geometryMatches(){Point p=dimensions();return recordedRotation==rotation()&&recordedWidth==p.x&&recordedHeight==p.y;}
    private String prefKey(String key){return profile==0?key:profiles[profile]+"_"+key;}
    private void switchProfile(){
        if(running)return;
        stop();saveRoutines();profile=(profile+1)%profiles.length;
        for(ArrayList<PointF> a:actionPoints)a.clear();
        selectedAction=0;points=actionPoints.get(0);editing=false;loadRoutines();updateStatus();
    }
    private String actionName(int i){
        if(i<8)return actionNames[i];
        String name=getSharedPreferences("farm-custom-labels",MODE_PRIVATE).getString("slot"+i,actionNames[i]);
        return name==null||name.trim().isEmpty()?actionNames[i]:name.trim();
    }
    private void saveRoutines(){
        if(saved==null)return;
        try{org.json.JSONArray outer=new org.json.JSONArray();
            for(ArrayList<PointF> a:actionPoints){org.json.JSONArray inner=new org.json.JSONArray();
                for(PointF p:a)inner.put(new org.json.JSONArray().put(p.x).put(p.y));outer.put(inner);}
            saved.edit().putString(prefKey("points"),outer.toString()).putInt(prefKey("rotation"),recordedRotation).putInt(prefKey("width"),recordedWidth).putInt(prefKey("height"),recordedHeight).apply();
        }catch(Exception ignored){}
    }
    private void loadRoutines(){
        recordedRotation=saved.getInt(prefKey("rotation"),-1);recordedWidth=saved.getInt(prefKey("width"),-1);recordedHeight=saved.getInt(prefKey("height"),-1);
        try{if(recordedRotation==-1||!geometryMatches()){clearAll();return;}
            org.json.JSONArray outer=new org.json.JSONArray(saved.getString(prefKey("points"),"[]"));
            for(int i=0;i<Math.min(actionNames.length,outer.length());i++){
                org.json.JSONArray inner=outer.getJSONArray(i);
                for(int j=0;j<Math.min(50,inner.length());j++){org.json.JSONArray p=inner.getJSONArray(j);
                    float x=(float)p.getDouble(0),y=(float)p.getDouble(1);
                    if(Float.isFinite(x)&&Float.isFinite(y)&&x>=0&&x<recordedWidth&&y>=0&&y<recordedHeight)actionPoints.get(i).add(new PointF(x,y));}
            }
        }catch(Exception e){clearAll();}
    }
    private boolean inGame(){
        if(!screenOn || wm==null)return false;
        android.app.KeyguardManager k=(android.app.KeyguardManager)getSystemService(KEYGUARD_SERVICE);
        if(k.isKeyguardLocked())return false;
        AccessibilityNodeInfo root=getRootInActiveWindow();
        if(root==null)return false;
        try{return GAME.contentEquals(root.getPackageName()==null?"":root.getPackageName());}finally{root.recycle();}
    }
    @Override public void onAccessibilityEvent(AccessibilityEvent event){refresh();}
    private void refresh(){
        if(!inGame()){stop();removeRecorder();hidePanel();return;}
        if(recordedRotation!=-1&&!geometryMatches()){stop();clearAll();removeRecorder();}
        if(panel==null&&recorder==null)showPanel();
        updateStatus();
    }
    private void clearAll(){for(ArrayList<PointF> a:actionPoints)a.clear();recordedRotation=-1;recordedWidth=-1;recordedHeight=-1;saveRoutines();}
    private void chooseAction(int action){
        if(running)return;
        selectedAction=action;points=actionPoints.get(action);
        if(editing||points.isEmpty()){pendingName="";editing=true;updateStatus();record();}else start();
    }
    private int dp(float n){return Math.round(n*getResources().getDisplayMetrics().density);}
    private WindowManager.LayoutParams params(int width,int height,int gravity){
        WindowManager.LayoutParams p=new WindowManager.LayoutParams(width,height,WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE|WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,PixelFormat.TRANSLUCENT);
        p.gravity=gravity;return p;
    }
    private Button btn(String label,Runnable action){Button b=new Button(this);b.setText(label);b.setTextSize(12);b.setMinHeight(0);b.setMinimumHeight(dp(40));b.setPadding(dp(4),0,dp(4),0);b.setOnClickListener(v->action.run());return b;}
    private void showPanel(){
        if(panel!=null||!inGame())return;
        panel=new LinearLayout(this);panel.setOrientation(LinearLayout.VERTICAL);panel.setPadding(dp(5),dp(4),dp(5),dp(4));panel.setBackgroundColor(Color.rgb(25,65,49));
        status=new TextView(this);status.setTextColor(Color.WHITE);status.setTextSize(14);panel.addView(status);
        for(int first=page*5;first<Math.min(page*5+5,actionNames.length);first+=3){
            LinearLayout shortcuts=new LinearLayout(this);
            for(int i=first;i<Math.min(first+3,Math.min(page*5+5,actionNames.length));i++){
                final int action=i;actionButtons[i]=btn(actionName(i),()->chooseAction(action));
                actionButtons[i].setTextSize(12);shortcuts.addView(actionButtons[i]);
            }
            panel.addView(shortcuts);
        }
        LinearLayout nav=new LinearLayout(this);
        profileButton=btn(profiles[profile],this::switchProfile);nav.addView(profileButton);
        pageButton=btn("More actions",()->{if(!running){stop();page=1-page;hidePanel();showPanel();}});nav.addView(pageButton);panel.addView(nav);
        LinearLayout row=new LinearLayout(this);
        row.addView(btn("+ Farm spot",()->{if(!running&&points.size()<50)record();}));row.addView(btn("Undo",()->{if(!running&&!points.isEmpty()){pendingName="";points.remove(points.size()-1);saveRoutines();updateStatus();}}));row.addView(btn("Clear spots",()->{stop();points.clear();saveRoutines();updateStatus();}));panel.addView(row);
        LinearLayout row2=new LinearLayout(this);
        row2.addView(btn("Edit / Run",()->{if(!running){pendingName="";editing=!editing;updateStatus();}}));row2.addView(btn("Speed",()->{if(!running){pendingName="";delayIndex=(delayIndex+1)%intervals.length;delay=intervals[delayIndex];updateStatus();}}));row2.addView(btn("Repeat",()->{if(!running){pendingName="";repeatIndex=(repeatIndex+1)%repeats.length;repeat=repeats[repeatIndex];updateStatus();}}));panel.addView(row2);
        LinearLayout row3=new LinearLayout(this);
        row3.addView(btn("Farm All",this::startAll));row3.addView(btn("Run",this::start));row3.addView(btn("STOP",()->{stop();updateStatus();}));row3.addView(btn("Exit",()->{stop();disableSelf();}));panel.addView(row3);
        try{wm.addView(panel,params(-2,-2,Gravity.TOP|Gravity.CENTER_HORIZONTAL));}catch(RuntimeException e){panel=null;status=null;}
        updateStatus();
    }
    private void updateStatus(){
        if(!running&&!pendingName.isEmpty()&&SystemClock.elapsedRealtime()<=pendingUntil){if(status!=null)status.setText("Check farm view, then press "+pendingName+" again to run. STOP cancels.");return;}
        if(profileButton!=null){profileButton.setText(profiles[profile]);profileButton.setEnabled(!running);}
        if(pageButton!=null)pageButton.setText(page==0?"More actions":"Main actions");
        if(status!=null)status.setText(profiles[profile]+" · "+(running?runName:actionName(selectedAction))+" • "+(running?"RUNNING "+completed+"/"+rounds:editing?"EDIT MODE":points.isEmpty()?"Set up farm spots":"Ready to run")+"\n"+points.size()+" saved spots • "+delay+" ms • "+repeat+" rounds");
        if(actionPoints.size()==actionNames.length)for(int i=0;i<actionNames.length;i++){if(actionButtons[i]!=null){
            actionButtons[i].setText(actionName(i)+(editing||actionPoints.get(i).isEmpty()?"\nSet up":"\nRun"));
            actionButtons[i].setEnabled(!running);
        }}
    }
    private void hidePanel(){if(panel!=null){try{wm.removeView(panel);}catch(RuntimeException ignored){}panel=null;status=null;profileButton=null;pageButton=null;java.util.Arrays.fill(actionButtons,null);}}
    private void removeRecorder(){if(recorder!=null){try{wm.removeView(recorder);}catch(RuntimeException ignored){}recorder=null;}}
    private void record(){
        if(!inGame()||running||points.size()>=50)return;
        pendingName="";
        int minY=Math.max(dp(155),panel==null?0:panel.getHeight()+dp(8));
        hidePanel();
        TextView v=new TextView(this);v.setText("Set up "+actionNames[selectedAction]+": tap a safe farm spot.\nTap this top instruction area to cancel.");v.setGravity(Gravity.TOP|Gravity.CENTER_HORIZONTAL);v.setTextSize(16);v.setTextColor(Color.WHITE);v.setBackgroundColor(0x33224433);
        recorder=v;
        v.setOnTouchListener((view,event)->{
            if(event.getAction()==MotionEvent.ACTION_UP){
                float x=event.getRawX(),y=event.getRawY();
                removeRecorder();
                if(inGame()&&y>minY){Point d=dimensions();recordedRotation=rotation();recordedWidth=d.x;recordedHeight=d.y;points.add(new PointF(x,y));saveRoutines();}
                showPanel();return true;
            }return true;
        });
        try{wm.addView(v,params(-1,-1,Gravity.TOP|Gravity.LEFT));}catch(RuntimeException e){recorder=null;showPanel();}
    }
    private void start(){
        if(running||points.isEmpty()||!inGame()||!geometryMatches())return;
        begin(new ArrayList<>(points),actionNames[selectedAction],repeat);
    }
    private void startAll(){
        if(running||editing||!inGame()||!geometryMatches())return;
        ArrayList<PointF> combined=new ArrayList<>();
        // Only combine compatible main-farm routines; neighbour cleaning is separate.
        for(int i:new int[]{0,1,2,3,4,6})combined.addAll(actionPoints.get(i));
        if(combined.isEmpty())return;
        begin(combined,"Farm All",1);
    }
    private void begin(ArrayList<PointF> sequence,String name,int count){
        confirmSequence(sequence,name,count);
    }
    private String pendingName="";
    private long pendingUntil=0;
    private void confirmSequence(ArrayList<PointF> sequence,String name,int count){
        long now=SystemClock.elapsedRealtime();
        if(!name.equals(pendingName)||now>pendingUntil){
            pendingName=name;pendingUntil=now+5000;
            if(status!=null)status.setText("Check farm view: "+sequence.size()+" saved taps.\nPress "+name+" again within 5s to run. Avoid purchase dialogs.");
            return;
        }
        pendingName="";pendingUntil=0;
        runPoints.clear();runPoints.addAll(sequence);runName=name;
        running=true;editing=false;index=0;completed=0;rounds=count;int run=++generation;updateStatus();main.postDelayed(()->step(run),1200);
    }
    private void step(int run){
        if(!running||generation!=run)return;
        if(!inGame()||!geometryMatches()){stop();refresh();return;}
        PointF p=runPoints.get(index);
        int[] pos=new int[2];if(panel!=null){panel.getLocationOnScreen(pos);if(p.x>=pos[0]&&p.x<pos[0]+panel.getWidth()&&p.y>=pos[1]&&p.y<pos[1]+panel.getHeight()){stop();updateStatus();return;}}
        Path path=new Path();path.moveTo(p.x,p.y);
        GestureDescription gesture=new GestureDescription.Builder().addStroke(new GestureDescription.StrokeDescription(path,0,55)).build();
        boolean sent=dispatchGesture(gesture,new GestureResultCallback(){
            @Override public void onCompleted(GestureDescription g){
                if(!running||generation!=run)return;
                index++;if(index==runPoints.size()){index=0;completed++;}
                if(completed>=rounds){stop();updateStatus();return;}updateStatus();main.postDelayed(()->step(run),delay);
            }
            @Override public void onCancelled(GestureDescription g){if(generation==run){stop();updateStatus();}}
        },main);
        if(!sent){stop();updateStatus();}
    }
    private void stop(){pendingName="";pendingUntil=0;running=false;generation++;main.removeCallbacksAndMessages(null);}
    @Override public void onConfigurationChanged(Configuration c){super.onConfigurationChanged(c);stop();removeRecorder();hidePanel();refresh();}
    @Override public void onInterrupt(){stop();removeRecorder();hidePanel();}
    @Override public void onDestroy(){stop();removeRecorder();hidePanel();if(registered){unregisterReceiver(screenReceiver);registered=false;}super.onDestroy();}
}
