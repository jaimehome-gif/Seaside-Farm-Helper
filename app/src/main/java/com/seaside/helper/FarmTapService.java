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
    private final String[] actionNames = {"Harvest", "Plant", "Collect"};
    private final ArrayList<ArrayList<PointF>> actionPoints = new ArrayList<>();
    private int selectedAction = 0;
    private ArrayList<PointF> points = new ArrayList<>();
    private final Button[] actionButtons = new Button[3];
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
            actionPoints.add(points);
            actionPoints.add(new ArrayList<>());
            actionPoints.add(new ArrayList<>());
        }
        screenOn=((PowerManager)getSystemService(POWER_SERVICE)).isInteractive();
        IntentFilter f=new IntentFilter(Intent.ACTION_SCREEN_OFF);f.addAction(Intent.ACTION_SCREEN_ON);
        if(!registered){if(Build.VERSION.SDK_INT>=33)registerReceiver(screenReceiver,f,Context.RECEIVER_NOT_EXPORTED);else registerReceiver(screenReceiver,f);registered=true;}
        refresh();
    }
    private int rotation(){return wm.getDefaultDisplay().getRotation();}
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
        if(recordedRotation!=-1&&rotation()!=recordedRotation){stop();clearAll();removeRecorder();}
        if(panel==null&&recorder==null)showPanel();
        updateStatus();
    }
    private void clearAll(){for(ArrayList<PointF> a:actionPoints)a.clear();recordedRotation=-1;}
    private void chooseAction(int action){
        if(running)return;
        selectedAction=action;points=actionPoints.get(action);
        if(points.isEmpty()){updateStatus();record();}else start();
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
        LinearLayout shortcuts=new LinearLayout(this);
        for(int i=0;i<actionNames.length;i++){
            final int action=i;actionButtons[i]=btn(actionNames[i],()->chooseAction(action));
            actionButtons[i].setTextSize(14);
            shortcuts.addView(actionButtons[i]);
        }
        panel.addView(shortcuts);
        LinearLayout row=new LinearLayout(this);
        row.addView(btn("+ Farm spot",()->{if(!running&&points.size()<50)record();}));row.addView(btn("Undo",()->{if(!running&&!points.isEmpty()){points.remove(points.size()-1);updateStatus();}}));row.addView(btn("Clear spots",()->{stop();points.clear();updateStatus();}));panel.addView(row);
        LinearLayout row2=new LinearLayout(this);
        row2.addView(btn("Speed",()->{if(!running){delayIndex=(delayIndex+1)%intervals.length;delay=intervals[delayIndex];updateStatus();}}));row2.addView(btn("Repeat",()->{if(!running){repeatIndex=(repeatIndex+1)%repeats.length;repeat=repeats[repeatIndex];updateStatus();}}));panel.addView(row2);
        LinearLayout row3=new LinearLayout(this);
        row3.addView(btn("Run selected",this::start));row3.addView(btn("STOP",()->{stop();updateStatus();}));row3.addView(btn("Exit",()->{stop();disableSelf();}));panel.addView(row3);
        try{wm.addView(panel,params(-2,-2,Gravity.TOP|Gravity.CENTER_HORIZONTAL));}catch(RuntimeException e){panel=null;status=null;}
        updateStatus();
    }
    private void updateStatus(){
        if(status!=null)status.setText(actionNames[selectedAction]+" • "+(running?"RUNNING "+completed+"/"+rounds:points.isEmpty()?"Set up farm spots":"Ready to run")+"\n"+points.size()+" spots • "+delay+" ms • "+repeat+" rounds");
        if(actionPoints.size()==3)for(int i=0;i<3;i++){if(actionButtons[i]!=null){
            actionButtons[i].setText(actionNames[i]+(actionPoints.get(i).isEmpty()?"\nSet up":"\nRun"));
            actionButtons[i].setEnabled(!running);
        }}
    }
    private void hidePanel(){if(panel!=null){try{wm.removeView(panel);}catch(RuntimeException ignored){}panel=null;status=null;}}
    private void removeRecorder(){if(recorder!=null){try{wm.removeView(recorder);}catch(RuntimeException ignored){}recorder=null;}}
    private void record(){
        if(!inGame()||running)return;
        hidePanel();
        TextView v=new TextView(this);v.setText("Set up "+actionNames[selectedAction]+": tap a safe farm spot.\nTap this top instruction area to cancel.");v.setGravity(Gravity.TOP|Gravity.CENTER_HORIZONTAL);v.setTextSize(16);v.setTextColor(Color.WHITE);v.setBackgroundColor(0x33224433);
        recorder=v;
        v.setOnTouchListener((view,event)->{
            if(event.getAction()==MotionEvent.ACTION_UP){
                float x=event.getRawX(),y=event.getRawY();
                removeRecorder();
                if(inGame()&&y>dp(155)){recordedRotation=rotation();points.add(new PointF(x,y));}
                showPanel();return true;
            }return true;
        });
        try{wm.addView(v,params(-1,-1,Gravity.TOP|Gravity.LEFT));}catch(RuntimeException e){recorder=null;showPanel();}
    }
    private void start(){
        if(running||points.isEmpty()||!inGame()||recordedRotation!=rotation())return;
        running=true;index=0;completed=0;rounds=repeat;int run=++generation;updateStatus();main.postDelayed(()->step(run),1200);
    }
    private void step(int run){
        if(!running||generation!=run)return;
        if(!inGame()||recordedRotation!=rotation()){stop();refresh();return;}
        PointF p=points.get(index);
        int[] pos=new int[2];if(panel!=null){panel.getLocationOnScreen(pos);if(p.x>=pos[0]&&p.x<pos[0]+panel.getWidth()&&p.y>=pos[1]&&p.y<pos[1]+panel.getHeight()){stop();updateStatus();return;}}
        Path path=new Path();path.moveTo(p.x,p.y);
        GestureDescription gesture=new GestureDescription.Builder().addStroke(new GestureDescription.StrokeDescription(path,0,55)).build();
        boolean sent=dispatchGesture(gesture,new GestureResultCallback(){
            @Override public void onCompleted(GestureDescription g){
                if(!running||generation!=run)return;
                index++;if(index==points.size()){index=0;completed++;}
                if(completed>=rounds){stop();updateStatus();return;}updateStatus();main.postDelayed(()->step(run),delay);
            }
            @Override public void onCancelled(GestureDescription g){if(generation==run){stop();updateStatus();}}
        },main);
        if(!sent){stop();updateStatus();}
    }
    private void stop(){running=false;generation++;main.removeCallbacksAndMessages(null);}
    @Override public void onConfigurationChanged(Configuration c){super.onConfigurationChanged(c);stop();clearAll();removeRecorder();hidePanel();refresh();}
    @Override public void onInterrupt(){stop();removeRecorder();hidePanel();}
    @Override public void onDestroy(){stop();removeRecorder();hidePanel();if(registered){unregisterReceiver(screenReceiver);registered=false;}super.onDestroy();}
}
