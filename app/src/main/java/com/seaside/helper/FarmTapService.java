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
    private static volatile FarmTapService connectedService;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final Handler dutyControls = new Handler(Looper.getMainLooper());
    private final java.util.concurrent.atomic.AtomicLong dutyControlSerial=new java.util.concurrent.atomic.AtomicLong();
    private final Handler dutyTimer = new Handler(Looper.getMainLooper());
    private FarmDutySession duty;
    private boolean dutyRememberedScope;
    static boolean isConnected(){return connectedService!=null;}
    static boolean assistanceActive(){FarmTapService service=connectedService;return service!=null&&service.duty!=null&&service.duty.active();}
    static String assistanceStatus(){FarmTapService service=connectedService;return service==null?"Accessibility service is not connected.":service.dutyStatus();}
    static void requestStop(){
        FarmTapService service=connectedService;if(service==null)return;
        final long request=service.dutyControlSerial.incrementAndGet();
        if(Looper.myLooper()==Looper.getMainLooper())service.stopByUserNow();
        else service.dutyControls.post(()->{if(connectedService==service&&request==service.dutyControlSerial.get())service.stopByUserNow();});
    }
    static boolean requestFarmStart(){
        FarmTapService service=connectedService;
        if(service==null||Build.VERSION.SDK_INT<30)return false;
        final long request=service.dutyControlSerial.incrementAndGet();
        if(Looper.myLooper()==Looper.getMainLooper())return service.requestDutyStart();
        service.dutyControls.post(()->{if(connectedService==service&&request==service.dutyControlSerial.get())service.requestDutyStart();});return true;
    }
    private final String[] actionNames = {"Harvest", "Plant", "Collect", "Feed", "Fertilise", "Clean", "Water", "Fish", "Custom 1", "Custom 2", "Rewards", "Restock", "Missions", "Open missions", "Close missions"};
    private final ArrayList<ArrayList<PointF>> actionPoints = new ArrayList<>();
    private int selectedAction = 0;
    private ArrayList<PointF> points = new ArrayList<>();
    private final Button[] actionButtons = new Button[actionNames.length];
    private final ArrayList<PointF> runPoints = new ArrayList<>();
    private final ArrayList<int[]> runVisuals=new ArrayList<>();
    private final ArrayList<PointF> autoAnchors=new ArrayList<>();
    private final ArrayList<int[]> autoAnchorSamples=new ArrayList<>();
    private boolean autoPass=false, familyRun=false, panelAdvanced=false;
    private MissionGoal runningMission,lastMission;
    private ScreenContext lastScreen;
    private String iconReport="",rewardReport="",nextReport="";
    private int semanticReadRetries,semanticIdle,semanticVerifyRetry;
    private FarmWatchPolicy watchPolicy;
    private VisualGestureBudget visualGestureBudget;
    private boolean freeRewardMode,fallbackHarvestOnly,textFreeVisualOnly;
    private String readFailure="",captureFailure="",lastReadReport="";
    private View hiddenReadPanel;
    private void restoreReadPanel(){if(hiddenReadPanel!=null){hiddenReadPanel.setAlpha(1f);hiddenReadPanel=null;}}
    private String freeResourceReport="";
    private boolean semanticTreeComplete;
    private ArrayList<MissionRows.Line> semanticLines=new ArrayList<>();
    private final ArrayList<MissionGoal> semanticGoals=new ArrayList<>();
    private int semanticWidth,semanticHeight;
    private boolean semanticRun=false,semanticTextSafe=false;
    private String screenBlockReason="";
    private View visualPreview;
    private final ArrayList<String> actionTrace=new ArrayList<>();
    private boolean traceActive;
    private String evidenceSession="";
    private void trace(String stage){
        if(!traceActive)return;
        if(actionTrace.size()>=30)actionTrace.remove(0);
        actionTrace.add(stage);
        getSharedPreferences("farm-diagnostics",MODE_PRIVATE).edit().putString("trace",String.join("\n",actionTrace)).apply();
    }
    private void beginTrace(){
        actionTrace.clear();traceActive=true;
        sessionFirstRead=sessionLatestRead=null;sessionGestureAttempted=false;
        evidenceSession=java.util.UUID.randomUUID().toString();
        FarmEvidenceStore.beginSession();
        getSharedPreferences("farm-diagnostics",MODE_PRIVATE).edit()
            .putLong("traceAt",System.currentTimeMillis()).putString("traceVersion",installedVersion())
            .putString("traceSession",evidenceSession).remove("evidenceError").apply();
        trace("Started foreground farm session");
    }
    private void clearVisualPreview(){if(visualPreview!=null){try{wm.removeView(visualPreview);}catch(RuntimeException ignored){}visualPreview=null;}}
    private FarmObjects.Result farmObjects;
    private final java.util.concurrent.ExecutorService visionWorker=java.util.concurrent.Executors.newSingleThreadExecutor();
    private java.util.concurrent.Future<?> visionFuture;
    private void cancelVision(){if(visionFuture!=null){visionFuture.cancel(true);visionFuture=null;}}
    private final ArrayList<FarmObjects.Match> visualAttempts=new ArrayList<>();
    private int visualHarvested;
    private boolean visualPanelMoved;
    private FarmObjects.Result visualBaseline;
    private FarmObjects.Match visualBaselineTarget;
    private long semanticDeadline;
    private int semanticChanges;
    private final java.util.HashSet<String> semanticAttempted=new java.util.HashSet<>();
    private boolean runningCoin=false;
    private boolean readingText=false,missionReturn=false;
    private int textSerial=0;
    private ScreenReadCycle screenReadCycle;
    private ReadFrame lastReadFrame;
    private ReadFrame sessionFirstRead,sessionLatestRead;
    private boolean sessionGestureAttempted;
    private TrainedObservation lastTrainedRead;
    private TrainedFarmSession trainedSession;
    private ScreenSurveyPolicy surveySession;
    private ActionCycle gestureCycle;
    private final Handler gestureWatchdog=new Handler(Looper.getMainLooper());
    private static final long MAX_ACTION_FRAME_AGE_MS=5000;
    private static final class ReadFrame {
        final int[] pixels;
        final int width,height,screenWidth,screenHeight,rotation;
        final long requestedAt,requestedAtEpoch;
        ReadFrame(int[] pixels,int width,int height,ScreenReadCycle cycle,long requestedAt,long requestedAtEpoch){
            this.pixels=pixels;this.width=width;this.height=height;
            screenWidth=cycle.width;screenHeight=cycle.height;rotation=cycle.rotation;
            this.requestedAt=requestedAt;this.requestedAtEpoch=requestedAtEpoch;
        }
    }
    private static final class TrainedObservation {
        final int[][] samples;
        final boolean anchorsMatch;
        final long requestedAt;
        TrainedObservation(int[][] samples,boolean anchorsMatch,long requestedAt){this.samples=samples;this.anchorsMatch=anchorsMatch;this.requestedAt=requestedAt;}
    }
    private com.google.mlkit.vision.text.TextRecognizer textReader;
    private final Handler textWatchdog=new Handler(Looper.getMainLooper());
    private int missionTapLimit=50;
    private int autoHits,autoSkips,cycleHits,autoRounds=1,autoChanged,autoUnconfirmed,autoPreviewCount;
    private final java.util.HashSet<Integer> attemptedAuto=new java.util.HashSet<>();
    private final ArrayList<Integer> autoActions=new ArrayList<>();
    private int productionMask=0;
    private Button productionButton;
    private int captureSerial=0;
    private final Handler captureWatchdog=new Handler(Looper.getMainLooper());
    private long autoDeadline;
    private Button autoRoundsButton;
    private String pendingKey="";
    private boolean bottom=false;
    private final ArrayList<PointF> scanHits=new ArrayList<>();
    private boolean editing=false;
    private boolean smart=true, capturing=false, compact=true;
    private View scanMarkers;
    private boolean geometryNotice=false;
    private long resetUntil=0;
    private final ArrayList<PointF> swipePath=new ArrayList<>();
    private long swipeDuration=450;
    private Button smartButton;
    private final java.util.HashMap<String,int[]> learned=new java.util.HashMap<>();
    private String safetyMessage="";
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
            if(!screenOn){FamilyAccess.lock();if(dutyLive())pauseDuty("Screen is off. Waiting for the unlocked game.");else stop();removeRecorder();hidePanel();}else refresh();
        }
    };
    @Override protected void onServiceConnected(){
        wm=(WindowManager)getSystemService(WINDOW_SERVICE);
        if(actionPoints.isEmpty()){
            for(int i=0;i<actionNames.length;i++)actionPoints.add(new ArrayList<>());
            points=actionPoints.get(0);
            saved=getSharedPreferences("farm-routines-v1",MODE_PRIVATE);
            loadRoutines();
            loadVisuals();loadSwipe();loadAutoAnchors();
        }
        screenOn=((PowerManager)getSystemService(POWER_SERVICE)).isInteractive();
        IntentFilter f=new IntentFilter(Intent.ACTION_SCREEN_OFF);f.addAction(Intent.ACTION_SCREEN_ON);
        if(!registered){if(Build.VERSION.SDK_INT>=33)registerReceiver(screenReceiver,f,Context.RECEIVER_NOT_EXPORTED);else registerReceiver(screenReceiver,f);registered=true;}
        connectedService=this;
        refresh();
    }
    private boolean dutyLive(){return duty!=null&&duty.active();}
    private String dutyStatus(){
        if(duty==null)return "Ready to start foreground farm assistance.";
        String title;
        switch(duty.state()){
            case QUEUED:title="Waiting for Family Farm Seaside to open";break;
            case WATCHING:title="Watching the foreground farm";break;
            case WORKING:title="Working and verifying the result";break;
            case WAITING:title="Waiting for a ready farm job";break;
            case PAUSED:title="Paused until the unlocked game returns";break;
            case NEEDS_REVIEW:title="Needs review before restarting";break;
            case EXPIRED:title="Assistance session ended";break;
            default:title="Assistance stopped";
        }
        long minutes=(duty.remaining(SystemClock.elapsedRealtime())+59999L)/60000L;
        String remaining=duty.active()&&duty.state()!=FarmDutySession.State.QUEUED?" · "+(minutes>=60?minutes/60+"h "+minutes%60+"m":minutes+"m")+" left":"";
        String detail=duty.active()&&duty.state()!=FarmDutySession.State.PAUSED&&!safetyMessage.isEmpty()?safetyMessage:duty.reason();
        if(detail.length()>380)detail=detail.substring(0,377)+"…";
        String counts=trainedSession!=null?"\n"+trainedSession.attempts()+" attempts · "+trainedSession.changes()+" visible changes":visualGestureBudget!=null?"\n"+visualGestureBudget.used()+"/5 visual gestures · "+visualHarvested+" confirmed local changes":"";
        return title+remaining+"\n"+detail+counts;
    }
    private void stopByUser(){requestStop();}
    private void stopByUserNow(){
        if(duty!=null)duty.stop("Stopped by user. Tap Farm all to start a new session.");
        FamilyAccess.lock();halt("Farm help stopped.");
    }
    private boolean requestDutyStart(){
        if(dutyLive()){refresh();return true;}
        if(running||semanticRun||capturing||readingText||recorder!=null)return false;
        stop();duty=new FarmDutySession(SystemClock.elapsedRealtime());dutyRememberedScope=false;
        armDutyTimer();
        if(inGame())beginQueuedDuty();
        updateStatus();return true;
    }
    private void armDutyTimer(){
        dutyTimer.removeCallbacksAndMessages(null);
        final FarmDutySession requested=duty;
        if(requested==null||!requested.active())return;
        dutyTimer.postDelayed(()->{
            if(duty!=requested||!requested.active())return;
            if(!requested.tick(SystemClock.elapsedRealtime())){halt(requested.reason());return;}
            armDutyTimer();
        },Math.max(1,requested.remaining(SystemClock.elapsedRealtime())));
    }
    private void beginQueuedDuty(){
        if(!dutyLive()||duty.state()!=FarmDutySession.State.QUEUED||!inGame())return;
        Point size=dimensions();
        if(!duty.start(SystemClock.elapsedRealtime(),size.x,size.y,rotation())){halt(duty.reason());return;}
        armDutyTimer();startDutyWorker();
    }
    private void startDutyWorker(){
        if(!dutyLive()||!inGame())return;
        if(Build.VERSION.SDK_INT<30||dialogWarning()){halt("Close game warnings and open the farm on Android 11 or later.");return;}
        if(!FamilyAccess.helpReady()){FamilyAccess.lock();FamilyAccess.openQuickHelp(this);}
        if(!FamilyAccess.helpReady()||FamilyAccess.coinJob()||FamilyAccess.mission()!=null){startDutyVisual("Watching the farm for verified ready jobs.");return;}
        final int approved=FamilyAccess.profile(),mask=FamilyAccess.production();
        final String scope=FamilyAccess.scopeSignature(this,approved,mask);
        if(scope.isEmpty()){startDutyVisual("Saved jobs need review. Watching visible farm targets.");return;}
        if(profile!=approved){
            saveRoutines();profile=approved;for(ArrayList<PointF> a:actionPoints)a.clear();
            selectedAction=0;points=actionPoints.get(0);page=0;editing=false;loadRoutines();loadVisuals();loadSwipe();loadAutoAnchors();
        }
        if(!geometryMatches()||autoAnchors.size()!=2){startDutyVisual("Saved positions do not match this display. Watching visible farm targets.");return;}
        ArrayList<PointF> targets=new ArrayList<>();ArrayList<int[]> samples=new ArrayList<>();ArrayList<Integer> actions=new ArrayList<>();
        for(int action:new int[]{0,2,1,3,11}){
            if(!FarmScopePolicy.permits(mask,action))continue;
            for(PointF p:actionPoints.get(action)){
                int[] sample=learned.get(visualKey(action,p));if(!usefulSample(sample))continue;
                boolean conflict=false;
                for(PointF anchor:autoAnchors)if(Math.hypot(anchor.x-p.x,anchor.y-p.y)<dp(65))conflict=true;
                for(int i=0;i<targets.size();i++)if(actions.get(i)==action&&Math.hypot(targets.get(i).x-p.x,targets.get(i).y-p.y)<dp(12))conflict=true;
                if(!conflict){targets.add(new PointF(p.x,p.y));samples.add(sample.clone());actions.add(action);}
            }
        }
        if(targets.isEmpty()){startDutyVisual("No usable saved jobs at this view. Watching visible farm targets.");return;}
        boolean remembered=scope.equals(FamilyAccess.quickScopeSignature(this));
        if(!FamilyAccess.consumeHelp()){halt("The saved-job approval expired. Start Farm all again.");return;}
        stopWork();
        if(!duty.bind(FarmDutySession.Route.TRAINED,approved,mask,scope,SystemClock.elapsedRealtime())){halt("Saved-job scope could not be bound to this session.");return;}
        dutyRememberedScope=remembered;
        smart=true;autoPass=true;familyRun=true;running=true;editing=false;
        autoHits=autoSkips=cycleHits=autoChanged=autoUnconfirmed=0;attemptedAuto.clear();
        runPoints.clear();runPoints.addAll(targets);runVisuals.clear();runVisuals.addAll(samples);autoActions.clear();autoActions.addAll(actions);
        runningCoin=false;runningMission=null;missionReturn=false;runName="Foreground farm assistance";index=completed=0;rounds=1;
        if(!beginTrainedSession(FarmDutySession.MAX_DURATION_MS,TrainedFarmSession.MAX_RECURRING_ATTEMPTS,0L))return;
        hidePanel();compact=true;showPanel();
        final int token=++generation;main.postDelayed(()->scanTrainedJobs(token),700);
    }
    private void startDutyVisual(String reason){
        if(!dutyLive())return;
        if(duty.actionRequests()!=0){halt("The current worker cannot be replaced after a farming attempt. Review the farm first.");return;}
        FamilyAccess.lock();stopWork();dutyRememberedScope=false;
        if(!duty.bind(FarmDutySession.Route.VISUAL,-1,0,"",SystemClock.elapsedRealtime())){halt("Visual assistance could not start in this session.");return;}
        hidePanel();compact=true;editing=false;showPanel();
        recogniseWithoutSetup(false);
        if(semanticRun){fallbackHarvestOnly=true;trace(reason);safetyMessage=reason;updateStatus();}
    }
    private String currentDutyScope(){
        if(duty==null||duty.route()!=FarmDutySession.Route.TRAINED)return "";
        String current=FamilyAccess.scopeSignature(this,duty.profile(),duty.productionMask());
        if(dutyRememberedScope&&!current.equals(FamilyAccess.quickScopeSignature(this)))return "";
        return current;
    }
    private boolean confirmDutyScene(){
        if(!dutyLive())return duty==null;
        if(lastReadFrame==null)return false;
        boolean confirmed=duty.confirmScene(lastReadFrame.requestedAt,SystemClock.elapsedRealtime(),
            lastReadFrame.screenWidth,lastReadFrame.screenHeight,lastReadFrame.rotation,currentDutyScope());
        if(!confirmed&&!duty.active())halt(duty.reason());
        return confirmed;
    }
    private void pauseDuty(String reason){
        if(!dutyLive())return;
        if(duty.state()==FarmDutySession.State.QUEUED){updateStatus();return;}
        if(duty.state()==FarmDutySession.State.PAUSED)return;
        boolean pending=(gestureCycle!=null&&gestureCycle.active())||trainedSession!=null&&trainedSession.pendingSource()>=0;
        duty.pause(SystemClock.elapsedRealtime(),pending,reason);
        if(!duty.active()){halt(duty.reason());return;}
        if(trainedSession!=null)trainedSession.pause();
        trace("Assistance paused: "+reason+"; original scope, deadline and attempt ledgers retained");
        cancelWorkIo();running=false;semanticRun=false;clearVisualPreview();clearScan();
        safetyMessage=reason;updateStatus();
    }
    private void resumeDuty(){
        if(!dutyLive()||duty.state()!=FarmDutySession.State.PAUSED||!inGame())return;
        Point size=dimensions();
        if(!duty.resume(SystemClock.elapsedRealtime(),size.x,size.y,rotation(),currentDutyScope())){halt(duty.reason());return;}
        if(dialogWarning()){halt("Close the game warning before restarting assistance.");return;}
        trace("Game returned; requiring fresh farm images before further action");
        safetyMessage="Game returned. Rechecking the farm before any action…";
        final int token=generation;
        if(duty.route()==FarmDutySession.Route.TRAINED&&trainedSession!=null){running=true;semanticRun=false;main.postDelayed(()->scanTrainedJobs(token),700);}
        else if(duty.route()==FarmDutySession.Route.VISUAL&&watchPolicy!=null){semanticRun=true;running=false;main.postDelayed(()->semanticScan(token,null),700);}
        else{halt("The paused worker is unavailable. Start a new assistance session.");return;}
        updateStatus();
    }
    private int rotation(){return wm.getDefaultDisplay().getRotation();}
    private Point dimensions(){Point p=new Point();wm.getDefaultDisplay().getRealSize(p);return p;}
    private boolean geometryMatches(){Point p=dimensions();return recordedRotation==rotation()&&recordedWidth==p.x&&recordedHeight==p.y;}
    private String prefKey(String key){return profile==0?key:profiles[profile]+"_"+key;}
    private void switchProfile(){
        if(running||capturing)return;
        stop();safetyMessage="";saveRoutines();geometryNotice=false;resetUntil=0;profile=(profile+1)%profiles.length;productionMask=0;
        for(ArrayList<PointF> a:actionPoints)a.clear();
        selectedAction=0;points=actionPoints.get(0);page=0;editing=false;loadRoutines();loadVisuals();loadSwipe();loadAutoAnchors();updateStatus();
    }
    private String actionName(int i){
        if(i<8||i>9)return actionNames[i];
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
        try{if(recordedRotation==-1)return;
            if(recordedRotation<0||recordedRotation>3||recordedWidth<1||recordedHeight<1||recordedWidth>10000||recordedHeight>10000){clearAll();return;}
            org.json.JSONArray outer=new org.json.JSONArray(saved.getString(prefKey("points"),"[]"));
            for(int i=0;i<Math.min(actionNames.length,outer.length());i++){
                org.json.JSONArray inner=outer.getJSONArray(i);
                for(int j=0;j<Math.min(50,inner.length());j++){org.json.JSONArray p=inner.getJSONArray(j);
                    float x=(float)p.getDouble(0),y=(float)p.getDouble(1);
                    if(Float.isFinite(x)&&Float.isFinite(y)&&x>=0&&x<recordedWidth&&y>=0&&y<recordedHeight)actionPoints.get(i).add(new PointF(x,y));}
            }
        }catch(Exception e){clearAll();}
    }
    private String visualKey(PointF p){return visualKey(selectedAction,p);}
    private String visualKey(int action,PointF p){return action+":"+Math.round(p.x)+":"+Math.round(p.y);}
    private void loadVisuals(){
        learned.clear();
        if(recordedRotation==-1)return;
        try{org.json.JSONObject o=new org.json.JSONObject(saved.getString(prefKey("visuals"),"{}"));
            java.util.Iterator<String> it=o.keys();while(it.hasNext()&&learned.size()<750){String k=it.next();if(!k.matches("[0-9]+:[0-9]+:[0-9]+"))continue;org.json.JSONArray a=o.getJSONArray(k);if(a.length()!=64)continue;int[] v=new int[64];for(int i=0;i<64;i++)v[i]=a.getInt(i);learned.put(k,v);}
        }catch(Exception e){learned.clear();}
    }
    private void saveVisuals(){
        try{org.json.JSONObject o=new org.json.JSONObject();for(String k:learned.keySet()){org.json.JSONArray a=new org.json.JSONArray();for(int v:learned.get(k))a.put(v);o.put(k,a);}saved.edit().putString(prefKey("visuals"),o.toString()).apply();}catch(Exception ignored){}
    }
    private boolean dialogWarning(){
        AccessibilityNodeInfo root=activeGameRoot();if(root==null)return true;
        java.util.ArrayDeque<AccessibilityNodeInfo> queue=new java.util.ArrayDeque<>();queue.add(root);int n=0;boolean warning=false;
        try{while(!queue.isEmpty()&&n++<180){AccessibilityNodeInfo node=queue.remove();
            try{CharSequence text=node.getText(),desc=node.getContentDescription();
                String value=((text==null?"":text.toString())+" "+(desc==null?"":desc.toString())).toLowerCase(java.util.Locale.ROOT);
                if(value.contains("confirm purchase")||value.contains("spend rc")||value.contains("ranch cash purchase")||value.contains("confirm payment")||value.contains("buy now")||value.contains("payment")||value.contains("real money")||value.contains("purchase failed")||value.contains("insufficient funds")||value.contains("connection lost")){warning=true;break;}
                for(int i=0;i<Math.min(node.getChildCount(),30)&&queue.size()<180;i++){AccessibilityNodeInfo child=node.getChild(i);if(child!=null)queue.add(child);}
            }finally{node.recycle();}
        }}finally{while(!queue.isEmpty())queue.remove().recycle();}
        return warning;
    }
    private int[] visualSample(Bitmap bmp,PointF point){
        Point d=dimensions();if(bmp==null||bmp.getWidth()!=d.x||bmp.getHeight()!=d.y)return null;return sampleAt(bmp,Math.round(point.x),Math.round(point.y),dp(24));
    }
    private static int[] sampleAt(Bitmap bmp,int x,int y,int radius){
        int width=bmp.getWidth(),height=bmp.getHeight();
        if(x-radius<0||x+radius>=width||y-radius<0||y+radius>=height)return null;
        int[] v=new int[64];for(int i=0;i<64;i++){int px=x-radius+(i%8)*radius*2/7,py=y-radius+(i/8)*radius*2/7;v[i]=bmp.getPixel(px,py)&0xffffff;}return v;
    }
    private boolean visualMatch(int[] a,int[] b){
        if(a==null||b==null)return false;int sum=0,large=0;
        for(int i=0;i<64;i++){int v=Math.abs(Color.red(a[i])-Color.red(b[i]))+Math.abs(Color.green(a[i])-Color.green(b[i]))+Math.abs(Color.blue(a[i])-Color.blue(b[i]));sum+=v;if(v>105)large++;}
        return sum<=64*42&&large<=5;
    }
    private interface VisualCallback{void accept(Bitmap b);}
    private void capture(VisualCallback callback){
        captureFailure="";
        if(Build.VERSION.SDK_INT<30){captureFailure="Screenshot reading needs Android 11+";callback.accept(null);return;}
        if(!inGame()||capturing){captureFailure="Game window unavailable or screenshot already running";callback.accept(null);return;}
        capturing=true;final int request=++captureSerial;
        final Runnable timeout=()->{if(request==captureSerial&&capturing){capturing=false;captureSerial++;captureFailure="Android screenshot timed out";callback.accept(null);}};
        captureWatchdog.postDelayed(timeout,5000);
        try{takeScreenshot(Display.DEFAULT_DISPLAY,getMainExecutor(),new TakeScreenshotCallback(){
            @Override public void onSuccess(ScreenshotResult result){
                if(request!=captureSerial){result.getHardwareBuffer().close();return;}
                captureWatchdog.removeCallbacks(timeout);capturing=false;captureSerial++;
                Bitmap copy=null;
                try{if(inGame()){Bitmap h=Bitmap.wrapHardwareBuffer(result.getHardwareBuffer(),result.getColorSpace());if(h!=null){try{copy=h.copy(Bitmap.Config.ARGB_8888,false);}finally{h.recycle();}}}}
                catch(RuntimeException ignored){}finally{result.getHardwareBuffer().close();}
                if(copy==null)captureFailure="Screenshot bitmap unavailable or game lost focus";
                try{callback.accept(copy);}finally{if(copy!=null)copy.recycle();}
            }
            @Override public void onFailure(int errorCode){if(request!=captureSerial)return;captureWatchdog.removeCallbacks(timeout);capturing=false;captureSerial++;captureFailure=ScreenReadReport.captureError(errorCode);callback.accept(null);}
        });}catch(RuntimeException e){if(request==captureSerial){captureWatchdog.removeCallbacks(timeout);capturing=false;captureSerial++;captureFailure="Screenshot exception: "+e.getClass().getSimpleName();callback.accept(null);}}
    }
    private boolean safeScanPoint(int x,int y,Point d){
        int radius=dp(26);
        if(x<Math.max(radius,d.x/10)||x>d.x-Math.max(radius,d.x/10)||y<Math.max(dp(155),d.y/6)||y>d.y-Math.max(radius,d.y/7))return false;
        if(panel!=null){int[] pos=new int[2];panel.getLocationOnScreen(pos);if(x>=pos[0]-radius&&x<=pos[0]+panel.getWidth()+radius&&y>=pos[1]-radius&&y<=pos[1]+panel.getHeight()+radius)return false;}
        return true;
    }
    private boolean overlapsPanel(PointF p,int radius){
        if(panel==null)return false;int[] q=new int[2];panel.getLocationOnScreen(q);
        return FarmOverlay.blocked(p.x,p.y,q[0],q[1],q[0]+panel.getWidth(),q[1]+panel.getHeight(),radius);
    }
    private boolean usefulSample(int[] a){
        if(a==null)return false;int r=0,g=0,b=0;
        for(int c:a){r+=Color.red(c);g+=Color.green(c);b+=Color.blue(c);}
        r/=64;g/=64;b/=64;int sum=0;for(int c:a)sum+=Math.abs(Color.red(c)-r)+Math.abs(Color.green(c)-g)+Math.abs(Color.blue(c)-b);
        return sum>=64*45;
    }
    private void scanFarm(){
        if(scanMarkers!=null){clearScan();safetyMessage="Scan preview cleared";updateStatus();return;}
        if(running||capturing)return;
        if(!inGame()||!geometryMatches()||dialogWarning()){halt("Open a clear trained farm view first");return;}
        final ArrayList<int[]> templates=new ArrayList<>();for(PointF p:points){int[] a=learned.get(visualKey(p));if(usefulSample(a)){boolean duplicate=false;for(int[] t:templates)if(visualMatch(t,a)){duplicate=true;break;}if(!duplicate)templates.add(a.clone());if(templates.size()>=8)break;}}
        if(templates.isEmpty()){halt("Learn a distinct ready item in this routine first");return;}
        stop();final int token=generation;final Point dim=dimensions();
        capture(b->{
            if(token!=generation||!inGame()||!geometryMatches())return;
            if(b==null||b.getWidth()!=dim.x||b.getHeight()!=dim.y){halt("Scan unavailable on this screen");return;}
            ArrayList<PointF> hits=new ArrayList<>();
            int stride=Math.max(dp(9),Math.max(dim.x,dim.y)/150);final int radius=dp(24);
            java.util.PriorityQueue<int[]> candidates=new java.util.PriorityQueue<>((a,z)->Integer.compare(z[2],a[2]));
            for(int y=0;y<dim.y;y+=stride)for(int x=0;x<dim.x;x+=stride){
                if(!safeScanPoint(x,y,dim))continue;
                int[] sampled=sampleAt(b,x,y,radius);if(!usefulSample(sampled))continue;
                int best=Integer.MAX_VALUE;
                for(int[] template:templates){if(!visualMatch(template,sampled))continue;int score=0;for(int k=0;k<64;k++)score+=Math.abs(Color.red(template[k])-Color.red(sampled[k]))+Math.abs(Color.green(template[k])-Color.green(sampled[k]))+Math.abs(Color.blue(template[k])-Color.blue(sampled[k]));best=Math.min(best,score);}
                if(best==Integer.MAX_VALUE)continue;
                if(candidates.size()<320)candidates.add(new int[]{x,y,best});else if(best<candidates.peek()[2]){candidates.poll();candidates.add(new int[]{x,y,best});}
            }
            ArrayList<int[]> ranked=new ArrayList<>(candidates);ranked.sort((a,z)->Integer.compare(a[2],z[2]));
            for(int[] hit:ranked){boolean near=false;for(PointF q:hits)if(Math.hypot(q.x-hit[0],q.y-hit[1])<dp(32)){near=true;break;}if(!near)hits.add(new PointF(hit[0],hit[1]));if(hits.size()>=40)break;}
            if(hits.isEmpty()){halt("No similar targets found at this zoom");return;}
            View markers=new View(this){
                private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
                @Override protected void onDraw(Canvas canvas){
                    super.onDraw(canvas);paint.setStrokeWidth(dp(3));paint.setStyle(Paint.Style.STROKE);paint.setColor(Color.YELLOW);
                    for(PointF p:hits)canvas.drawCircle(p.x,p.y,dp(18),paint);
                    paint.setStyle(Paint.Style.FILL);paint.setTextSize(dp(13));int i=1;for(PointF p:hits)canvas.drawText(String.valueOf(i++),p.x+dp(18),p.y,paint);
                }
            };
            WindowManager.LayoutParams lp=params(-1,-1,Gravity.TOP|Gravity.LEFT);lp.flags|=WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE;
            try{wm.addView(markers,lp);scanMarkers=markers;scanHits.clear();scanHits.addAll(hits);safetyMessage=hits.size()+" ranked matches from "+templates.size()+" learned views. Review before saving.";diagnostic(safetyMessage);updateStatus();}
            catch(RuntimeException e){halt("Could not display scan preview");}
        });
    }
    private void reviewScan(){
        if(running||capturing||scanMarkers==null||scanHits.isEmpty()||!inGame()||!geometryMatches())return;
        final ArrayList<PointF> candidates=new ArrayList<>(scanHits);
        final ArrayList<PointF> chosen=new ArrayList<>();
        final Point before=dimensions();final int rot=rotation(),action=selectedAction,activeProfile=profile;
        stop();hidePanel();
        View picker=new View(this){
            private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
            @Override protected void onDraw(Canvas canvas){
                paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(dp(3));
                for(PointF p:candidates){paint.setColor(chosen.contains(p)?Color.GREEN:Color.YELLOW);canvas.drawCircle(p.x,p.y,dp(18),paint);}
                paint.setStyle(Paint.Style.FILL);paint.setColor(Color.rgb(25,65,49));canvas.drawRect(0,0,getWidth(),dp(76),paint);
                paint.setColor(Color.WHITE);paint.setTextSize(dp(15));canvas.drawText("Tap correct matches to select ("+chosen.size()+")",dp(8),dp(21),paint);
                canvas.drawText("SAVE SELECTED",dp(8),dp(57),paint);canvas.drawText("CANCEL",getWidth()/2f+dp(8),dp(57),paint);
            }
        };
        recorder=picker;
        picker.setOnTouchListener((v,e)->{
            if(!FamilyAccess.advanced()){stop();removeRecorder();showPanel();return true;}
            if(e.getActionMasked()==MotionEvent.ACTION_CANCEL){removeRecorder();showPanel();return true;}
            if(e.getActionMasked()!=MotionEvent.ACTION_UP)return true;
            float x=e.getRawX(),y=e.getRawY();
            if(y<dp(76)){
                if(y<dp(30))return true;
                removeRecorder();
                if(x<before.x/2f&&activeProfile==profile&&action==selectedAction&&rotation()==rot&&dimensions().equals(before)&&geometryMatches()&&inGame()&&!dialogWarning()){
                    int added=0;
                    for(PointF p:chosen){if(points.size()>=50)break;boolean duplicate=false;for(PointF old:points)if(Math.hypot(old.x-p.x,old.y-p.y)<dp(12)){duplicate=true;break;}
                        if(!duplicate){points.add(new PointF(p.x,p.y));learned.remove(visualKey(p));added++;}}
                    saveRoutines();saveVisuals();smart=true;safetyMessage=added+" selected spots saved. Learn view again before running.";
                }else safetyMessage="Scan review cancelled; no spots added.";
                showPanel();return true;
            }
            PointF nearest=null;double best=dp(25);
            for(PointF p:candidates){double distance=Math.hypot(x-p.x,y-p.y);if(distance<=best){best=distance;nearest=p;}}
            if(nearest!=null){if(chosen.contains(nearest))chosen.remove(nearest);else if(chosen.size()<40)chosen.add(nearest);v.invalidate();}
            return true;
        });
        try{wm.addView(picker,params(-1,-1,Gravity.TOP|Gravity.LEFT));}catch(RuntimeException e){recorder=null;showPanel();}
    }
    private void learnView(){clearScan();
        if(running||capturing)return;
        if(points.isEmpty()||!inGame()||!geometryMatches()){halt("Record valid spots first, then learn their view");return;}
        if(Build.VERSION.SDK_INT<30){safetyMessage="Smart view needs Android 11+";updateStatus();return;}
        if(dialogWarning()){safetyMessage="Close unexpected dialogs before learning";updateStatus();return;}
        stop();final int token=generation;final int p=profile;final ArrayList<PointF> targets=new ArrayList<>(points);
        capture(b->{if(token!=generation||p!=profile||!inGame()||!geometryMatches())return;
            if(b==null){halt("Screenshot unavailable; no samples saved");return;}
            int n=0;for(PointF point:targets){int[] v=overlapsPanel(point,dp(24))?null:visualSample(b,point);if(usefulSample(v)){learned.put(visualKey(point),v);n++;}else learned.remove(visualKey(point));}
            saveVisuals();smart=true;safetyMessage="Learned "+n+" of "+targets.size()+" selected spots; move panel if any are obscured";diagnostic(safetyMessage);updateStatus();
        });
    }
    private String installedVersion(){
        try{return getPackageManager().getPackageInfo(getPackageName(),0).versionName;}
        catch(android.content.pm.PackageManager.NameNotFoundException e){return "unknown";}
    }
    private void diagnostic(String message){
        getSharedPreferences("farm-diagnostics",MODE_PRIVATE).edit()
            .putString("last",profiles[profile]+" · "+runName+" · "+message)
            .putString("version",installedVersion()).putLong("at",System.currentTimeMillis()).apply();
    }
    private void halt(String reason){
        trace("Stopped: "+reason);diagnostic(reason);
        if(traceActive&&!sessionGestureAttempted&&sessionFirstRead!=null){
            String outcome="NO_ACTION_SENT: "+reason;
            ReadFrame later=sessionLatestRead!=null&&sessionLatestRead.requestedAt>sessionFirstRead.requestedAt?sessionLatestRead:null;
            recordEvidence(sessionFirstRead,later,new EvidenceBundle.Target("Farm view",0,0,sessionFirstRead.width,sessionFirstRead.height),"Observe farm (no gesture)",outcome.substring(0,Math.min(2000,outcome.length())));
        }
        if(dutyLive())duty.review(reason);
        dutyTimer.removeCallbacksAndMessages(null);
        stopWork();safetyMessage=reason;updateStatus();
    }
    private AccessibilityNodeInfo activeGameRoot(){
        AccessibilityNodeInfo root=getRootInActiveWindow();
        if(root!=null){
            CharSequence pkg=root.getPackageName();
            if(pkg!=null&&GAME.contentEquals(pkg))return root;
            // Do not look behind an active foreign app or dialog.
            boolean own=pkg==null||getPackageName().contentEquals(pkg);
            root.recycle();
            if(!own)return null;
        }
        // Our non-focusable overlay may temporarily become the accessibility root.
        // Accept only a unique active/focused application window owned by the game.
        AccessibilityNodeInfo match=null;
        java.util.List<AccessibilityWindowInfo> windows=getWindows();
        try{
            for(AccessibilityWindowInfo win:windows){
                if(win.getType()!=AccessibilityWindowInfo.TYPE_APPLICATION||(!win.isActive()&&!win.isFocused()))continue;
                AccessibilityNodeInfo candidate=win.getRoot();
                if(candidate==null){if(match!=null)match.recycle();return null;}
                if(!GAME.contentEquals(candidate.getPackageName()==null?"":candidate.getPackageName())||match!=null){
                    candidate.recycle();if(match!=null)match.recycle();return null;
                }
                match=candidate;
            }
            return match;
        }finally{for(AccessibilityWindowInfo win:windows)win.recycle();}
    }
    private boolean inGame(){
        if(!screenOn || wm==null)return false;
        android.app.KeyguardManager k=(android.app.KeyguardManager)getSystemService(KEYGUARD_SERVICE);
        if(k.isKeyguardLocked())return false;
        AccessibilityNodeInfo root=activeGameRoot();
        if(root==null)return false;root.recycle();return true;
    }
    @Override public void onAccessibilityEvent(AccessibilityEvent event){
        // Overlay updates are not a change of foreground game.
        if(event!=null&&event.getPackageName()!=null&&getPackageName().contentEquals(event.getPackageName())&&inGame())return;
        refresh();
    }
    private void refresh(){
        // Handler delays use awake time; elapsed time remains authoritative after
        // a long screen-off pause, including while the dashboard is foreground.
        if(dutyLive()&&!duty.tick(SystemClock.elapsedRealtime()))halt(duty.reason());
        if(!inGame()){
            if(dutyLive())pauseDuty("Game is not in the foreground. Waiting for it to return unlocked.");
            else{if(running||semanticRun||readingText)diagnostic("Game no longer active; screenshot or replay stopped");stop();}
            removeRecorder();hidePanel();return;
        }
        if(dutyLive()){
            if(!duty.tick(SystemClock.elapsedRealtime())){halt(duty.reason());return;}
            if(duty.state()==FarmDutySession.State.QUEUED)beginQueuedDuty();
            else if(duty.state()==FarmDutySession.State.PAUSED)resumeDuty();
        }
        boolean savedLayout=recordedRotation!=-1;
        boolean savedGeometryMatches=!savedLayout||geometryMatches();
        // A visual fallback has already rejected saved coordinates. Its own
        // capture geometry and onConfigurationChanged still stop live rotation.
        boolean visualDuty=dutyLive()&&duty.route()==FarmDutySession.Route.VISUAL;
        if(FarmEntryPolicy.stopForSavedGeometry(semanticRun||visualDuty,savedLayout,savedGeometryMatches,geometryNotice)){
            diagnostic("Display geometry changed; saved positions preserved");stop();removeRecorder();geometryNotice=true;
        }else if(savedGeometryMatches)geometryNotice=false;
        if(panel!=null&&panelAdvanced!=FamilyAccess.advanced()){if(!dutyLive())stop();removeRecorder();hidePanel();compact=true;}
        if(recorder!=null&&!FamilyAccess.advanced()){stop();removeRecorder();}
        if(panel==null&&recorder==null&&!capturing)showPanel();
        updateStatus();
    }
    private void clearAll(){productionMask=0;autoAnchors.clear();autoAnchorSamples.clear();if(saved!=null)saved.edit().remove(prefKey("autoAnchors")).apply();swipePath.clear();learned.clear();if(saved!=null)saved.edit().remove(prefKey("visuals")).remove(prefKey("swipe")).remove(prefKey("swipeDuration")).apply();for(ArrayList<PointF> a:actionPoints)a.clear();recordedRotation=-1;recordedWidth=-1;recordedHeight=-1;saveRoutines();}
    private void chooseAction(int action){
        if(running||capturing)return;
        if(action==12)smart=true;
        if(selectedAction!=action){stop();}safetyMessage="";selectedAction=action;points=actionPoints.get(action);
        if(editing||points.isEmpty()){pendingName="";editing=true;updateStatus();record();}else start();
    }
    private int dp(float n){return Math.round(n*getResources().getDisplayMetrics().density);}
    private WindowManager.LayoutParams params(int width,int height,int gravity){
        WindowManager.LayoutParams p=new WindowManager.LayoutParams(width,height,WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE|WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,PixelFormat.TRANSLUCENT);
        p.gravity=gravity;return p;
    }
    private Button btn(String label,Runnable action){Button b=new Button(this);b.setText(label);b.setTextSize(12);b.setMinHeight(0);b.setMinimumHeight(dp(40));b.setPadding(dp(4),0,dp(4),0);b.setOnClickListener(v->{if(panelAdvanced&&!FamilyAccess.advanced()){stop();removeRecorder();hidePanel();compact=true;showPanel();return;}action.run();});return b;}
    private void familyButton(LinearLayout row,Button b){
        b.setTextSize(11);b.setAllCaps(false);b.setSingleLine(true);
        b.setEllipsize(android.text.TextUtils.TruncateAt.END);
        b.setMinimumWidth(0);b.setMinWidth(0);
        b.setMinimumHeight(dp(40));
        row.addView(b,new LinearLayout.LayoutParams(0,dp(42),1f));
    }
    private void showFamilyPanel(){
        panel=new LinearLayout(this);panel.setOrientation(LinearLayout.VERTICAL);panel.setPadding(dp(4),dp(3),dp(4),dp(3));panel.setBackgroundColor(Color.rgb(25,65,49));
        status=new TextView(this);status.setTextColor(Color.WHITE);status.setTextSize(11);status.setMaxLines(3);status.setEllipsize(android.text.TextUtils.TruncateAt.END);
        status.setOnClickListener(v->{if(status!=null)status.setMaxLines(status.getMaxLines()==3?9:3);});panel.addView(status);
        LinearLayout buttons=new LinearLayout(this);
        Button help=btn(FamilyAccess.coinJob()?"Coin job":FamilyAccess.mission()!=null?"Mission help":"Farm all",this::startFamilyHelp);
        familyButton(buttons,help);
        Button stop=btn("STOP",this::stopByUser);
        stop.setBackgroundTintList(android.content.res.ColorStateList.valueOf(Color.rgb(192,56,45)));stop.setTextColor(Color.WHITE);
        familyButton(buttons,stop);panel.addView(buttons);
        LinearLayout checkRow=new LinearLayout(this);
        familyButton(checkRow,btn("Read screen",this::inspectScreen));
        familyButton(checkRow,btn("Free rewards",()->recogniseWithoutSetup(true)));panel.addView(checkRow);
        LinearLayout freeRow=new LinearLayout(this);
        familyButton(freeRow,btn("Mission",this::checkMissionProgress));
        familyButton(freeRow,btn("Move",()->{if(!running&&!semanticRun&&!capturing&&!readingText){stop();bottom=!bottom;hidePanel();showPanel();}}));panel.addView(freeRow);
        LinearLayout previewRow=new LinearLayout(this);familyButton(previewRow,btn("Show targets",this::previewFarmTargets));familyButton(previewRow,btn("Observe",this::observeGame));panel.addView(previewRow);
        int width=Math.min(dp(220),Math.max(dp(144),dimensions().x/3));
        try{wm.addView(panel,params(width,-2,Gravity.CENTER_VERTICAL|(bottom?Gravity.LEFT:Gravity.RIGHT)));}catch(RuntimeException e){panel=null;status=null;}
        updateStatus();
    }
    private String itemSignature(int action){
        StringBuilder signature=new StringBuilder();
        for(PointF q:actionPoints.get(action)){
            int[] sample=learned.get(visualKey(action,q));
            signature.append(visualKey(action,q)).append(':').append(java.util.Arrays.hashCode(sample)).append(';');
        }
        return signature.toString();
    }
    private String trainedItem(int action){
        if(!MissionGoal.supported(action)||actionPoints.get(action).isEmpty())return "";
        if(!itemSignature(action).equals(saved.getString(prefKey("itemSignature"+action),"")))return "";
        return saved.getString(prefKey("itemName"+action),"");
    }
    private void tagItem(){
        if(!FamilyAccess.advanced()||running||capturing||readingText||!MissionGoal.supported(selectedAction)||!geometryMatches()||points.isEmpty()){halt("Select and learn a farming routine first.");return;}
        for(PointF p:points)if(!usefulSample(learned.get(visualKey(p)))){halt("Learn every spot in this routine first.");return;}
        stop();final int active=profile,action=selectedAction;
        final String signature=itemSignature(action);
        EditText input=new EditText(this);input.setSingleLine();input.setHint("Exact item, e.g. Wheat");input.setText(trainedItem(action));input.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(60)});
        android.app.AlertDialog dialog=new android.app.AlertDialog.Builder(this)
          .setTitle("Label "+actionName(action)+" routine")
          .setMessage("Only label this routine if every spot is for the same item. Review the game and avoid purchase controls. Changing the spots or learned samples invalidates the label.")
          .setView(input).setNegativeButton("Cancel",null).setPositiveButton("Save label",(d,w)->{
            if(!FamilyAccess.advanced()||active!=profile||action!=selectedAction||!signature.equals(itemSignature(action)))return;
            MissionGoal goal=MissionGoal.of(action,input.getText().toString(),0,1);
            if(goal==null){halt("Enter a supported item name.");return;}
            saved.edit().putString(prefKey("itemName"+action),goal.itemKey()).putString(prefKey("itemSignature"+action),signature).apply();
            safetyMessage="Saved "+actionName(action)+" label: "+goal.item;updateStatus();
          }).create();
        if(dialog.getWindow()!=null)dialog.getWindow().setType(WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY);
        try{dialog.show();}catch(RuntimeException e){halt("Cannot open item label dialog");}
    }
    private boolean readGeometryMatches(ScreenReadCycle cycle){
        Point current=dimensions();
        return cycle.geometryMatches(current.x,current.y,rotation());
    }
    private boolean freshActionFrame(){
        return lastReadFrame!=null&&screenReadCycle!=null&&readFailure.isEmpty()
            &&readGeometryMatches(screenReadCycle)&&screenReadCycle.frameFresh(SystemClock.elapsedRealtime(),MAX_ACTION_FRAME_AGE_MS);
    }
    private boolean dispatchGuardedGesture(GestureDescription gesture,GestureResultCallback callback,Handler ignored){
        return dispatchGuardedGesture(gesture,callback,ignored,false);
    }
    private boolean dispatchGuardedGesture(GestureDescription gesture,GestureResultCallback callback,Handler ignored,boolean visualContinuation){
        if(gestureCycle!=null&&gestureCycle.active())return false;
        if(dutyLive()&&(!confirmDutyScene()||!duty.actionStarted(SystemClock.elapsedRealtime(),visualContinuation))){halt("Assistance needs a fresh verified farm view before another action.");return false;}
        if(traceActive)sessionGestureAttempted=true;
        final int token=generation;
        final ActionCycle cycle=new ActionCycle(SystemClock.elapsedRealtime(),10000);
        gestureCycle=cycle;
        final Runnable timeout=new Runnable(){
            @Override public void run(){
                if(token!=generation||gestureCycle!=cycle)return;
                if(cycle.expire(SystemClock.elapsedRealtime())==ActionCycle.Result.TIMED_OUT){
                    gestureCycle=null;halt("Android did not confirm the gesture in time. The target will not be tapped again in this session.");
                }else if(cycle.active())gestureWatchdog.postDelayed(this,Math.max(1,cycle.remainingMillis(SystemClock.elapsedRealtime())));
            }
        };
        gestureWatchdog.postDelayed(timeout,10000);
        GestureResultCallback guarded=new GestureResultCallback(){
            private void settle(GestureDescription action,ActionCycle.Result reported){
                if(token!=generation||gestureCycle!=cycle)return;
                ActionCycle.Result result=cycle.resolve(reported,SystemClock.elapsedRealtime());
                if(result==null)return;
                gestureWatchdog.removeCallbacks(timeout);gestureCycle=null;
                if(result==ActionCycle.Result.TIMED_OUT){halt("Android gesture confirmation arrived too late. Stopped without repeating the action.");return;}
                if(result==ActionCycle.Result.COMPLETED)callback.onCompleted(action);
                else callback.onCancelled(action);
            }
            @Override public void onCompleted(GestureDescription action){settle(action,ActionCycle.Result.COMPLETED);}
            @Override public void onCancelled(GestureDescription action){settle(action,ActionCycle.Result.CANCELLED);}
        };
        boolean accepted;
        try{accepted=dispatchGesture(gesture,guarded,main);}catch(RuntimeException failure){accepted=false;}
        if(!accepted&&gestureCycle==cycle){cycle.resolve(ActionCycle.Result.REJECTED,SystemClock.elapsedRealtime());gestureWatchdog.removeCallbacks(timeout);gestureCycle=null;}
        return accepted;
    }
    private boolean currentScreenRead(int request,int token,ScreenReadCycle cycle){
        return request==textSerial&&token==generation&&screenReadCycle==cycle&&cycle.active();
    }
    private void saveReadReport(ScreenReadCycle cycle,String summary){
        getSharedPreferences("farm-diagnostics",MODE_PRIVATE).edit()
            .putString("readSummary",summary).putString("readTiming",cycle.timing(SystemClock.elapsedRealtime()))
            .putLong("readAt",System.currentTimeMillis()).putString("readVersion",installedVersion()).apply();
    }
    private void finishScreenRead(int request,int token,ScreenReadCycle cycle,
            java.util.function.Consumer<java.util.ArrayList<MissionGoal>> callback,
            ArrayList<MissionGoal> rows,String failure){
        if(currentScreenRead(request,token,cycle)&&dutyLive()&&!inGame()){
            pauseDuty("Game is not in the foreground. Waiting for it to return unlocked.");return;
        }
        if(!currentScreenRead(request,token,cycle)||!cycle.finish(SystemClock.elapsedRealtime()))return;
        textWatchdog.removeCallbacksAndMessages(null);readingText=false;cancelVision();restoreReadPanel();
        if(failure!=null){
            readFailure=failure;lastScreen=null;farmObjects=null;lastReadFrame=null;lastTrainedRead=null;semanticTextSafe=false;
            trace("Read failed during "+cycle.stageName()+": "+failure);
        }
        saveReadReport(cycle,failure==null?lastReadReport:failure);
        callback.accept(rows);
    }
    private void readScreenText(java.util.function.Consumer<java.util.ArrayList<MissionGoal>> callback){
        readScreenText(callback,null,null,false);
    }
    private void readScreenText(java.util.function.Consumer<java.util.ArrayList<MissionGoal>> callback,
            FarmObjects.Result reference,FarmObjects.Match target,boolean trained){
        clearVisualPreview();
        readFailure="";lastReadReport="";
        if(dutyLive()&&!inGame()){pauseDuty("Game is not in the foreground. Waiting for it to return unlocked.");return;}
        if(readingText||capturing||(running&&!(surveySession!=null||(trained&&autoPass&&trainedSession!=null)))||Build.VERSION.SDK_INT<30||!inGame()){readFailure=Build.VERSION.SDK_INT<30?"Needs Android 11+":"Game window not available or another action is running";callback.accept(null);return;}
        final int token=generation,request=++textSerial;
        final Point display=dimensions();
        final ScreenReadCycle cycle=new ScreenReadCycle(SystemClock.elapsedRealtime(),display.x,display.y,rotation());
        screenReadCycle=cycle;
        final Rect overlay=new Rect();
        if(panel!=null){hiddenReadPanel=panel;panel.setAlpha(0f);}
        lastScreen=null;farmObjects=null;lastReadFrame=null;lastTrainedRead=null;iconReport="";rewardReport="";nextReport="";freeResourceReport="";semanticTextSafe=false;textFreeVisualOnly=false;screenBlockReason="";semanticLines.clear();readingText=true;
        final Runnable timeout=()->finishScreenRead(request,token,cycle,callback,null,"Timed out during "+cycle.stageName());
        textWatchdog.postDelayed(timeout,25000);
        main.postDelayed(()->{
            if(!currentScreenRead(request,token,cycle))return;
            final long requestedAt=SystemClock.elapsedRealtime(),requestedAtEpoch=System.currentTimeMillis();
            cycle.captureRequested(requestedAt);
            capture(b->{
            if(!currentScreenRead(request,token,cycle))return;
            restoreReadPanel();
            if(!inGame()||b==null){finishScreenRead(request,token,cycle,callback,null,captureFailure.isEmpty()?"Game window changed during capture":captureFailure);return;}
            if(!readGeometryMatches(cycle)||!cycle.geometryMatches(b.getWidth(),b.getHeight(),rotation())){
                finishScreenRead(request,token,cycle,callback,null,"Display size or rotation changed during capture");return;
            }
            Bitmap owned;
            try{owned=b.copy(Bitmap.Config.ARGB_8888,false);}catch(RuntimeException e){owned=null;}
            if(owned==null){finishScreenRead(request,token,cycle,callback,null,"Screenshot memory copy failed");return;}
            final Bitmap picture=owned;
            try{
                cycle.advance(ScreenReadCycle.Stage.TEXT,SystemClock.elapsedRealtime());
                if(textReader==null)textReader=com.google.mlkit.vision.text.TextRecognition.getClient(com.google.mlkit.vision.text.latin.TextRecognizerOptions.DEFAULT_OPTIONS);
                textReader.process(com.google.mlkit.vision.common.InputImage.fromBitmap(picture,0))
                  .addOnCompleteListener(getMainExecutor(),task->{
                    try{
                        if(!currentScreenRead(request,token,cycle))return;
                        if(!inGame()){finishScreenRead(request,token,cycle,callback,null,"Game window unavailable after text recognition");return;}
                        if(!readGeometryMatches(cycle)){finishScreenRead(request,token,cycle,callback,null,"Display size or rotation changed during text recognition");return;}
                        if(!task.isSuccessful()||task.getResult()==null){finishScreenRead(request,token,cycle,callback,null,"Text recognizer failed"+(task.getException()==null?"":": "+task.getException().getClass().getSimpleName()));return;}
                        ArrayList<MissionRows.Line> lines=new ArrayList<>();
                        ArrayList<MissionGoal> result=new ArrayList<>();java.util.HashSet<String> seen=new java.util.HashSet<>();
                        for(com.google.mlkit.vision.text.Text.TextBlock block:task.getResult().getTextBlocks()){
                            // Only parse a single line or an intact block; never merge unrelated rows.
                            ArrayList<String> labels=new ArrayList<>();Rect blockBox=block.getBoundingBox();if(blockBox!=null&&!Rect.intersects(overlay,blockBox))labels.add(block.getText());
                            for(com.google.mlkit.vision.text.Text.Line line:block.getLines()){Rect box=line.getBoundingBox();if(box==null||Rect.intersects(overlay,box))continue;labels.add(line.getText());if(lines.size()<251)lines.add(new MissionRows.Line(line.getText(),box.left,box.top,box.right,box.bottom));}
                            for(String label:labels){MissionGoal g=MissionGoal.readProgress(label);if(g!=null&&seen.add(g.key())&&result.size()<20)result.add(g);}
                        }
                        final int sw=picture.getWidth(),sh=picture.getHeight();
                        final TrainedObservation training;
                        if(trained){
                            int[][] samples=new int[runPoints.size()][];
                            for(int i=0;i<samples.length;i++)samples[i]=visualSample(picture,runPoints.get(i));
                            training=new TrainedObservation(samples,autoSceneMatches(picture),requestedAt);
                        }else training=null;
                        final ScreenContext observed=ScreenContext.read(lines,sw,sh);
                        final int[] stats=gameNodeStats();
                        final String next=FarmNext.report(observed,lines,sw,sh);
                        final String free=String.join("\n",FreeResources.observations(observed,lines,sw,sh));
                        final String rewards=RewardReader.eligible(observed.kind)?android.text.TextUtils.join("\n",RewardReader.read(lines,sw,sh)):"";
                        final String icons=observed.kind==ScreenContext.Kind.HELICOPTER||observed.kind==ScreenContext.Kind.KITCHEN?readProductIcons(picture,lines,observed.kind):"";
                        if(observed.mayReadMission()){
                            for(MissionGoal g:MissionRows.read(lines,sw,sh))if(seen.add(g.key())&&result.size()<20)result.add(g);
                        }else result.clear();
                        Bitmap small=Bitmap.createScaledBitmap(picture,480,Math.max(1,Math.round(sh*480f/sw)),true);
                        final int vw=small.getWidth(),vh=small.getHeight();
                        final int[] pixels=new int[vw*vh];
                        try{small.getPixels(pixels,0,vw,0,0,vw,vh);}finally{if(small!=picture)small.recycle();}
                        cycle.advance(ScreenReadCycle.Stage.MATCHING,SystemClock.elapsedRealtime());
                        visionFuture=visionWorker.submit(()->{
                            try{
                                boolean local=reference!=null&&target!=null;
                                VisualFarm.Result vision=local||trained?new VisualFarm.Result(VisualFarm.clear(pixels,vw,vh),false,-1,-1):VisualFarm.inspect(pixels,vw,vh);
                                FarmObjects.Recheck checked=local&&vision.clear&&observed.kind==ScreenContext.Kind.UNKNOWN?FarmObjects.recheck(pixels,vw,vh,reference,target):null;
                                FarmObjects.Result objects=local?(checked!=null&&checked.ready?checked.scene:null):
                                    !trained&&vision.clear&&observed.kind==ScreenContext.Kind.UNKNOWN?FarmObjects.inspect(pixels,vw,vh):null;
                                if(Thread.currentThread().isInterrupted())return;
                                main.post(()->{
                                    if(!currentScreenRead(request,token,cycle))return;
                                    if(!inGame()){finishScreenRead(request,token,cycle,callback,null,"Game window unavailable after crop matching");return;}
                                    if(!readGeometryMatches(cycle)){finishScreenRead(request,token,cycle,callback,null,"Display size or rotation changed during crop matching");return;}
                                    lastScreen=observed;semanticLines=new ArrayList<>(lines);semanticWidth=sw;semanticHeight=sh;farmObjects=objects;
                                    lastReadFrame=new ReadFrame(pixels,vw,vh,cycle,requestedAt,requestedAtEpoch);lastTrainedRead=training;
                                    if(traceActive){if(sessionFirstRead==null)sessionFirstRead=lastReadFrame;sessionLatestRead=lastReadFrame;}
                                    lastReadReport=(checked!=null?checked.message:objects!=null&&!objects.found.isEmpty()?objects.message():trained?"Fresh trained farm state checked.":vision.message())+"\n"+ScreenReadReport.summary(lines,sw,sh,stats[0],stats[1]);
                                    screenBlockReason=!vision.clear?"Screenshot clarity check failed":AutonomousJob.screenBlock(observed,lines,sw,sh);
                                    // Some graphical farm screens contain NO readable text.
                                    // Only the no-training visual path may use an exceptionally
                                    // strong, text-free farm image instead. Never bypass actual
                                    // OCR words, warnings, dialogs, trained or semantic panels.
                                    if(!trained&&vision.clear&&(screenBlockReason.equals("No usable OCR lines or too many lines")
                                            ||screenBlockReason.equals("No readable game text"))){
                                        FarmVisualGate.Reason visualGate=local?
                                            FarmVisualGate.assessLocal(observed,lines,reference,checked,pixels,vw,vh,stats[0],stats[1]):
                                            FarmVisualGate.assess(observed,lines,objects,pixels,vw,vh,stats[0],stats[1]);
                                        if(visualGate==FarmVisualGate.Reason.STRONG_FARM){
                                            screenBlockReason="";
                                            textFreeVisualOnly=true;
                                            lastReadReport+="\nNo readable text; five or more separated farm references, stable anchors and no obvious centre modal verified. Visual crop checks only.";
                                            trace("OCR-free visual farm fallback: "+(local?"fresh local crop recheck":"full farm image"));
                                        }else{
                                            lastReadReport+="\nText-free visual fallback refused: "+visualGate;
                                        }
                                    }
                                    semanticTextSafe=screenBlockReason.isEmpty();
                                    String supply=result.isEmpty()?"":FarmSupplyChain.summary(result.get(0).item);
                                    nextReport=supply.isEmpty()?next:next+"\n"+supply;
                                    freeResourceReport=free;rewardReport=rewards;iconReport=icons;
                                    finishScreenRead(request,token,cycle,callback,result,null);
                                });
                            }catch(java.util.concurrent.CancellationException ignored){}
                            catch(RuntimeException failure){
                                main.post(()->{
                                    finishScreenRead(request,token,cycle,callback,null,"Visual recognition failed: "+failure.getClass().getSimpleName());
                                });
                            }
                        });
                    }catch(RuntimeException failure){
                        finishScreenRead(request,token,cycle,callback,null,"Screen analysis failed: "+failure.getClass().getSimpleName());
                    }finally{picture.recycle();}
                  });
            }catch(RuntimeException ex){picture.recycle();finishScreenRead(request,token,cycle,callback,null,"Text recognition exception: "+ex.getClass().getSimpleName());}
            });
        },350);
    }
    private void checkMissionProgress(){
        if(running||capturing||readingText||recorder!=null)return;
        if(lastMission==null){halt("No mission run to check yet.");return;}
        final MissionGoal expected=lastMission;stop();final int token=generation;
        safetyMessage="Reading mission progress…";updateStatus();
        readScreenText(rows->{
            if(token!=generation)return;
            MissionGoal first=MissionGoal.matchingProgress(expected,rows);
            if(first==null){halt("Mission progress not confirmed. Open its mission screen.");return;}
            main.postDelayed(()->{
                if(token!=generation||!inGame())return;
                readScreenText(secondRows->{
                    if(token!=generation)return;
                    MissionGoal second=MissionGoal.matchingProgress(expected,secondRows);
                    if(!MissionGoal.agree(first,second)){halt("Progress readings differ. Check in game.");return;}
                    lastMission=second;
                    if(second.remaining()==0)halt("Screen reads "+second.done+"/"+second.total+" — check your reward in game.");
                    else halt("Screen reads "+second.done+"/"+second.total+" "+second.item+". "+second.remaining()+" left.");
                });
            },1200);
        });
    }
    private boolean iconContext(ScreenContext.Kind kind){return kind==ScreenContext.Kind.HELICOPTER||kind==ScreenContext.Kind.KITCHEN;}
    private ArrayList<ProductIcons.Sample> iconLibrary(ScreenContext.Kind kind){
        ArrayList<ProductIcons.Sample> result=new ArrayList<>();
        try{
            org.json.JSONArray rows=new org.json.JSONArray(saved.getString("icons-v1-"+kind.name(),"[]"));
            for(int i=0;i<Math.min(rows.length(),100);i++){
                org.json.JSONObject row=rows.getJSONObject(i);
                String name=row.getString("name");org.json.JSONArray v=row.getJSONArray("sample");
                if(!ProductIcons.validName(name)||v.length()!=64)continue;
                int[] values=new int[64];for(int j=0;j<64;j++)values[j]=v.getInt(j);
                if(ProductIcons.useful(values))result.add(new ProductIcons.Sample(name,values));
            }
        }catch(Exception e){result.clear();}
        return result;
    }
    private void teachIcon(){
        if(!FamilyAccess.advanced()||running||capturing||readingText||recorder!=null)return;
        stop();safetyMessage="Reading icon panel…";updateStatus();
        readScreenText(rows->{
            if(!FamilyAccess.advanced()||rows==null||lastScreen==null||!iconContext(lastScreen.kind)){halt("Open a readable Helicopter Order or Kitchen panel first.");return;}
            final ScreenContext.Kind kind=lastScreen.kind;
            final int token=generation;
            EditText name=new EditText(this);name.setSingleLine();name.setHint("Exact product name");name.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(60)});
            android.app.AlertDialog dialog=new android.app.AlertDialog.Builder(this).setTitle("Teach product picture")
              .setMessage("Check the item name in the game first. Teach only a clear, full-colour product picture above its quantity, never a purchase button. This is a read-only label.")
              .setView(name).setNegativeButton("Cancel",null).setPositiveButton("Select picture",(d,w)->{
                String label=name.getText().toString().trim();
                if(!FamilyAccess.advanced()||generation!=token||!ProductIcons.validName(label))return;
                main.postDelayed(()->{if(FamilyAccess.advanced()&&generation==token&&inGame())pickIcon(kind,label);},500);
              }).create();
            if(dialog.getWindow()!=null)dialog.getWindow().setType(WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY);
            try{dialog.show();}catch(RuntimeException e){halt("Unable to open icon label dialog.");}
        });
    }
    private void pickIcon(ScreenContext.Kind kind,String label){
        if(!FamilyAccess.advanced()||running||capturing||recorder!=null||!inGame())return;
        stop();hidePanel();final int token=generation;final Point size=dimensions();final int rot=rotation();
        View picker=new View(this){
            final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
            @Override protected void onDraw(Canvas c){paint.setColor(Color.rgb(25,65,49));c.drawRect(0,0,getWidth(),dp(64),paint);paint.setColor(Color.WHITE);paint.setTextSize(dp(14));c.drawText("Tap centre of "+label,dp(8),dp(22),paint);c.drawText("Tap here to cancel",dp(8),dp(48),paint);}
        };
        recorder=picker;
        picker.setOnTouchListener((v,e)->{
            if(e.getActionMasked()==MotionEvent.ACTION_CANCEL){removeRecorder();showPanel();return true;}
            if(e.getActionMasked()!=MotionEvent.ACTION_UP)return true;
            float x=e.getRawX(),y=e.getRawY();removeRecorder();compact=true;showPanel();
            if(y<dp(70)||x<dp(25)||x>=size.x-dp(25)||y>=size.y-dp(25)||!FamilyAccess.advanced()||!inGame()||rot!=rotation()||!size.equals(dimensions()))return true;
            PointF q=new PointF(x,y);
            main.postDelayed(()->{
                if(token!=generation||!FamilyAccess.advanced()||!inGame()||rot!=rotation()||!size.equals(dimensions()))return;
                capture(b->{
                    if(token!=generation||!FamilyAccess.advanced()||!inGame()||b==null||overlapsPanel(q,dp(26)))return;
                    int[] sample=sampleAt(b,Math.round(x),Math.round(y),dp(24));
                    if(!ProductIcons.useful(sample)){halt("Choose a clearer product picture.");return;}
                    ArrayList<ProductIcons.Sample> library=iconLibrary(kind);
                    if(library.size()>=100){halt("Icon library full. Clear it in Setup before adding more.");return;}
                    library.add(new ProductIcons.Sample(label,sample));
                    try{org.json.JSONArray list=new org.json.JSONArray();for(ProductIcons.Sample item:library){org.json.JSONArray values=new org.json.JSONArray();for(int c:item.pixels)values.put(c);list.put(new org.json.JSONObject().put("name",item.name).put("sample",values));}
                        saved.edit().putString("icons-v1-"+kind.name(),list.toString()).apply();halt("Saved visual example: "+label);
                    }catch(Exception ex){halt("Could not save icon.");}
                });
            },500);return true;
        });
        try{wm.addView(picker,params(-1,-1,Gravity.TOP|Gravity.LEFT));}catch(RuntimeException ex){recorder=null;showPanel();}
    }
    private String readProductIcons(Bitmap picture,ArrayList<MissionRows.Line> lines,ScreenContext.Kind kind){
        ArrayList<ProductIcons.Sample> library=iconLibrary(kind);
        if(library.isEmpty())return "No taught product pictures for this panel.";
        ArrayList<String> findings=new ArrayList<>();
        java.util.regex.Pattern count=java.util.regex.Pattern.compile("^(\\d{1,9})\\s*/\\s*(\\d{1,9})$");
        for(MissionRows.Line line:lines){
            if(!line.valid(picture.getWidth(),picture.getHeight())||findings.size()>=8)continue;
            java.util.regex.Matcher m=count.matcher(line.text);if(!m.matches())continue;
            int available=Integer.parseInt(m.group(1)),required=Integer.parseInt(m.group(2));if(required<=0||available>=required)continue;
            int x=(line.left+line.right)/2;
            ArrayList<int[]> candidates=new ArrayList<>();
            for(int dx:new int[]{-6,0,6})for(int dy:new int[]{28,36,44,52,60,68,76}){
                PointF q=new PointF(x+dp(dx),line.top-dp(dy));
                if(overlapsPanel(q,dp(26)))continue;
                int[] sample=sampleAt(picture,Math.round(q.x),Math.round(q.y),dp(24));
                if(ProductIcons.useful(sample))candidates.add(sample);
            }
            String name=ProductIcons.identify(library,candidates);
            if(name!=null)findings.add("Possible "+name+": "+(required-available)+" missing ("+available+"/"+required+")");
        }
        return findings.isEmpty()?"No confident named shortage candidates.":android.text.TextUtils.join("\n",findings);
    }
    private void clearIcons(){
        if(!FamilyAccess.advanced()||running||capturing||readingText)return;
        stop();saved.edit().remove("icons-v1-HELICOPTER").remove("icons-v1-KITCHEN").apply();halt("Local icon examples cleared.");
    }
    private void recogniseWithoutSetup(){recogniseWithoutSetup(false);}
    private void recogniseWithoutSetup(boolean rewardsOnly){
        if(running||semanticRun||capturing||readingText||recorder!=null)return;
        if(Build.VERSION.SDK_INT<30||!inGame()){halt("Open the game on Android 11 or later.");return;}
        final boolean continuous=!rewardsOnly&&dutyLive()&&duty.route()==FarmDutySession.Route.VISUAL;
        if(continuous)stopWork();else stop();
        beginTrace();freeRewardMode=rewardsOnly;fallbackHarvestOnly=false;semanticRun=true;
        visualGestureBudget=rewardsOnly?null:new VisualGestureBudget();
        long watchStart=SystemClock.elapsedRealtime();
        semanticDeadline=continuous?duty.deadline():watchStart+FarmWatchPolicy.MAX_DURATION_MS;
        if(semanticDeadline<=watchStart){if(continuous)duty.tick(watchStart);halt(continuous?duty.reason():"Farm session time reached.");return;}
        watchPolicy=rewardsOnly?null:continuous?FarmWatchPolicy.continuous(watchStart,semanticDeadline):new FarmWatchPolicy(watchStart,semanticDeadline);
        semanticChanges=0;visualAttempts.clear();visualHarvested=0;visualBaseline=null;visualBaselineTarget=null;semanticReadRetries=0;semanticIdle=0;semanticVerifyRetry=0;semanticGoals.clear();semanticAttempted.clear();
        visualPanelMoved=false;
        safetyMessage=freeRewardMode?"Looking for earned free rewards…":"Looking for ready farm jobs…";updateStatus();
        final int token=generation;
        if(!continuous)main.postDelayed(()->{if(token==generation&&semanticRun)halt("Farm session time reached. Check the last report and game progress.");},180000);
        semanticScan(token,null);
    }
    // Never generate coordinate taps. A game-owned clickable node must have an exact
    // safe semantic label or a single exact OCR label inside it, and pass two screen reads.
    private static final class ReadyNode {
        final String label,key;final Rect bounds;
        ReadyNode(String label,Rect bounds){this.label=label;this.bounds=new Rect(bounds);key=label+"@"+bounds.flattenToString();}
    }
    private SemanticFramePolicy.Frame semanticFrame(){
        return SemanticFramePolicy.classify(semanticTextSafe,textFreeVisualOnly);
    }
    private ReadyNode readyNode(AccessibilityNodeInfo node){
        if(!SemanticFramePolicy.semanticAllowed(semanticFrame()))return null;
        if(!node.isVisibleToUser()||!node.isEnabled()||!node.isClickable()||node.isEditable()||node.getPackageName()==null||!GAME.contentEquals(node.getPackageName()))return null;
        boolean click=false;for(AccessibilityNodeInfo.AccessibilityAction a:node.getActionList())if(a.getId()==AccessibilityNodeInfo.ACTION_CLICK)click=true;
        if(!click)return null;
        String label=AutonomousJob.label(node.getText(),node.getContentDescription());
        Rect box=new Rect();node.getBoundsInScreen(box);Point d=dimensions();
        if(box.width()<dp(16)||box.height()<dp(16)||box.left<0||box.top<0||box.right>d.x||box.bottom>d.y||box.width()>d.x/3||box.height()>d.y/3)return null;
        if(panel!=null){int[] xy=new int[2];panel.getLocationOnScreen(xy);Rect overlay=new Rect(xy[0],xy[1],xy[0]+panel.getWidth(),xy[1]+panel.getHeight());if(Rect.intersects(box,overlay))return null;}
        String visual=AutonomousJob.ocrLabel(semanticLines,box.left,box.top,box.right,box.bottom,semanticWidth,semanticHeight);
        if(label==null){if(!AutonomousJob.norm(node.getText()).isEmpty()||!AutonomousJob.norm(node.getContentDescription()).isEmpty())return null;label=visual;}
        if(label==null||(visual!=null&&!label.equals(visual))||!AutonomousJob.allowed(label,lastScreen,label.equals(visual)))return null;
        return new ReadyNode(label,box);
    }
    private ArrayList<ReadyNode> readyNodes(){
        semanticTreeComplete=false;ArrayList<ReadyNode> out=new ArrayList<>();AccessibilityNodeInfo root=activeGameRoot();if(root==null)return out;
        java.util.ArrayDeque<AccessibilityNodeInfo> queue=new java.util.ArrayDeque<>();queue.add(root);int count=0;
        boolean incomplete=false;
        try{while(!queue.isEmpty()){
            if(count++>=250){incomplete=true;break;}
            AccessibilityNodeInfo n=queue.remove();
            try{if(n.isVisibleToUser()&&(AutonomousJob.danger(n.getText())||AutonomousJob.danger(n.getContentDescription()))){incomplete=true;break;}
                ReadyNode candidate=readyNode(n);if(candidate!=null)out.add(candidate);
                if(n.getChildCount()>40){incomplete=true;break;}
                for(int i=0;i<n.getChildCount();i++){AccessibilityNodeInfo child=n.getChild(i);if(child!=null)queue.add(child);}
            }finally{n.recycle();}
        }}finally{while(!queue.isEmpty())queue.remove().recycle();}
        if(incomplete)out.clear();semanticTreeComplete=!incomplete;return out;
    }
    private boolean semanticClick(ReadyNode target,int token){
        if(!semanticRun||generation!=token||!SemanticFramePolicy.semanticAllowed(semanticFrame())||!inGame()||dialogWarning()||SystemClock.elapsedRealtime()>=semanticDeadline||FamilyAccess.advanced())return false;
        AccessibilityNodeInfo root=activeGameRoot();if(root==null)return false;
        java.util.ArrayDeque<AccessibilityNodeInfo> queue=new java.util.ArrayDeque<>();queue.add(root);
        AccessibilityNodeInfo match=null;int count=0,matches=0;boolean incomplete=false;
        try{
            while(!queue.isEmpty()){
                if(count++>=250){incomplete=true;break;}
                AccessibilityNodeInfo n=queue.remove();
                try{if(n.isVisibleToUser()&&(AutonomousJob.danger(n.getText())||AutonomousJob.danger(n.getContentDescription()))){incomplete=true;break;}
                    ReadyNode candidate=readyNode(n);if(candidate!=null&&target.key.equals(candidate.key)){matches++;if(match==null)match=AccessibilityNodeInfo.obtain(n);}
                    if(n.getChildCount()>40){incomplete=true;break;}
                    for(int i=0;i<n.getChildCount();i++){AccessibilityNodeInfo child=n.getChild(i);if(child!=null)queue.add(child);}
                }finally{n.recycle();}
            }
            if(incomplete||matches!=1||match==null||!match.refresh()||!SemanticFramePolicy.semanticAllowed(semanticFrame())||!inGame()||dialogWarning())return false;
            ReadyNode current=readyNode(match);if(current==null||!target.key.equals(current.key))return false;
            if(dutyLive()&&(!confirmDutyScene()||!duty.actionStarted(SystemClock.elapsedRealtime())))return false;
            return match.performAction(AccessibilityNodeInfo.ACTION_CLICK);
        }finally{if(match!=null)match.recycle();while(!queue.isEmpty())queue.remove().recycle();}
    }
    private void semanticScan(int token,ReadyNode previous){
        if(!semanticRun||token!=generation)return;
        if(dutyLive()&&!inGame()){pauseDuty("Game is not in the foreground. Waiting for it to return unlocked.");return;}
        if(dutyLive()&&!duty.tick(SystemClock.elapsedRealtime())){halt(duty.reason());return;}
        if(!inGame()||dialogWarning()||SystemClock.elapsedRealtime()>=semanticDeadline||FamilyAccess.advanced()){halt("Auto farm stopped. Check your farm.");return;}
        readScreenText(rows->{
            if(token!=generation||!semanticRun)return;
            if(rows==null||lastScreen==null){
                TransientFarmRead.Result retry=TransientFarmRead.failure(++semanticReadRetries,readFailure,
                    SystemClock.elapsedRealtime(),semanticDeadline,inGame(),
                    dialogWarning()||FamilyAccess.advanced());
                if(retry.decision==TransientFarmRead.Decision.RETRY){
                    trace("Read "+semanticReadRetries+" failed: "+readFailure+
                        ". Retrying the same foreground image, no gesture.");
                    safetyMessage="Screen-read hiccup. Rechecking the game without tapping…";
                    updateStatus();
                    main.postDelayed(()->semanticScan(token,previous),retry.delayMs);
                    return;
                }
                halt("Read failed safely after "+semanticReadRetries+" read attempt(s): "+
                    (readFailure.isEmpty()?retry.reason:readFailure)+". No further actions.");return;
            }
            semanticReadRetries=0;
            trace("Screen: "+lastScreen.kind+"; "+(screenBlockReason.isEmpty()?(textFreeVisualOnly?"Visual-only guard passed":"OCR guard passed"):screenBlockReason));
            if(!SemanticFramePolicy.visualAllowed(semanticFrame())||dialogWarning()){
                String report=FirstLook.describe(lastScreen,rows,iconReport,rewardReport)+(nextReport.isEmpty()?"":"\n"+nextReport);
                halt((screenBlockReason.isEmpty()?"Game warning detected":screenBlockReason)+"\n"+lastReadReport+"\n"+semanticChanges+" changed controls; stopped on an unverified screen. "+report+(freeResourceReport.isEmpty()?"":"\n"+freeResourceReport));return;
            }
            if(dutyLive()&&!confirmDutyScene()){if(dutyLive())halt("The farm capture is not fresh enough to continue assistance.");return;}
            if(lastScreen.kind==ScreenContext.Kind.MISSION){semanticGoals.clear();semanticGoals.addAll(rows);}
            ArrayList<ReadyNode> candidates=readyNodes();
            if(textFreeVisualOnly){
                // Image-only confidence never authorizes a menu, reward,
                // planting, feeding or machine click. It permits only the
                // separately confirmed harvest matcher further below.
                candidates.clear();
                trace("Text-free image gate: semantic actions suppressed; visual crop checks only");
            }
            if(!semanticTreeComplete){halt(lastReadReport+"\nGame controls could not be safely inspected. No further actions.");return;}
            if(previous!=null){
                boolean remains=false;
                for(ReadyNode n:candidates)if(previous.label.equals(n.label)&&Rect.intersects(previous.bounds,n.bounds))remains=true;
                SemanticFramePolicy.Outcome outcome=SemanticFramePolicy.outcome(semanticFrame(),remains);
                if(outcome==SemanticFramePolicy.Outcome.UNVERIFIED){
                    trace("Previous labelled action unverified: readable game text was lost; no success counted");
                    halt("Readable game text was lost after the previous action. Its result is unverified; no success counted and no further action sent.");return;
                }
                if(outcome==SemanticFramePolicy.Outcome.STILL_PRESENT){
                    if(semanticVerifyRetry++==0){safetyMessage="Waiting for the game to update…";updateStatus();main.postDelayed(()->semanticScan(token,previous),2200);return;}
                    halt("Ready control did not change. No repeat action sent.");return;
                }
                semanticChanges++;semanticVerifyRetry=0;
                if(dutyLive())duty.actionSettled(SystemClock.elapsedRealtime());
                if(watchPolicy!=null)watchPolicy.activity(SystemClock.elapsedRealtime());
            }
            if(semanticChanges>=20){halt("Auto farm finished: "+semanticChanges+" controls changed. Check progress in game.");return;}
            ReadyNode target=null;
            final String previousLabel=previous==null?null:previous.label;
            candidates.sort(java.util.Comparator.comparingInt(n->freeRewardMode?FreeResources.priority(n.label):AutonomousJob.priority(n.label,previousLabel,semanticGoals)));
            for(ReadyNode n:candidates){
                if(semanticAttempted.contains(n.key)||(freeRewardMode&&!FreeResources.inRewardMode(n.label)))continue;
                if(fallbackHarvestOnly){
                    AutonomousJob.Kind kind=AutonomousJob.kind(n.label);
                    if(kind!=AutonomousJob.Kind.HARVEST&&kind!=AutonomousJob.Kind.COLLECT)continue;
                }
                int same=0;for(ReadyNode other:candidates)if(n.key.equals(other.key)||Rect.intersects(n.bounds,other.bounds))same++;
                if(same==1){target=n;break;}
            }
            if(target==null||AutonomousJob.kind(target.label)==AutonomousJob.Kind.OPEN){
                if(!freeRewardMode&&lastScreen.kind==ScreenContext.Kind.UNKNOWN&&farmObjects!=null&&farmObjects.farm()){
                    FarmObjects.Match wheat=FarmObjects.nextHarvest(farmObjects,visualAttempts,semanticGoals,m->visualTargetClear(farmObjects,m));
                    if(wheat!=null&&visualAttempts.size()<5&&visualGestureBudget!=null&&!visualGestureBudget.exhausted()){
                        if(visualBaseline!=null&&FarmObjects.stableAnchors(visualBaseline,farmObjects,visualBaselineTarget)<2){halt("Farm moved between visual jobs. Stopped.");return;}
                        trace("Selected "+wheat.name+"; RGB mean error "+(wheat.error/192.0));tryVisualHarvest(token,farmObjects,wheat);return;
                    }
                    if(wheat==null&&visualAttempts.size()<5&&!visualPanelMoved
                            &&visualGestureBudget!=null&&!visualGestureBudget.exhausted()){
                        FarmObjects.Match covered=FarmObjects.nextHarvest(farmObjects,visualAttempts,semanticGoals,m->visualTargetInFarm(farmObjects,m));
                        if(covered!=null&&moveControlsForTarget(token,farmObjects,covered))return;
                    }
                }
            }
            if(target==null){
                if(!freeRewardMode&&(visualAttempts.size()>=5||
                        visualGestureBudget!=null&&visualGestureBudget.exhausted())){
                    halt("Five physical farming gestures used (crop taps and tool drags both count). Check actual inventory before a new session.");return;
                }
                if(FarmEntryPolicy.mayTrySavedFarm(freeRewardMode,fallbackHarvestOnly,semanticChanges,
                        visualAttempts.size(),candidates.isEmpty(),lastScreen.kind==ScreenContext.Kind.UNKNOWN)
                        &&!dutyLive()&&FamilyAccess.openQuickHelp(this)){
                    trace("No visible job; checking the reusable saved layout within this session");
                    startFamilyHelp(null,true);return;
                }
                String watchEnd="";
                if(!freeRewardMode&&watchPolicy!=null){
                    FarmWatchPolicy.Decision next=watchPolicy.empty(SystemClock.elapsedRealtime());
                    if(next.reason==FarmWatchPolicy.Reason.WAIT){
                        semanticIdle++;
                        safetyMessage=dutyLive()?"No verified ready job. Checking again in "+Math.max(1,next.delayMs/1000)+"s. STOP ends assistance."
                            :"Watching for ready jobs ("+next.idleScans+" empty reads, "+Math.max(1,next.remainingMs/1000)+"s left). STOP ends the session.";
                        if(dutyLive())duty.waiting(SystemClock.elapsedRealtime(),safetyMessage);
                        if(next.idleScans==1||next.idleScans%4==0)trace("No eligible ready job; empty read "+next.idleScans+"; "+next.remainingMs/1000+"s left");
                        updateStatus();
                        main.postDelayed(()->semanticScan(token,null),next.delayMs);
                        return;
                    }
                    if(dutyLive()&&next.reason==FarmWatchPolicy.Reason.TIME_LIMIT){duty.tick(SystemClock.elapsedRealtime());halt(duty.reason());return;}
                    watchEnd="\nForeground watch ended: "+next.reason+" after "+next.idleScans+" empty reads.";
                }else if(semanticIdle++<2){
                    safetyMessage="Checking for earned free rewards again…";
                    updateStatus();
                    main.postDelayed(()->semanticScan(token,null),5000);
                    return;
                }
                String report=semanticChanges>0?"Auto farm finished: "+semanticChanges+" controls changed. Check progress in game.":"No verified ready game controls found. No actions sent.";
                String selection=freeRewardMode?"Free reward mode requires a verified clickable reward.":FarmObjects.selectionReport(farmObjects,visualAttempts,m->visualTargetClear(farmObjects,m));
                halt(selection+"\n"+lastReadReport+"\n"+report+watchEnd+(nextReport.isEmpty()?"":"\n"+nextReport)+(freeResourceReport.isEmpty()?"":"\n"+freeResourceReport));return;
            }
            semanticIdle=0;
            final ReadyNode selected=target;
            final ScreenContext.Kind selectedScreen=lastScreen.kind;
            final SemanticFramePolicy.Frame selectedFrame=semanticFrame();
            safetyMessage="Checking "+selected.label+"…";updateStatus();
            // Independently read the screen again immediately before activation.
            main.postDelayed(()->{
                if(token!=generation||!semanticRun)return;
                readScreenText(fresh->{
                    if(token!=generation||!semanticRun)return;
                    if(fresh==null||lastScreen==null||lastScreen.kind!=selectedScreen||SystemClock.elapsedRealtime()>=semanticDeadline||!freshActionFrame()||dialogWarning()){halt("Screen changed or capture expired before action. Stopped.");return;}
                    if(!SemanticFramePolicy.activationAllowed(selectedFrame,semanticFrame())){
                        trace("Labelled click cancelled: selected "+selectedFrame+", fresh "+semanticFrame());
                        halt("The fresh screen no longer verifies this labelled control. No click sent.");return;
                    }
                    ArrayList<ReadyNode> confirmed=readyNodes();
                    int matching=0;
                    for(ReadyNode n:confirmed)if(selected.key.equals(n.key)||Rect.intersects(n.bounds,selected.bounds))matching++;
                    if(!semanticTreeComplete||matching!=1||confirmed.stream().noneMatch(n->selected.key.equals(n.key))){halt("Control changed or became ambiguous. Stopped.");return;}
                    trace("Semantic click requested: "+selected.label);semanticAttempted.add(selected.key);sessionGestureAttempted=true;
                    if(!semanticClick(selected,token)){halt("Ready control changed or could not be activated. Stopped.");return;}
                    safetyMessage="Checking farm after action…";updateStatus();
                    main.postDelayed(()->semanticScan(token,selected),1800);
                });
            },700);
        });
    }
    private int[] gameNodeStats(){
        int nodes=0,clickable=0;
        AccessibilityNodeInfo root=activeGameRoot();
        if(root==null)return new int[]{0,0};
        java.util.ArrayDeque<AccessibilityNodeInfo> queue=new java.util.ArrayDeque<>();queue.add(root);
        try{
            while(!queue.isEmpty()&&nodes<250){
                AccessibilityNodeInfo n=queue.remove();
                try{
                    nodes++;
                    if(n.isVisibleToUser()&&n.isEnabled()&&n.isClickable())clickable++;
                    for(int i=0;i<Math.min(40,n.getChildCount())&&queue.size()<250;i++){
                        AccessibilityNodeInfo child=n.getChild(i);if(child!=null)queue.add(child);
                    }
                }finally{n.recycle();}
            }
        }finally{while(!queue.isEmpty())queue.remove().recycle();}
        return new int[]{nodes,clickable};
    }
    // Bounded visual harvest pass. Require multiple scene references
    // on two independent clear captures, no warnings, stable target, and no overlay overlap.
    private boolean visualTargetInFarm(FarmObjects.Result scene,FarmObjects.Match m){
        if(scene==null||m==null)return false;
        Point d=dimensions();
        if(semanticWidth!=d.x||semanticHeight!=d.y)return false;
        float x=m.cx()*d.x/(float)scene.width,y=m.cy()*d.y/(float)scene.height;
        return FarmOverlay.insideFarm(x,y,d.x,d.y);
    }
    private boolean visualTargetClear(FarmObjects.Result scene,FarmObjects.Match m){
        if(!visualTargetInFarm(scene,m))return false;
        Point d=dimensions();
        return !overlapsPanel(new PointF(m.cx()*d.x/(float)scene.width,m.cy()*d.y/(float)scene.height),dp(36));
    }
    private boolean moveControlsForTarget(int token,FarmObjects.Result scene,FarmObjects.Match target){
        if(token!=generation||!semanticRun||visualPanelMoved||panel==null||panelAdvanced||!visualTargetInFarm(scene,target))return false;
        Point d=dimensions();
        float x=target.cx()*d.x/(float)scene.width,y=target.cy()*d.y/(float)scene.height;
        int radius=dp(36);
        if(!overlapsPanel(new PointF(x,y),radius)||!FarmOverlay.canMoveToOppositeSide(x,y,d.x,d.y,panel.getWidth(),panel.getHeight(),bottom,radius))return false;
        WindowManager.LayoutParams layout=(WindowManager.LayoutParams)panel.getLayoutParams();
        int previous=layout.gravity;
        layout.gravity=Gravity.CENTER_VERTICAL|(bottom?Gravity.RIGHT:Gravity.LEFT);
        try{wm.updateViewLayout(panel,layout);}catch(RuntimeException e){layout.gravity=previous;return false;}
        bottom=!bottom;visualPanelMoved=true;
        trace("Moved helper controls away from "+target.name+"; taking a fresh screen read");
        safetyMessage="Moving controls clear of the crop. Reading again…";updateStatus();
        // No tap is carried across a layout change. Selection and pre-tap checks start again.
        main.postDelayed(()->semanticScan(token,null),500);
        return true;
    }
    private void tryVisualHarvest(int token,FarmObjects.Result first,FarmObjects.Match initial){
        if(initial==null||initial.error>192*6){halt(lastReadReport+"\nHarvest target not confirmed at strict threshold.");return;}
        if(FarmObjects.stableAnchors(first,first,initial)<2){halt(lastReadReport+"\nTwo distinct stable farm anchors are required.");return;}
        safetyMessage="Checking "+initial.name+" "+(visualAttempts.size()+1)+"/5…";updateStatus();
        main.postDelayed(()->readScreenText(rows->{
            if(token!=generation||!semanticRun)return;
            if(rows==null||!rows.isEmpty()||!semanticTextSafe||lastScreen==null||lastScreen.kind!=ScreenContext.Kind.UNKNOWN||farmObjects==null||!farmObjects.farm()||dialogWarning()||SystemClock.elapsedRealtime()>=semanticDeadline){halt("Visual harvest stopped: scene not confirmed.");return;}
            FarmObjects.Match wheat=farmObjects.nearby(initial.name,initial.cx(),initial.cy(),3,192*6);
            if(!initial.same(wheat)||!FarmObjects.harvestReady(farmObjects,wheat)){halt("Visual harvest stopped: target moved or uncertain.");return;}
            int anchors=FarmObjects.stableAnchors(first,farmObjects,initial);
            Point d=dimensions();
            if(anchors<2||semanticWidth!=d.x||semanticHeight!=d.y){halt("Visual harvest stopped: farm anchors or screen size changed.");return;}
            float x=wheat.cx()*d.x/(float)farmObjects.width,y=wheat.cy()*d.y/(float)farmObjects.height;
            PointF point=new PointF(x,y);
            if(!inGame()||dialogWarning()||FamilyAccess.advanced()||!freshActionFrame()||SystemClock.elapsedRealtime()>=semanticDeadline||overlapsPanel(point,dp(36))||x<d.x*.12f||x>d.x*.88f||y<d.y*.22f||y>d.y*.86f){halt("Visual harvest target not clear, or its latest capture expired.");return;}
            final FarmObjects.Result tapFrame=farmObjects;
            final ReadFrame evidenceBefore=lastReadFrame;
            int ordinal=visualAttempts.size()+1;
            if(visualGestureBudget==null||!visualGestureBudget.reserveSelection(ordinal)){
                halt("Five-gesture limit reached before the next crop tap. No gesture sent.");return;
            }
            trace("Visual target rechecked; "+anchors+" stable landmarks; capture age "+screenReadCycle.frameAgeMillis(SystemClock.elapsedRealtime())+" ms; selected gesture "+visualGestureBudget.used()+"/5 for "+wheat.name);
            visualAttempts.add(wheat);
            if(visualBaseline==null){visualBaseline=first;visualBaselineTarget=initial;}
            Path path=new Path();path.moveTo(x,y);
            GestureDescription gesture=new GestureDescription.Builder().addStroke(new GestureDescription.StrokeDescription(path,0,55)).build();
            boolean sent=dispatchGuardedGesture(gesture,new GestureResultCallback(){
                @Override public void onCompleted(GestureDescription g){
                    if(token!=generation)return;
                    trace("Android completed gesture; game outcome not yet known");
                    final VisualHarvestSequence<ReadFrame> verification=new VisualHarvestSequence<>(SystemClock.elapsedRealtime());
                    main.postDelayed(()->readScreenText(after->{
                        if(token!=generation||!semanticRun)return;
                        verifyVisualOutcome(token,tapFrame,wheat,evidenceBefore,after,verification,false);
                    }),1800);
                }
                @Override public void onCancelled(GestureDescription g){if(token==generation)halt("Visual harvest cancelled.");}
            },main);
            if(!sent)halt("Visual harvest could not be sent.");
        },first,initial,false),800);
    }
    private void recordEvidencePair(ReadFrame before,ReadFrame after,EvidenceBundle.Target target,String action,String outcome){
        if(before==null||after==null||after.requestedAt<=before.requestedAt)return;
        recordEvidence(before,after,target,action,outcome);
    }
    private void recordEvidence(ReadFrame before,ReadFrame after,EvidenceBundle.Target target,String action,String outcome){
        if(before==null||evidenceSession.isEmpty())return;
        final long evidenceGeneration=FarmEvidenceStore.generation();
        final String capturedSession=evidenceSession;
        final int frameCount=after==null?1:2;
        final java.util.Map<String,Object> reportFields=new java.util.HashMap<>(getSharedPreferences("farm-diagnostics",MODE_PRIVATE).getAll());
        reportFields.put("evidenceSession",capturedSession);reportFields.put("evidenceFrames",frameCount);
        reportFields.remove("evidenceError");
        final String report=DiagnosticReport.format(installedVersion(),Build.VERSION.SDK_INT,reportFields);
        final EvidenceBundle.Details details;
        try{
            android.content.pm.PackageInfo info=getPackageManager().getPackageInfo(getPackageName(),0);
            details=new EvidenceBundle.Details(info.versionName,info.versionCode,System.currentTimeMillis(),action,outcome,target,after==null);
        }catch(Exception failure){return;}
        visionWorker.execute(()->{
            try{FarmEvidenceStore.save(this,details,evidenceFrame(before),after==null?null:evidenceFrame(after),report,evidenceGeneration,capturedSession);}
            catch(Exception failure){FarmEvidenceStore.noteFailure(this,evidenceGeneration,"Last farm capture could not be saved: "+failure.getClass().getSimpleName());}
        });
    }
    private EvidenceBundle.Frame evidenceFrame(ReadFrame frame) throws java.io.IOException {
        Bitmap bitmap=Bitmap.createBitmap(frame.pixels,frame.width,frame.height,Bitmap.Config.ARGB_8888);
        try{
            java.io.ByteArrayOutputStream bytes=new java.io.ByteArrayOutputStream();
            if(!bitmap.compress(Bitmap.CompressFormat.PNG,100,bytes))throw new java.io.IOException("Capture encoding failed");
            return new EvidenceBundle.Frame(bytes.toByteArray(),frame.requestedAtEpoch,frame.requestedAt,frame.screenWidth,frame.screenHeight,frame.rotation);
        }finally{bitmap.recycle();}
    }
    private void recordHarvestPair(FarmObjects.Result before,FarmObjects.Result after,FarmObjects.Match target,FarmObjects.HarvestOutcome outcome){
        int[] pixels=FarmObjects.harvestPair(before,after,target);
        if(pixels==null)return;
        Bitmap image=Bitmap.createBitmap(pixels,target.w*2,target.h,Bitmap.Config.ARGB_8888);
        try{
            java.io.ByteArrayOutputStream bytes=new java.io.ByteArrayOutputStream();
            if(!image.compress(Bitmap.CompressFormat.PNG,100,bytes))return;
            getSharedPreferences("farm-diagnostics",MODE_PRIVATE).edit()
                .putString("plotPair",android.util.Base64.encodeToString(bytes.toByteArray(),android.util.Base64.NO_WRAP))
                .putString("plotName",target.name).putBoolean("plotChanged",outcome.changed)
                .putString("plotOutcome",outcome.message).putString("plotVersion",installedVersion())
                .putLong("plotAt",System.currentTimeMillis()).apply();
        }finally{image.recycle();}
    }
    private void requestConfirmedToolDrag(int token,FarmObjects.Result before,
            FarmObjects.Match target,ReadFrame evidenceBefore,HarvestToolLocator.Candidate candidate){
        if(token!=generation||!semanticRun||candidate==null||lastReadFrame==null
            ||farmObjects==null||lastScreen==null||lastScreen.kind!=ScreenContext.Kind.UNKNOWN
            ||!semanticTextSafe||!inGame()||dialogWarning()||FamilyAccess.advanced()
            ||SystemClock.elapsedRealtime()>=semanticDeadline||!freshActionFrame()
            ||FarmObjects.stableAnchors(before,farmObjects,target)<2){
            halt("The apparent harvest tool was not safe to use. No second gesture sent.");return;
        }
        FarmObjects.Match ripe=farmObjects.nearby(target.name,target.cx(),target.cy(),3,192*6);
        if(!target.same(ripe)||!FarmObjects.harvestReady(farmObjects,ripe)){
            halt("The original ripe crop changed before selecting the harvest tool. No second gesture.");return;
        }
        final Point d=dimensions();
        float sx=candidate.cx()*d.x/(float)farmObjects.width;
        float sy=candidate.cy()*d.y/(float)farmObjects.height;
        float ex=ripe.cx()*d.x/(float)farmObjects.width;
        float ey=ripe.cy()*d.y/(float)farmObjects.height;
        PointF from=new PointF(sx,sy),to=new PointF(ex,ey);
        if(!FarmOverlay.insideFarm(sx,sy,d.x,d.y)||!FarmOverlay.insideFarm(ex,ey,d.x,d.y)
            ||overlapsPanel(from,dp(36))||overlapsPanel(to,dp(36))
            ||Math.hypot(sx-ex,sy-ey)<dp(18)||Math.hypot(sx-ex,sy-ey)>dp(310)){
            halt("Possible sickle location overlaps farm controls or is ambiguous. No second gesture.");return;
        }
        trace("Single stable new tool-like icon after crop selection; attempting one verified drag from ("+
            Math.round(sx)+","+Math.round(sy)+") to ripe wheat ("+Math.round(ex)+","+Math.round(ey)+").");
        // No repeated drags and no unverified multi-crop swipes. A rejected,
        // cancelled or timed-out Android gesture stops the current session.
        if(visualGestureBudget==null||
                !visualGestureBudget.reserveToolDrag(visualAttempts.size())){
            halt("Physical gesture budget exhausted, or this wheat already had a tool drag. No extra gesture.");return;
        }
        trace("Reserved guarded tool-drag gesture "+visualGestureBudget.used()+"/5");
        Path path=new Path();path.moveTo(sx,sy);path.lineTo(ex,ey);
        GestureDescription gesture=new GestureDescription.Builder()
            .addStroke(new GestureDescription.StrokeDescription(path,0,480)).build();
        boolean accepted=dispatchGuardedGesture(gesture,new GestureResultCallback(){
            @Override public void onCompleted(GestureDescription g){
                if(token!=generation||!semanticRun)return;
                trace("Android completed the candidate tool drag; its farming result is not yet known.");
                final VisualHarvestSequence<ReadFrame> verification=new VisualHarvestSequence<>(SystemClock.elapsedRealtime());
                main.postDelayed(()->readScreenText(after->{
                    if(token!=generation||!semanticRun)return;
                    verifyVisualOutcome(token,before,target,evidenceBefore,after,verification,true);
                }),1800);
            }
            @Override public void onCancelled(GestureDescription g){
                if(token==generation)halt("Android cancelled the tool drag. No retry.");
            }
        },main,true);
        if(!accepted)halt("Android refused the tool drag. No repeat action sent.");
    }

    private void verifyVisualOutcome(int token,FarmObjects.Result before,FarmObjects.Match target,
            ReadFrame evidenceBefore,ArrayList<MissionGoal> rows,VisualHarvestSequence<ReadFrame> gate,
            boolean toolDragTried){
        if(token!=generation||!semanticRun||gate==null)return;
        if(rows==null||farmObjects==null||lastScreen==null||lastReadFrame==null){
            String reason=readFailure.isEmpty()?"no comparable crop image was available":readFailure;
            trace("Post-gesture read failed: "+reason);
            halt("Farm action was attempted, but its result could not be read: "+reason+". No repeat tap.");return;
        }
        if(!inGame()||FamilyAccess.advanced()||!rows.isEmpty()||!semanticTextSafe
                ||lastScreen.kind!=ScreenContext.Kind.UNKNOWN||dialogWarning()
                ||SystemClock.elapsedRealtime()>=semanticDeadline){
            halt("An action was sent, but the farm view is no longer confirmed. No repeat.");return;
        }
        FarmObjects.HarvestOutcome outcome=FarmObjects.harvestOutcome(before,farmObjects,target);
        final ReadFrame latest=lastReadFrame;
        final VisualHarvestSequence.Decision decision=gate.observe(
            outcome,latest.requestedAt,SystemClock.elapsedRealtime(),latest);
        trace("Harvest observation "+gate.reads()+"/3 for "+target.name+": "+outcome.name()+
            " → "+decision+". "+gate.reason());
        if(decision==VisualHarvestSequence.Decision.READ_AGAIN){
            safetyMessage="Confirming "+target.name+" across independent game images ("+
                gate.reads()+"/3)…";updateStatus();
            main.postDelayed(()->{
                if(token!=generation||!semanticRun)return;
                readScreenText(after->verifyVisualOutcome(token,before,target,evidenceBefore,
                    after,gate,toolDragTried));
            },1700);
            return;
        }
        if(decision==VisualHarvestSequence.Decision.STILL_RIPE){
            HarvestToolLocator.Candidate tool=null;
            final VisualHarvestSequence.FramePair<ReadFrame> toolFrames=gate.toolFrames();
            final ReadFrame previousAfter=toolFrames==null?null:toolFrames.previous;
            if(!toolDragTried&&target.name.equals("wheat")&&evidenceBefore!=null
                &&previousAfter!=null&&toolFrames.latest==latest
                &&evidenceBefore.width==previousAfter.width
                &&previousAfter.width==latest.width&&evidenceBefore.height==previousAfter.height
                &&previousAfter.height==latest.height&&FarmObjects.stableAnchors(before,farmObjects,target)>=2
                &&FarmObjects.harvestReady(farmObjects,
                    farmObjects.nearby(target.name,target.cx(),target.cy(),3,192*6))){
                tool=HarvestToolLocator.locate(evidenceBefore.pixels,previousAfter.pixels,latest.pixels,
                    latest.width,latest.height,target.x,target.y,target.w,target.h);
            }
            if(tool!=null){
                trace("Ripe crop remained after two screenshots: "+tool.report()+
                    " Rechecking all guards before one drag.");
                requestConfirmedToolDrag(token,before,target,evidenceBefore,tool);
                return;
            }
            if(FarmObjects.stableAnchors(before,farmObjects,target)>=2){
                recordHarvestPair(before,farmObjects,target,outcome);
                recordEvidencePair(evidenceBefore,latest,
                    new EvidenceBundle.Target(target.name,target.x,target.y,target.w,target.h),
                    "Harvest "+target.name,"STILL_RIPE: "+gate.reason());
            }
            halt("Wheat remained ripe after two separate captures. No unique safe sickle was identified; "+
                "no further gesture sent. Export farm evidence.");return;
        }
        if(decision==VisualHarvestSequence.Decision.UNCERTAIN){
            if(evidenceBefore!=null&&FarmObjects.stableAnchors(before,farmObjects,target)>=2){
                recordEvidencePair(evidenceBefore,latest,
                    new EvidenceBundle.Target(target.name,target.x,target.y,target.w,target.h),
                    "Harvest "+target.name,"UNCONFIRMED: "+outcome.name()+". "+gate.reason());
            }
            halt("Farm action not confirmed after "+gate.reads()+" screenshot(s): "+
                gate.reason()+". No repeat gesture sent.");return;
        }
        // Only two matching, locally verified post-action states authorize
        // the next crop. This still does NOT prove an inventory gain.
        recordHarvestPair(before,farmObjects,target,outcome);
        recordEvidencePair(evidenceBefore,latest,
            new EvidenceBundle.Target(target.name,target.x,target.y,target.w,target.h),
            "Harvest "+target.name,"TWO_FRAME_CONFIRMED: "+outcome.name()+". "+
                gate.reason()+(toolDragTried?" after one guarded tool drag":" after initial tap"));
        visualBaseline=farmObjects;visualBaselineTarget=target;
        visualHarvested++;semanticIdle=0;
        if(dutyLive())duty.actionSettled(SystemClock.elapsedRealtime());
        if(watchPolicy!=null)watchPolicy.activity(SystemClock.elapsedRealtime());
        if(visualAttempts.size()>=5||visualGestureBudget==null||visualGestureBudget.exhausted()){
            halt("Farm pass complete: "+visualHarvested+" confirmed local visual changes after "+
                (visualGestureBudget==null?"unknown":visualGestureBudget.used())+
                "/5 physical gestures. Check actual game inventory.");return;
        }
        safetyMessage=visualHarvested+" locally confirmed crop changes. Looking for next job…";
        updateStatus();
        main.postDelayed(()->semanticScan(token,null),1000);
    }
    private void previewFarmTargets(){
        if(visualPreview!=null){clearVisualPreview();safetyMessage="Target preview cleared";updateStatus();return;}
        if(running||semanticRun||readingText||capturing||recorder!=null)return;
        stop();final int token=generation;
        safetyMessage="Looking for visible crop targets (no taps)…";updateStatus();
        readScreenText(rows->{
            if(token!=generation||!inGame())return;
            if(rows==null||lastScreen==null){halt("Preview failed: "+readFailure);return;}
            final FarmObjects.Result scene=farmObjects;
            final Point size=dimensions();
            if(scene==null||semanticWidth!=size.x||semanticHeight!=size.y){halt((screenBlockReason.isEmpty()?"No confirmed farm image":screenBlockReason)+"\n"+lastReadReport);return;}
            final java.util.List<FarmObjects.Match> candidates=FarmObjects.previewTargets(scene);
            if(candidates.isEmpty()){halt("No strict crop candidates.\n"+lastReadReport);return;}
            final FarmObjects.Match next=semanticTextSafe&&!dialogWarning()?FarmObjects.nextHarvest(scene,java.util.Collections.emptyList(),java.util.Collections.emptyList(),m->visualTargetClear(scene,m)):null;
            final String report="Preview only: "+candidates.size()+" candidates; "+(next==null?"no eligible next job":"green = "+next.name+" candidate")+".\n"+FarmObjects.selectionReport(scene,java.util.Collections.emptyList(),m->visualTargetClear(scene,m))+(screenBlockReason.isEmpty()?"":"\n"+screenBlockReason);
            View markers=new View(this){
                final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
                @Override protected void onDraw(Canvas canvas){
                    super.onDraw(canvas);
                    float sx=getWidth()/(float)scene.width,sy=getHeight()/(float)scene.height;
                    for(FarmObjects.Match match:candidates){
                        paint.setColor(match==next?Color.GREEN:Color.YELLOW);
                        paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(dp(2));
                        canvas.drawRect(match.x*sx,match.y*sy,(match.x+match.w)*sx,(match.y+match.h)*sy,paint);
                        paint.setStyle(Paint.Style.FILL);paint.setTextSize(dp(11));paint.setShadowLayer(dp(2),1,1,Color.BLACK);
                        canvas.drawText(match.name,match.x*sx,Math.max(dp(12),match.y*sy-dp(3)),paint);paint.clearShadowLayer();
                    }
                }
            };
            WindowManager.LayoutParams lp=params(-1,-1,Gravity.TOP|Gravity.LEFT);lp.flags|=WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE;
            try{wm.addView(markers,lp);visualPreview=markers;safetyMessage=report;diagnostic(report);updateStatus();}
            catch(RuntimeException e){halt("Could not display target preview.");return;}
            main.postDelayed(()->{if(token==generation&&visualPreview==markers){clearVisualPreview();updateStatus();}},10000);
        });
    }
    private void observeGame(){
        // Read only. The child can browse the seed, cow or machine screens;
        // the helper never clicks or purchases while this observation is running.
        if(running||semanticRun||capturing||readingText||recorder!=null)return;
        if(Build.VERSION.SDK_INT<30||!inGame()){
            halt("Open Family Farm Seaside on Android 11+ before observing.");return;
        }
        stop();
        long started=SystemClock.elapsedRealtime();
        surveySession=new ScreenSurveyPolicy(started,ScreenSurveyPolicy.MAX_DURATION_MS);
        running=true;runName="Observe only";beginTrace();
        trace("Read-only survey; navigate to seed, animal or machine screens manually; no helper taps");
        final int token=generation;
        safetyMessage="Observing the game without tapping or spending";updateStatus();
        main.postDelayed(()->{
            if(token==generation&&surveySession!=null)
                halt("Read-only survey reached its time limit after "+surveySession.samples()+" successful screens. No game taps were sent.");
        },ScreenSurveyPolicy.MAX_DURATION_MS);
        observeNextScreen(token);
    }

    private void observeNextScreen(int token){
        if(token!=generation||surveySession==null)return;
        if(!inGame()){
            halt("Read-only survey stopped because the game lost focus. No helper taps were sent.");return;
        }
        readScreenText(rows->{
            if(token!=generation||surveySession==null)return;
            ScreenSurveyPolicy.Decision step;
            if(rows==null||lastReadFrame==null){
                trace("Survey read failed: "+(readFailure.isEmpty()?"frame unavailable":readFailure));
                step=surveySession.failedRead(SystemClock.elapsedRealtime());
            }else{
                step=surveySession.frame(lastReadFrame.requestedAt,SystemClock.elapsedRealtime());
                trace("Survey frame "+surveySession.samples()+"/4; view="+
                    (lastScreen==null?"unknown":lastScreen.kind)+
                    "; image="+lastReadFrame.width+"x"+lastReadFrame.height+
                    "; "+(screenBlockReason.isEmpty()?"no visible warnings":"read-only warning: "+screenBlockReason));
            }
            if(step.reason==ScreenSurveyPolicy.Reason.MORE){
                safetyMessage="Read-only observation: "+step.samples+"/4 screenshots captured. No helper taps.";
                updateStatus();
                main.postDelayed(()->observeNextScreen(token),step.delayMs);
                return;
            }
            if(step.reason==ScreenSurveyPolicy.Reason.COMPLETE)
                halt("Read-only observation complete: "+step.samples+" game screenshots; zero helper taps. Export farm evidence from the helper app.");
            else
                halt("Read-only observation stopped ("+step.reason+") after "+step.samples+" successful screens. No helper taps.");
        });
    }

    private void inspectScreen(){
        if(recorder!=null)return;
        if(running||semanticRun||capturing||readingText){stop();}
        if(Build.VERSION.SDK_INT<30||!inGame()){halt("Open the game on Android 11 or later.");return;}
        stop();safetyMessage="Reading the current screen…";updateStatus();
        readScreenText(rows->{
            if(rows==null||lastScreen==null){halt("Read failed: "+readFailure);return;}
            String report=(screenBlockReason.isEmpty()?FarmObjects.selectionReport(farmObjects,java.util.Collections.emptyList(),m->visualTargetClear(farmObjects,m)):screenBlockReason)+"\n"+lastReadReport+"\n"+lastScreen.summary()+(iconReport.isEmpty()?"":"\n"+iconReport)+(rewardReport.isEmpty()?"":"\n"+rewardReport+" — review in game.")+(nextReport.isEmpty()?"":"\n"+nextReport)+(freeResourceReport.isEmpty()?"":"\n"+freeResourceReport);halt(report);
        });
    }
    private void readMissions(){
        if(!FamilyAccess.advanced()||running||capturing||readingText||recorder!=null)return;
        stop();ArrayList<MissionGoal> found=new ArrayList<>();
        java.util.HashSet<String> seen=new java.util.HashSet<>();
        AccessibilityNodeInfo root=activeGameRoot();
        if(root==null||dialogWarning()){if(root!=null)root.recycle();FamilyAccess.replaceDetected(found);halt("Open a clear mission screen first.");return;}
        java.util.ArrayDeque<AccessibilityNodeInfo> queue=new java.util.ArrayDeque<>();queue.add(root);int count=0;
        try{while(!queue.isEmpty()&&count++<200&&found.size()<20){
            AccessibilityNodeInfo node=queue.remove();
            try{
                if(node.isVisibleToUser()){
                    for(CharSequence label:new CharSequence[]{node.getText(),node.getContentDescription()}){
                        MissionGoal g=label==null?null:MissionGoal.parse(label.toString());
                        if(g!=null&&seen.add(g.key()))found.add(g);
                    }
                }
                for(int j=0;j<Math.min(30,node.getChildCount())&&queue.size()<200;j++){AccessibilityNodeInfo child=node.getChild(j);if(child!=null)queue.add(child);}
            }finally{node.recycle();}
        }}finally{while(!queue.isEmpty())queue.remove().recycle();}
        safetyMessage="Reading mission text on screen…";updateStatus();
        readScreenText(rows->{
            if(!FamilyAccess.advanced())return;
            if(lastScreen!=null&&!lastScreen.mayReadMission()){FamilyAccess.replaceDetected(new ArrayList<>());halt(lastScreen.summary());return;}
            if(rows!=null)for(MissionGoal g:rows)if(g.remaining()>0&&seen.add(g.key())&&found.size()<20)found.add(g);
            FamilyAccess.replaceDetected(found);
            safetyMessage=found.isEmpty()?"No readable mission requirement. Use manual mission help.":found.size()+" possible missions found. Review in Grown-up settings.";
            diagnostic(safetyMessage);updateStatus();Toast.makeText(this,safetyMessage,Toast.LENGTH_LONG).show();
        });
    }
    private void switchToVisualFarm(String why){
        // Normal Farm all may recover from stale saved coordinates. Never
        // reinterpret a separately approved mission or coin job this way.
        if(FamilyAccess.coinJob()||FamilyAccess.mission()!=null||!inGame()||dialogWarning()){
            halt("Saved routine not available; the current game or approved task prevents fallback.");return;
        }
        diagnostic("Normal Farm all: "+why+". Switching to safe on-screen recognition only.");
        if(semanticRun){
            // A failed quick-layout check belongs to the current Farm all press.
            // Keep its deadline, idle count, trace and captured evidence intact.
            FamilyAccess.lock();fallbackHarvestOnly=true;
            long remaining=semanticDeadline-SystemClock.elapsedRealtime();
            if(remaining<=0||watchPolicy==null||!watchPolicy.active()){
                halt("Farm session time reached while checking the saved layout. No new session started.");return;
            }
            trace("Saved layout unavailable; continuing the same visual watch: "+why);
            safetyMessage="Saved layout no longer matches. Continuing on-screen checks…";updateStatus();
            final int token=generation;
            main.postDelayed(()->semanticScan(token,null),Math.min(1000L,remaining));
            return;
        }
        startSimpleFarm(); // Locks advanced tools and retains all no-training action guards.
        if(semanticRun){
            fallbackHarvestOnly=true;
            trace("Using no-training harvest and collection only: "+why);
        }
    }

    private void startSimpleFarm(){
        if(running||semanticRun||capturing||readingText||recorder!=null)return;
        requestFarmStart();
    }
    private void startFamilyHelp(){
        if(running||semanticRun||capturing||readingText||recorder!=null)return;
        if(FamilyAccess.helpReady()&&(FamilyAccess.coinJob()||FamilyAccess.mission()!=null)){startFamilyHelp(null,true);return;}
        requestFarmStart();
    }
    private void startFamilyHelp(MissionGoal live,boolean allowNavigation){
        if(running||capturing||readingText||recorder!=null)return;
        if(!FamilyAccess.helpReady()){halt("Open Settings once to enable Auto farm.");return;}
        final boolean fromVisualWatch=semanticRun;
        final long originalDeadline=fromVisualWatch?semanticDeadline:0L;
        int approved=FamilyAccess.profile();
        if(approved<0||approved>=profiles.length){halt("Choose your farm in Settings.");return;}
        if(profile!=approved){if(!fromVisualWatch)stop();saveRoutines();profile=approved;for(ArrayList<PointF> a:actionPoints)a.clear();selectedAction=0;points=actionPoints.get(0);page=0;editing=false;loadRoutines();loadVisuals();loadSwipe();loadAutoAnchors();}
        if(!inGame()||Build.VERSION.SDK_INT<30||dialogWarning()){
            halt("Open the unlocked Family Farm Seaside game on Android 11+ and close any warning dialog.");return;
        }
        final boolean coinJob=FamilyAccess.coinJob();final MissionGoal approvedGoal=FamilyAccess.mission();
        if(live!=null&&(approvedGoal==null||!approvedGoal.sameGoal(live)||live.done<approvedGoal.done)){
            halt("Mission changed. Check Settings.");return;
        }
        final MissionGoal mission=live==null?approvedGoal:live;final boolean returnApproved=FamilyAccess.missionNavigation();
        final boolean restricted=mission!=null||coinJob;
        FarmEntryPolicy.Route entry=FarmEntryPolicy.choose(restricted,true,geometryMatches(),autoAnchors.size()==2,true,true);
        if(entry==FarmEntryPolicy.Route.VISUAL_ONLY){
            switchToVisualFarm("Saved positions or farm landmarks no longer match the display");return;
        }
        if(entry==FarmEntryPolicy.Route.STOP){
            halt("Approved mission or coin job needs its original saved farm layout; no alternate actions were sent.");return;
        }
        ArrayList<PointF> seq=new ArrayList<>();ArrayList<int[]> samples=new ArrayList<>();ArrayList<Integer> actions=new ArrayList<>();
        int mask=FamilyAccess.production();
        ArrayList<Integer> enabled=new ArrayList<>();if(mission!=null){enabled.add(mission.action);}else{enabled.add(0);enabled.add(2);if((mask&1)!=0)enabled.add(1);if((mask&2)!=0)enabled.add(3);if((mask&4)!=0)enabled.add(11);}
        if(mission!=null&&!mission.itemKey().equals(trainedItem(mission.action))){halt("Label the learned routine in Settings for "+mission.item+".");return;}
        for(int a:enabled)for(PointF q:actionPoints.get(a)){
            int[] sample=learned.get(visualKey(a,q));if(!usefulSample(sample)||overlapsPanel(q,dp(26)))continue;
            boolean near=false;for(PointF anchor:autoAnchors)if(Math.hypot(anchor.x-q.x,anchor.y-q.y)<dp(65))near=true;
            for(int i=0;i<seq.size();i++)if(actions.get(i)==a&&Math.hypot(seq.get(i).x-q.x,seq.get(i).y-q.y)<dp(12))near=true;
            if(!near){seq.add(new PointF(q.x,q.y));samples.add(sample.clone());actions.add(a);}
        }
        if(seq.isEmpty()){
            if(FarmEntryPolicy.choose(restricted,true,true,true,false,true)==FarmEntryPolicy.Route.VISUAL_ONLY){
                switchToVisualFarm("No usable learned farm targets at this zoom");return;
            }
            halt("The approved mission or coin job has no matching learned targets. No alternate actions sent.");return;
        }
        if(!fromVisualWatch)stop();final int preview=generation;
        safetyMessage=mission==null?"Checking your farm jobs…":"Checking trained "+MissionGoal.verb(mission.action).toLowerCase(java.util.Locale.ROOT)+" spots for "+mission.item+"…";updateStatus();
        capture(b->{
            if(preview!=generation||!inGame()||!geometryMatches())return;
            if(fromVisualWatch&&SystemClock.elapsedRealtime()>=originalDeadline){halt("Farm session time reached while checking saved jobs.");return;}
            if(dialogWarning()){halt("Farm view changed. Open your saved farm.");return;}
            if(!autoSceneMatches(b)){
                if(b!=null&&mission!=null&&returnApproved&&allowNavigation){navigateToFarm(mission);return;}
                if(FarmEntryPolicy.choose(restricted,b!=null&&!dialogWarning(),true,true,true,false)==FarmEntryPolicy.Route.VISUAL_ONLY){
                    switchToVisualFarm("Saved landmark scene has changed; using on-screen farm recognition");return;
                }
                halt("Saved farm view did not match. No approved mission/coin or unsafe fallback was attempted.");return;
            }
            ArrayList<Boolean> ready=new ArrayList<>();for(int i=0;i<seq.size();i++)ready.add(visualMatch(samples.get(i),visualSample(b,seq.get(i))));
            java.util.List<Integer> order=new ArrayList<>();
            if(mission==null&&!coinJob){for(int i=0;i<seq.size();i++)order.add(i);}
            else order=FarmQueue.select(actions,ready,50);
            boolean hasReady=false;for(int i:order)if(ready.get(i))hasReady=true;
            if(!hasReady&&(mission!=null||coinJob)){halt("Nothing ready in the learned spots yet.");return;}
            if(!FamilyAccess.consumeHelp()){halt("Start Auto farm again.");return;}
            stop();smart=true;autoPass=true;familyRun=true;autoHits=autoSkips=cycleHits=autoChanged=autoUnconfirmed=0;attemptedAuto.clear();
            runPoints.clear();runVisuals.clear();autoActions.clear();for(int i:order){runPoints.add(seq.get(i));runVisuals.add(samples.get(i));autoActions.add(actions.get(i));}
            runningCoin=coinJob;runningMission=mission;missionReturn=returnApproved;if(mission!=null&&!coinJob)lastMission=mission;missionTapLimit=mission==null?50:mission.tapLimit();runName=coinJob?"Coin preparation":mission==null?"Auto farm":"Mission help";running=true;editing=false;index=0;completed=0;rounds=2;autoDeadline=SystemClock.elapsedRealtime()+120000;
            if(mission==null&&!coinJob&&!beginTrainedSession(120000,50,originalDeadline))return;
            int token=++generation;updateStatus();main.postDelayed(()->step(token),1200);
        });
    }
    private void navigateToFarm(MissionGoal expected){
        if(!FamilyAccess.helpReady()||!FamilyAccess.missionNavigation()||actionPoints.get(14).size()!=1){halt("Open the trained farm view first.");return;}
        PointF target=actionPoints.get(14).get(0);
        int[] template=learned.get(visualKey(14,target));
        if(!usefulSample(template)||overlapsPanel(target,dp(26))){halt("Teach the mission close button in Settings.");return;}
        final int token=generation;
        safetyMessage="Checking mission before opening farm…";updateStatus();
        main.postDelayed(()->{
            if(token!=generation||!FamilyAccess.helpReady()||!inGame()||dialogWarning())return;
            readScreenText(rows->{
                if(token!=generation||!FamilyAccess.helpReady())return;
                MissionGoal actual=MissionGoal.matchingProgress(expected,rows);
                if(actual==null){halt("Mission text does not match approval. No navigation.");return;}
                if(actual.remaining()==0){FamilyAccess.consumeHelp();halt("Mission already reads complete. Check your reward.");return;}
                main.postDelayed(()->{
                    if(token!=generation||!FamilyAccess.helpReady()||!inGame()||dialogWarning())return;
                    capture(b->{
                        if(token!=generation||!FamilyAccess.helpReady()||!inGame()||!geometryMatches()||dialogWarning()||b==null||overlapsPanel(target,dp(26))||!visualMatch(template,visualSample(b,target))){halt("Mission close button not confirmed.");return;}
                        Path path=new Path();path.moveTo(target.x,target.y);
                        GestureDescription gesture=new GestureDescription.Builder().addStroke(new GestureDescription.StrokeDescription(path,0,55)).build();
                        boolean sent=dispatchGuardedGesture(gesture,new GestureResultCallback(){
                            @Override public void onCompleted(GestureDescription g){
                                if(token!=generation)return;
                                main.postDelayed(()->{if(token==generation&&FamilyAccess.helpReady())startFamilyHelp(actual,false);},1800);
                            }
                            @Override public void onCancelled(GestureDescription g){if(token==generation)halt("Mission navigation cancelled.");}
                        },main);
                        if(!sent)halt("Could not open farm.");
                    });
                },500);
            });
        },500);
    }
    private void showPanel(){
        if(panel!=null||!inGame())return;
        panelAdvanced=FamilyAccess.advanced();
        if(!panelAdvanced){showFamilyPanel();return;}
        panel=new LinearLayout(this);panel.setOrientation(LinearLayout.VERTICAL);panel.setPadding(dp(5),dp(4),dp(5),dp(4));panel.setBackgroundColor(Color.rgb(25,65,49));
        status=new TextView(this);status.setTextColor(Color.WHITE);status.setTextSize(12);status.setMaxWidth(dp(310));status.setMaxLines(3);panel.addView(status);
        panel.addView(btn("Farm all",this::startSimpleFarm));
        panel.addView(btn("Observe (no taps)",this::observeGame));
        if(!compact){
        ScrollView scroll=new ScrollView(this);LinearLayout setup=new LinearLayout(this);setup.setOrientation(LinearLayout.VERTICAL);scroll.addView(setup);
        for(int first=page*5;first<Math.min(page*5+5,actionNames.length);first+=3){
            LinearLayout shortcuts=new LinearLayout(this);
            for(int i=first;i<Math.min(first+3,Math.min(page*5+5,actionNames.length));i++){
                final int action=i;actionButtons[i]=btn(actionName(i),()->chooseAction(action));
                actionButtons[i].setTextSize(12);shortcuts.addView(actionButtons[i]);
            }
            setup.addView(shortcuts);
        }
        LinearLayout nav=new LinearLayout(this);
        profileButton=btn(profiles[profile],this::switchProfile);nav.addView(profileButton);
        pageButton=btn("More actions",()->{if(!running&&!capturing){stop();page=(page+1)%((actionNames.length+4)/5);hidePanel();showPanel();}});nav.addView(pageButton);setup.addView(nav);
        LinearLayout row=new LinearLayout(this);
        row.addView(btn("+ Farm spot",()->{if(!running&&points.size()<50)record();}));row.addView(btn("Undo",()->{if(!running&&!capturing&&!points.isEmpty()&&geometryMatches()){pendingName="";learned.remove(visualKey(points.get(points.size()-1)));points.remove(points.size()-1);saveVisuals();saveRoutines();updateStatus();}}));row.addView(btn("Clear spots",()->{if(running||capturing||recordedRotation!=-1&&!geometryMatches())return;stop();for(PointF p:points)learned.remove(visualKey(p));points.clear();saveVisuals();saveRoutines();updateStatus();}));setup.addView(row);
        LinearLayout batchRow=new LinearLayout(this);batchRow.addView(btn("Record many",this::recordBatch));batchRow.addView(btn("Ready run",this::readyRun));batchRow.addView(btn("Ready farm",this::readyFarm));setup.addView(batchRow);
        LinearLayout row2=new LinearLayout(this);
        row2.addView(btn("Edit / Run",()->{if(!running&&!capturing){pendingName="";editing=!editing;updateStatus();}}));row2.addView(btn("Speed",()->{if(!running){pendingName="";delayIndex=(delayIndex+1)%intervals.length;delay=intervals[delayIndex];updateStatus();}}));row2.addView(btn("Repeat",()->{if(!running){pendingName="";repeatIndex=(repeatIndex+1)%repeats.length;repeat=repeats[repeatIndex];updateStatus();}}));setup.addView(row2);
        LinearLayout vision=new LinearLayout(this);vision.addView(btn("Learn view",this::learnView));smartButton=btn("Smart off",()->{if(!running&&!capturing){stop();smart=!smart;safetyMessage=smart?"Smart checks require learned spots":"Manual replay: check your screen";updateStatus();}});vision.addView(smartButton);setup.addView(vision);
        LinearLayout scanRow=new LinearLayout(this);scanRow.addView(btn("Scan preview",this::scanFarm));scanRow.addView(btn("Review hits",this::reviewScan));setup.addView(scanRow);
        LinearLayout swipeRow=new LinearLayout(this);swipeRow.addView(btn("Record swipe",this::recordSwipe));swipeRow.addView(btn("Swipe",this::runSwipe));setup.addView(swipeRow);
        LinearLayout resetRow=new LinearLayout(this);resetRow.addView(btn("Reset layout",this::resetLayout));resetRow.addView(btn("Disable helper",()->{stop();disableSelf();}));setup.addView(resetRow);
        LinearLayout autoRow=new LinearLayout(this);autoRow.addView(btn("Train Auto",this::trainAuto));autoRoundsButton=btn("Auto: 2 min",()->{if(!running&&!capturing){stop();autoRounds=autoRounds==1?3:1;updateStatus();}});autoRow.addView(autoRoundsButton);setup.addView(autoRow);
        LinearLayout productionRow=new LinearLayout(this);productionButton=btn("Auto production: off",this::chooseProduction);productionRow.addView(productionButton);setup.addView(productionRow);
        LinearLayout missionRow=new LinearLayout(this);missionRow.addView(btn("Mission setup",()->{if(!running&&!capturing){stop();selectedAction=12;points=actionPoints.get(12);page=2;editing=true;smart=true;hidePanel();showPanel();}}));missionRow.addView(btn("Read missions",this::readMissions));setup.addView(missionRow);
        LinearLayout tagRow=new LinearLayout(this);tagRow.addView(btn("Label item",this::tagItem));tagRow.addView(btn("Check progress",this::checkMissionProgress));setup.addView(tagRow);
        LinearLayout screenRow=new LinearLayout(this);screenRow.addView(btn("Read screen",this::inspectScreen));setup.addView(screenRow);
        LinearLayout iconsRow=new LinearLayout(this);iconsRow.addView(btn("Teach icon",this::teachIcon));iconsRow.addView(btn("Clear icons",this::clearIcons));setup.addView(iconsRow);
        panel.addView(scroll,new LinearLayout.LayoutParams(-2,Math.min(dp(295),Math.max(dp(100),dimensions().y/2))));
        }
        LinearLayout row3=new LinearLayout(this);
        row3.addView(btn("Saved farm",this::startAll));row3.addView(btn("Run",this::start));row3.addView(btn("STOP",this::stopByUser));row3.addView(btn(compact?"Setup":"Compact",()->{if(!running&&!capturing){stop();compact=!compact;hidePanel();showPanel();}}));panel.addView(row3);
        if(compact){LinearLayout move=new LinearLayout(this);move.addView(btn("AUTO",this::startAuto));move.addView(btn("Ready run",this::readyRun));move.addView(btn("Ready farm",this::readyFarm));panel.addView(move);LinearLayout move2=new LinearLayout(this);move2.addView(btn("Learn",this::learnView));move2.addView(btn("Scan",this::scanFarm));move2.addView(btn("Review",this::reviewScan));move2.addView(btn(bottom?"Up":"Down",()->{if(!running&&!capturing){stop();bottom=!bottom;hidePanel();showPanel();}}));panel.addView(move2);}
        try{wm.addView(panel,params(-2,-2,(bottom?Gravity.BOTTOM:Gravity.TOP)|Gravity.CENTER_HORIZONTAL));}catch(RuntimeException e){panel=null;status=null;}
        updateStatus();
    }
    private void updateStatus(){
        if(dutyLive()||duty!=null&&(duty.state()==FarmDutySession.State.NEEDS_REVIEW||duty.state()==FarmDutySession.State.EXPIRED)
                &&!running&&!semanticRun&&!readingText&&!capturing&&surveySession==null){
            if(status!=null)status.setText(dutyStatus());return;
        }
        if(surveySession!=null){
            if(status!=null)status.setText("OBSERVE ONLY — no farming taps. "+surveySession.samples()+"/4 screenshots read.\nNavigate game screens yourself, then export farm evidence.");
            return;
        }
        if(!panelAdvanced){if(status!=null)status.setText(running&&familyRun?trainedSession!=null?safetyMessage+"\n"+trainedSession.attempts()+" attempts • "+trainedSession.changes()+" visible changes":"Helping: "+actionName(autoActions.get(Math.min(index,autoActions.size()-1)))+" • "+autoHits+" taps":!safetyMessage.isEmpty()?safetyMessage:FamilyAccess.helpReady()?(FamilyAccess.coinJob()?"Ready! Tap Coin job.":FamilyAccess.mission()!=null?"Ready! Tap Mission help.":"Ready! Tap Farm all."):"Tap Farm all to find ready jobs.");return;}
        if(productionButton!=null)productionButton.setText(productionMask==0?"Auto production: off":"Production: "+Integer.bitCount(productionMask)+"/3");
        if(autoRoundsButton!=null)autoRoundsButton.setText("Auto: "+(autoRounds==1?2:5)+" min");
        if(smartButton!=null){smartButton.setText(smart?"Smart on":"Smart off");smartButton.setEnabled(!running&&!capturing);}
        if(!running&&geometryMatches()&&!pendingName.isEmpty()&&SystemClock.elapsedRealtime()<=pendingUntil){if(status!=null)status.setText(pendingKey.equals("auto")?autoPreviewCount+" matching spots. Press AUTO again within 5s.":pendingKey.startsWith("ready")?readyPoints.size()+" matching spots. Press "+pendingName+" again to start.":("Check farm view, then press "+pendingName+" again to run. STOP cancels."));return;}
        if(profileButton!=null){profileButton.setText(profiles[profile]);profileButton.setEnabled(!running);}
        if(pageButton!=null)pageButton.setText("Actions "+(page+1)+"/"+((actionNames.length+4)/5));
        if(status!=null)status.setText(profiles[profile]+" · "+(running?runName:actionName(selectedAction))+" • "+(running?"RUNNING "+completed+"/"+rounds:editing?"EDIT MODE":points.isEmpty()?"Set up farm spots":"Ready to run")+"\n"+points.size()+" saved spots • "+delay+" ms • "+repeat+" rounds");
        if(running&&autoPass&&status!=null)status.setText("AUTO "+(completed+1)+"/"+rounds+" • "+autoHits+" taps • "+autoChanged+" changed • "+autoSkips+" skipped\nSTOP ends session");
        if(running&&trainedSession!=null&&status!=null)status.setText(safetyMessage+"\n"+trainedSession.attempts()+" attempts • "+trainedSession.changes()+" visible changes • "+Math.max(0,(autoDeadline-SystemClock.elapsedRealtime())/1000)+"s left");
        if(!running&&!safetyMessage.isEmpty()&&status!=null)status.setText(safetyMessage);
        if(recordedRotation!=-1&&!geometryMatches()&&status!=null)status.setText("Saved layout preserved. Return to its original screen orientation/size, or Reset layout twice.");
        if(actionPoints.size()==actionNames.length)for(int i=0;i<actionNames.length;i++){if(actionButtons[i]!=null){
            actionButtons[i].setText(actionName(i)+(editing||actionPoints.get(i).isEmpty()?"\nSet up":"\nRun"));
            actionButtons[i].setEnabled(!running);
        }}
    }
    private void clearScan(){scanHits.clear();if(scanMarkers!=null){try{wm.removeView(scanMarkers);}catch(RuntimeException ignored){}scanMarkers=null;}}
    private void hidePanel(){restoreReadPanel();clearScan();if(panel!=null){try{wm.removeView(panel);}catch(RuntimeException ignored){}panel=null;status=null;profileButton=null;pageButton=null;smartButton=null;autoRoundsButton=null;productionButton=null;java.util.Arrays.fill(actionButtons,null);}}
    private void removeRecorder(){if(recorder!=null){try{wm.removeView(recorder);}catch(RuntimeException ignored){}recorder=null;}}
    private void recordBatch(){
        if(running||capturing||!inGame()||dialogWarning())return;
        if(recordedRotation!=-1&&!geometryMatches()){halt("Return to the saved layout first");return;}
        if(points.size()>=50){halt("This routine already has 50 spots");return;}
        stop();hidePanel();
        final Point before=dimensions();final int rot=rotation(),action=selectedAction,activeProfile=profile;
        final ArrayList<PointF> added=new ArrayList<>();
        View picker=new View(this){
            private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
            @Override protected void onDraw(Canvas c){
                paint.setStyle(Paint.Style.FILL);paint.setColor(Color.rgb(25,65,49));c.drawRect(0,0,getWidth(),dp(90),paint);
                paint.setColor(Color.WHITE);paint.setTextSize(dp(14));c.drawText("Tap ready farm spots: "+added.size()+" selected",dp(8),dp(22),paint);
                c.drawText("SAVE + LEARN",dp(8),dp(63),paint);c.drawText("CANCEL",getWidth()/2f+dp(8),dp(63),paint);
                paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(dp(3));paint.setColor(Color.GREEN);
                for(PointF p:added)c.drawCircle(p.x,p.y,dp(15),paint);
            }
        };
        recorder=picker;
        picker.setOnTouchListener((v,e)->{
            if(!FamilyAccess.advanced()){stop();removeRecorder();showPanel();return true;}
            if(e.getActionMasked()==MotionEvent.ACTION_CANCEL){removeRecorder();showPanel();return true;}
            if(e.getActionMasked()!=MotionEvent.ACTION_UP)return true;
            float x=e.getRawX(),y=e.getRawY();
            if(y<dp(90)){
                if(y<dp(35))return true;
                removeRecorder();
                if(x>=before.x/2f||added.isEmpty()||activeProfile!=profile||action!=selectedAction||rotation()!=rot||!dimensions().equals(before)||!inGame()||dialogWarning()){showPanel();return true;}
                recordedRotation=rot;recordedWidth=before.x;recordedHeight=before.y;
                for(PointF p:added){points.add(p);learned.remove(visualKey(p));}
                saveRoutines();saveVisuals();smart=true;editing=false;compact=true;
                // Capture only after the recording overlay is gone. Never tap during setup.
                final int token=generation;
                main.postDelayed(()->{
                    if(token!=generation||recorder!=null||!inGame()||!geometryMatches()||selectedAction!=action||profile!=activeProfile){if(recorder==null)showPanel();return;}
                    capture(b->{
                        if(token!=generation||recorder!=null||!inGame()||!geometryMatches()||profile!=activeProfile||selectedAction!=action){if(recorder==null)showPanel();return;}
                        int n=0;
                        if(b!=null&&!dialogWarning())for(PointF p:added){int[] sample=overlapsPanel(p,dp(24))?null:visualSample(b,p);if(usefulSample(sample)){learned.put(visualKey(p),sample);n++;}}
                        saveVisuals();safetyMessage="Saved "+added.size()+" spots; learned "+n+". Review before running.";
                        diagnostic(safetyMessage);showPanel();updateStatus();
                    });
                },350);
                return true;
            }
            if(x<dp(24)||x>=before.x-dp(24)||y<dp(100)||y>=before.y-dp(24))return true;
            PointF nearest=null;for(PointF p:added)if(Math.hypot(p.x-x,p.y-y)<dp(18)){nearest=p;break;}
            if(nearest!=null)added.remove(nearest);
            else if(points.size()+added.size()<50){boolean duplicate=false;for(PointF p:points)if(Math.hypot(p.x-x,p.y-y)<dp(12)){duplicate=true;break;}if(!duplicate)added.add(new PointF(x,y));}
            v.invalidate();return true;
        });
        try{wm.addView(picker,params(-1,-1,Gravity.TOP|Gravity.LEFT));}catch(RuntimeException e){recorder=null;showPanel();}
    }
    private ArrayList<PointF> readyPoints=new ArrayList<>();
    private ArrayList<int[]> readyTemplates=new ArrayList<>();
    private long readyUntil=0;
    private int readyAction=-1,readyProfile=-1;
    private void loadAutoAnchors(){
        autoAnchors.clear();autoAnchorSamples.clear();
        try{
            org.json.JSONArray rows=new org.json.JSONArray(saved.getString(prefKey("autoAnchors"),"[]"));
            if(rows.length()!=2)return;
            for(int i=0;i<2;i++){
                org.json.JSONArray a=rows.getJSONArray(i);float x=(float)a.getDouble(0),y=(float)a.getDouble(1);
                if(!Float.isFinite(x)||!Float.isFinite(y)||x<0||y<0||x>=recordedWidth||y>=recordedHeight||a.length()!=66)throw new IllegalArgumentException();
                int[] v=new int[64];for(int k=0;k<64;k++)v[k]=a.getInt(k+2);
                if(!usefulSample(v))throw new IllegalArgumentException();
                autoAnchors.add(new PointF(x,y));autoAnchorSamples.add(v);
            }
            if(Math.hypot(autoAnchors.get(0).x-autoAnchors.get(1).x,autoAnchors.get(0).y-autoAnchors.get(1).y)<=dp(85))throw new IllegalArgumentException();
        }catch(Exception e){autoAnchors.clear();autoAnchorSamples.clear();}
    }
    private void saveAutoAnchors(){
        try{org.json.JSONArray rows=new org.json.JSONArray();
            for(int i=0;i<2;i++){PointF p=autoAnchors.get(i);org.json.JSONArray a=new org.json.JSONArray().put(p.x).put(p.y);for(int c:autoAnchorSamples.get(i))a.put(c);rows.put(a);}
            saved.edit().putString(prefKey("autoAnchors"),rows.toString()).apply();
        }catch(Exception ignored){}
    }
    private boolean autoSceneMatches(Bitmap b){
        if(b==null||autoAnchors.size()!=2||autoAnchorSamples.size()!=2)return false;
        for(int i=0;i<2;i++){PointF p=autoAnchors.get(i);if(overlapsPanel(p,dp(26))||!visualMatch(autoAnchorSamples.get(i),visualSample(b,p)))return false;}return true;
    }
    private void trainAuto(){
        if(running||capturing||readingText||semanticRun||recorder!=null)return;
        if(Build.VERSION.SDK_INT<30||!geometryMatches()||!inGame()||dialogWarning()){halt("Record farm spots in a clear view first (Android 11+)");return;}
        stop();hidePanel();
        final ArrayList<PointF> chosen=new ArrayList<>();
        final Point d=dimensions();final int activeProfile=profile,rot=rotation(),token=generation;
        View picker=new View(this){
            final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
            @Override protected void onDraw(Canvas c){
                paint.setStyle(Paint.Style.FILL);paint.setColor(Color.rgb(25,65,49));c.drawRect(0,0,getWidth(),dp(90),paint);
                paint.setColor(Color.WHITE);paint.setTextSize(dp(14));c.drawText("Choose two fixed background landmarks",dp(8),dp(22),paint);c.drawText("No crops, buttons or moving objects",dp(8),dp(42),paint);
                c.drawText("SAVE "+chosen.size()+"/2",dp(8),dp(71),paint);c.drawText("CANCEL",getWidth()/2f+dp(8),dp(71),paint);
                paint.setColor(Color.GREEN);paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(dp(3));for(PointF p:chosen)c.drawCircle(p.x,p.y,dp(26),paint);
            }
        };
        recorder=picker;picker.setOnTouchListener((v,e)->{
            if(!FamilyAccess.advanced()){stop();removeRecorder();showPanel();return true;}
            if(e.getActionMasked()==MotionEvent.ACTION_CANCEL){removeRecorder();showPanel();return true;}
            if(e.getActionMasked()!=MotionEvent.ACTION_UP)return true;
            float x=e.getRawX(),y=e.getRawY();
            if(y<dp(90)){
                if(y<dp(46))return true;
                removeRecorder();compact=true;showPanel();
                if(x>=d.x/2f||chosen.size()!=2||activeProfile!=profile||rotation()!=rot||!geometryMatches()||!inGame()){safetyMessage="Auto training cancelled";updateStatus();return true;}
                main.postDelayed(()->{
                    if(token!=generation||recorder!=null||!inGame()||!geometryMatches()||profile!=activeProfile||dialogWarning())return;
                    capture(b->{
                        if(token!=generation||!inGame()||!geometryMatches()||profile!=activeProfile)return;
                        ArrayList<int[]> samples=new ArrayList<>();
                        for(PointF p:chosen){int[] a=b==null||overlapsPanel(p,dp(26))?null:visualSample(b,p);if(!usefulSample(a)){halt("Choose two textured landmarks outside the helper panel");return;}samples.add(a);}
                        autoAnchors.clear();autoAnchors.addAll(chosen);autoAnchorSamples.clear();autoAnchorSamples.addAll(samples);saveAutoAnchors();smart=true;safetyMessage="Auto landmarks saved";updateStatus();
                    });
                },500);return true;
            }
            if(x<dp(30)||x>d.x-dp(30)||y<dp(100)||y>d.y-dp(30))return true;
            for(int i=0;i<chosen.size();i++)if(Math.hypot(chosen.get(i).x-x,chosen.get(i).y-y)<dp(28)){chosen.remove(i);v.invalidate();return true;}
            if(chosen.size()<2&&(chosen.isEmpty()||Math.hypot(chosen.get(0).x-x,chosen.get(0).y-y)>dp(85))){chosen.add(new PointF(x,y));v.invalidate();}
            return true;
        });
        try{wm.addView(picker,params(-1,-1,Gravity.TOP|Gravity.LEFT));}catch(RuntimeException e){recorder=null;showPanel();}
    }
    private void chooseProduction(){
        if(running||capturing)return;
        // Cycle through explicitly selected combinations; off is the default after switching farms.
        stop();productionMask=(productionMask+1)&7;
        StringBuilder names=new StringBuilder();
        if((productionMask&1)!=0)names.append("Plant ");
        if((productionMask&2)!=0)names.append("Feed ");
        if((productionMask&4)!=0)names.append("Restock ");
        safetyMessage=productionMask==0?"Production off: Harvest + Collect only":"Auto also includes "+names+". Use only trained, already stocked actions.";
        updateStatus();
    }
    private int[] selectedAutoActions(){
        ArrayList<Integer> ids=new ArrayList<>();ids.add(0);ids.add(2);
        if((productionMask&1)!=0)ids.add(1);
        if((productionMask&2)!=0)ids.add(3);
        if((productionMask&4)!=0)ids.add(11);
        int[] result=new int[ids.size()];for(int i=0;i<result.length;i++)result[i]=ids.get(i);return result;
    }
    private boolean productionAction(int action){return action==1||action==3||action==11;}
    private void startAuto(){
        if(running||capturing||readingText||semanticRun||recorder!=null)return;
        if(!inGame()||!geometryMatches()||dialogWarning()){halt("Open your saved farm view first");return;}
        if(Build.VERSION.SDK_INT<30||autoAnchors.size()!=2){halt("Use Setup > Train Auto first");return;}
        ArrayList<PointF> seq=new ArrayList<>();ArrayList<int[]> samples=new ArrayList<>();ArrayList<Integer> actions=new ArrayList<>();
        for(int a:selectedAutoActions())for(PointF p:actionPoints.get(a)){
            int[] sample=learned.get(visualKey(a,p));if(!usefulSample(sample))continue;
            boolean near=false;for(PointF anchor:autoAnchors)if(Math.hypot(anchor.x-p.x,anchor.y-p.y)<dp(65))near=true;
            for(int i=0;i<seq.size();i++)if(actions.get(i)==a&&Math.hypot(seq.get(i).x-p.x,seq.get(i).y-p.y)<dp(12))near=true;
            if(!near&&seq.size()<TrainedFarmSession.MAX_JOBS){seq.add(new PointF(p.x,p.y));samples.add(sample.clone());actions.add(a);}
        }
        if(seq.isEmpty()){halt("Learn enabled action targets away from the landmarks");return;}
        long now=SystemClock.elapsedRealtime();
        if(!"auto".equals(pendingKey)||pendingName.isEmpty()||now>pendingUntil){
            stop();final int preview=generation,activeProfile=profile;
            safetyMessage="Checking farm and trained targets…";updateStatus();
            capture(b->{
                if(preview!=generation||activeProfile!=profile||!inGame()||!geometryMatches())return;
                if(dialogWarning()||!autoSceneMatches(b)){halt("Auto precheck failed: review landmarks and panel");return;}
                int matches=0;for(int i=0;i<seq.size();i++){PointF p=seq.get(i);if(!overlapsPanel(p,dp(26))&&visualMatch(samples.get(i),visualSample(b,p)))matches++;}
                autoPreviewCount=matches;pendingKey="auto";pendingName="AUTO";pendingUntil=SystemClock.elapsedRealtime()+5000;updateStatus();
            });return;
        }
        stop();smart=true;autoPass=true;autoHits=autoSkips=cycleHits=autoChanged=autoUnconfirmed=0;attemptedAuto.clear();
        runPoints.clear();runPoints.addAll(seq);runVisuals.clear();runVisuals.addAll(samples);autoActions.clear();autoActions.addAll(actions);
        runName="AUTO";running=true;editing=false;index=0;completed=0;rounds=autoRounds;autoDeadline=SystemClock.elapsedRealtime()+300000;
        if(!beginTrainedSession(autoRounds==1?120000:300000,75,0L))return;
        int token=++generation;updateStatus();main.postDelayed(()->step(token),1200);
    }
    private boolean beginTrainedSession(long duration,int attempts,long originalDeadline){
        ArrayList<TrainedFarmSession.Job> jobs=new ArrayList<>();
        for(int i=0;i<runPoints.size();i++){PointF p=runPoints.get(i);jobs.add(new TrainedFarmSession.Job(i,autoActions.get(i),p.x,p.y));}
        boolean continuous=dutyLive()&&duty.route()==FarmDutySession.Route.TRAINED;
        long now=SystemClock.elapsedRealtime();autoDeadline=continuous?duty.deadline():FarmEntryPolicy.trainedDeadline(now,duration,originalDeadline);
        if(autoDeadline<=now){halt("Farm session time reached before saved jobs could start.");return false;}
        trainedSession=continuous?TrainedFarmSession.recurring(jobs,now,autoDeadline,attempts,5000,dp(12))
            :new TrainedFarmSession(jobs,now,autoDeadline,attempts,5000,dp(12));
        if(continuous)watchPolicy=FarmWatchPolicy.continuous(now,autoDeadline);
        semanticReadRetries=0;
        final TrainedFarmSession session=trainedSession;
        if(!continuous)main.postDelayed(()->{if(running&&trainedSession==session)finishTrainedRun("Session time reached");},autoDeadline-now);
        beginTrace();trace("Trained queue: "+jobs.size()+" jobs; "+attempts+" attempt ceiling; "+(autoDeadline-now)/1000+" seconds");
        safetyMessage="Checking all trained job types…";
        return true;
    }
    private boolean trainedContext(int token){
        if(!running||token!=generation||!autoPass||trainedSession==null)return false;
        if(dutyLive()&&!duty.tick(SystemClock.elapsedRealtime())){halt(duty.reason());return false;}
        if(dutyLive()&&!inGame()){pauseDuty("Game is not in the foreground. Waiting for it to return unlocked.");return false;}
        if(SystemClock.elapsedRealtime()>=autoDeadline){finishTrainedRun("Session time reached");return false;}
        if(!familyRun&&!FamilyAccess.advanced()){finishTrainedRun("Settings locked");return false;}
        if(!inGame()||!geometryMatches()||dialogWarning()){finishTrainedRun("Farm view changed");return false;}
        if(dutyLive()&&!duty.scope().equals(currentDutyScope())){finishTrainedRun("Approved saved jobs or remembered permission changed. Review settings");return false;}
        return true;
    }
    private boolean trainedScreen(ArrayList<MissionGoal> rows){
        return rows!=null&&rows.isEmpty()&&lastScreen!=null&&lastScreen.kind==ScreenContext.Kind.UNKNOWN
            &&semanticTextSafe&&lastReadFrame!=null&&lastTrainedRead!=null&&lastTrainedRead.anchorsMatch
            &&lastTrainedRead.samples.length==runPoints.size();
    }
    private boolean[] trainedReady(boolean includeCovered){
        boolean[] ready=new boolean[runPoints.size()];
        for(int i=0;i<ready.length;i++)ready[i]=(includeCovered||!overlapsPanel(runPoints.get(i),dp(26)))&&visualMatch(runVisuals.get(i),lastTrainedRead.samples[i]);
        return ready;
    }
    private void finishTrainedRun(String reason){
        if(trainedSession==null){halt(reason);return;}
        halt(reason+": "+trainedSession.attempts()+" attempts, "+trainedSession.changes()+" visible changes, "+trainedSession.unconfirmed()+" unconfirmed. Check progress in game.");
    }
    private void finishTrainedRun(TrainedFarmSession.Reason reason){
        String message;
        switch(reason){
            case COMPLETE:message="All queued jobs attempted";break;
            case ATTEMPT_LIMIT:message="Session attempt limit reached";break;
            case TIME_LIMIT:message="Session time reached";break;
            case AMBIGUOUS_STATE:message="Two different actions match the same place. Review their learned states";break;
            case PRODUCTION_UNCONFIRMED:message="Production did not show a confirmed change. Check the farm supplies";break;
            case VERIFICATION_UNAVAILABLE:message="Post-action screen could not be verified";break;
            case ALL_JOBS_BLOCKED:message="All saved jobs need review before another attempt";break;
            default:message="Trained farm session stopped ("+reason+")";
        }
        finishTrainedRun(message);
    }
    private void scanTrainedJobs(int token){
        if(!trainedContext(token))return;
        readScreenText(rows->{
            if(!trainedContext(token))return;
            if(dutyLive()&&(rows==null||lastScreen==null)){
                TransientFarmRead.Result retry=TransientFarmRead.failure(++semanticReadRetries,readFailure,SystemClock.elapsedRealtime(),autoDeadline,inGame(),dialogWarning());
                if(retry.decision==TransientFarmRead.Decision.RETRY){
                    safetyMessage="Screen-read hiccup. Rechecking saved jobs without tapping…";updateStatus();
                    main.postDelayed(()->scanTrainedJobs(token),retry.delayMs);return;
                }
            }else semanticReadRetries=0;
            if(dutyLive()&&!trainedScreen(rows)&&trainedSession.attempts()==0&&duty.actionRequests()==0
                    &&rows!=null&&rows.isEmpty()&&lastScreen!=null&&lastScreen.kind==ScreenContext.Kind.UNKNOWN
                    &&semanticTextSafe&&readFailure.isEmpty()&&lastReadFrame!=null){
                startDutyVisual("Saved landmarks no longer match. Continuing this session with visible farm targets.");return;
            }
            if(!trainedScreen(rows)){finishTrainedRun("Cannot confirm the trained farm"+(readFailure.isEmpty()?screenBlockReason.isEmpty()?"":": "+screenBlockReason:": "+readFailure));return;}
            if(dutyLive()&&!confirmDutyScene()){if(dutyLive())finishTrainedRun("Current farm capture is too old");return;}
            trainedDecision(token,trainedSession.isRecurring()
                ?trainedSession.observe(trainedReady(true),trainedReady(false),lastTrainedRead.requestedAt,SystemClock.elapsedRealtime())
                :trainedSession.observe(trainedReady(false),lastTrainedRead.requestedAt,SystemClock.elapsedRealtime()));
        },null,null,true);
    }
    private void trainedDecision(int token,TrainedFarmSession.Decision decision){
        if(!trainedContext(token))return;
        if(decision.kind==TrainedFarmSession.Kind.FINISHED){finishTrainedRun(decision.reason);return;}
        if(decision.kind==TrainedFarmSession.Kind.WAIT){
            if(decision.reason==TrainedFarmSession.Reason.AWAITING_OUTCOME){finishTrainedRun("An earlier action has no verified result");return;}
            safetyMessage=decision.reason==TrainedFarmSession.Reason.ROLLING_LIMIT?"Pausing actions while the five-minute attempt allowance recovers."
                :decision.reason==TrainedFarmSession.Reason.WAITING_FOR_REARM?"Waiting for changed jobs to show a new verified ready state."
                :decision.reason==TrainedFarmSession.Reason.WAITING_FOR_READY?"Watching unfinished jobs for a ready state…":"Reading the farm again…";
            long nextDelay=Math.max(1000,decision.delayMs);
            if(dutyLive()&&watchPolicy!=null){
                FarmWatchPolicy.Decision pacing=watchPolicy.empty(SystemClock.elapsedRealtime());
                if(pacing.reason!=FarmWatchPolicy.Reason.WAIT){duty.tick(SystemClock.elapsedRealtime());halt(duty.reason());return;}
                nextDelay=Math.min(Math.max(nextDelay,pacing.delayMs),pacing.remainingMs);
                duty.waiting(SystemClock.elapsedRealtime(),safetyMessage);
            }
            updateStatus();main.postDelayed(()->scanTrainedJobs(token),nextDelay);return;
        }
        index=decision.sourceIndex;
        final int selected=index;
        safetyMessage="Checking "+actionName(autoActions.get(selected)).toLowerCase(java.util.Locale.ROOT)+" immediately before tapping…";updateStatus();
        main.postDelayed(()->{
            if(!trainedContext(token))return;
            readScreenText(rows->{
                if(!trainedContext(token))return;
                if(!trainedScreen(rows)){finishTrainedRun("Farm changed before the next job");return;}
                if(dutyLive()&&!confirmDutyScene()){if(dutyLive())finishTrainedRun("Current farm capture is too old");return;}
                // The capture hides the helper, so covered neighbours still supply
                // ambiguity evidence. Only the selected tap must be outside it.
                boolean[] ready=trainedReady(true);
                if(overlapsPanel(runPoints.get(selected),dp(26))){safetyMessage="Waiting for a target clear of the controls…";updateStatus();main.postDelayed(()->scanTrainedJobs(token),1000);return;}
                if(!trainedSession.reserve(selected,ready,lastTrainedRead.requestedAt,SystemClock.elapsedRealtime())){
                    if(trainedSession.finished()){finishTrainedRun(trainedSession.reason());return;}
                    safetyMessage="Ready state changed. Checking the remaining jobs…";updateStatus();main.postDelayed(()->scanTrainedJobs(token),1000);return;
                }
                if(!freshActionFrame()){finishTrainedRun("Capture expired before the action");return;}
                autoHits=trainedSession.attempts();
                trace("Reserved trained "+actionName(autoActions.get(selected))+" at "+Math.round(runPoints.get(selected).x)+","+Math.round(runPoints.get(selected).y)+"; capture age "+screenReadCycle.frameAgeMillis(SystemClock.elapsedRealtime())+" ms");
                tap(token,runPoints.get(selected));
            },null,null,true);
        },700);
    }
    private void verifyTrainedTap(int token,int source,ReadFrame before,int[] beforeSample,int[] firstAfter,long firstAt){
        if(!trainedContext(token))return;
        readScreenText(rows->{
            if(!trainedContext(token))return;
            if(!trainedScreen(rows)||!freshActionFrame()){
                trainedSession.outcome(source,TrainedFarmSession.Outcome.UNAVAILABLE,0,SystemClock.elapsedRealtime());
                finishTrainedRun("Post-action farm view or fresh capture could not be verified");return;
            }
            int[] actual=lastTrainedRead.samples[source];
            if(firstAfter==null){
                if(actual==null){
                    trainedSession.outcome(source,TrainedFarmSession.Outcome.UNAVAILABLE,0,SystemClock.elapsedRealtime());
                    finishTrainedRun("First post-action target sample was unavailable");return;
                }
                final int[] first=actual.clone();
                final long capturedAt=lastTrainedRead.requestedAt;
                trace("First post-action image captured; waiting for a stable independent result");
                safetyMessage="Checking the action settled after the animation…";updateStatus();
                main.postDelayed(()->verifyTrainedTap(token,source,before,beforeSample,first,capturedAt),1500);
                return;
            }
            if(lastTrainedRead.requestedAt<=firstAt){
                trainedSession.outcome(source,TrainedFarmSession.Outcome.UNAVAILABLE,0,SystemClock.elapsedRealtime());
                finishTrainedRun("Second post-action image was not newer than the first");return;
            }
            TrainedOutcomeGuard.State state=TrainedOutcomeGuard.compare(beforeSample,runVisuals.get(source),firstAfter,actual);
            PointF p=runPoints.get(source);
            if(before!=null&&lastReadFrame!=null){
                int r=Math.max(1,Math.round(dp(24)*before.width/(float)before.screenWidth));
                int cx=Math.round(p.x*before.width/before.screenWidth),cy=Math.round(p.y*before.height/before.screenHeight);
                int x=Math.max(0,cx-r),y=Math.max(0,cy-r),w=Math.min(before.width-x,r*2+1),h=Math.min(before.height-y,r*2+1);
                recordEvidencePair(before,lastReadFrame,new EvidenceBundle.Target(actionName(autoActions.get(source)),x,y,w,h),
                    actionName(autoActions.get(source)),state+": two independent post-action reads; inventory not verified");
            }
            if(state==TrainedOutcomeGuard.State.UNSTABLE||state==TrainedOutcomeGuard.State.UNAVAILABLE){
                trace("Trained action result not stable: "+state+"; no further taps");
                trainedSession.outcome(source,TrainedFarmSession.Outcome.UNAVAILABLE,0,SystemClock.elapsedRealtime());
                finishTrainedRun(state==TrainedOutcomeGuard.State.UNSTABLE?
                    "Post-action pictures still changed or disagreed; no completion inferred":
                    "Unable to confirm a textured, stable post-action target");return;
            }
            TrainedFarmSession.Outcome outcome=state==TrainedOutcomeGuard.State.CHANGED?
                TrainedFarmSession.Outcome.CHANGED:TrainedFarmSession.Outcome.UNCHANGED;
            TrainedFarmSession.Decision decision=trainedSession.outcome(source,outcome,lastTrainedRead.requestedAt,SystemClock.elapsedRealtime());
            if(decision.reason==TrainedFarmSession.Reason.STALE_FRAME){
                trainedSession.outcome(source,TrainedFarmSession.Outcome.UNAVAILABLE,0,SystemClock.elapsedRealtime());
                finishTrainedRun("Newer post-action evidence was stale");return;
            }
            autoChanged=trainedSession.changes();autoUnconfirmed=trainedSession.unconfirmed();
            String description=outcome==TrainedFarmSession.Outcome.CHANGED?
                "The target appearance was stable across two new captures. Inventory and task completion remain unverified.":
                "The target still matched its earlier appearance on two new captures.";
            trace("Trained "+actionName(autoActions.get(source))+" settled result: "+outcome+". "+description);
            if(dutyLive()){
                duty.actionSettled(SystemClock.elapsedRealtime());
                if(watchPolicy!=null&&outcome==TrainedFarmSession.Outcome.CHANGED)watchPolicy.activity(SystemClock.elapsedRealtime());
            }
            trainedDecision(token,decision);
        },null,null,true);
    }
    private void advanceAuto(int token,boolean sent){
        if(!running||generation!=token||!autoPass)return;
        if(sent){autoHits++;cycleHits++;}else autoSkips++;
        if(runningMission!=null&&autoHits>=missionTapLimit){finishMission(token);return;}
        if(++index>=runPoints.size()){
            completed++;index=0;
            if(completed>=rounds||cycleHits==0){if(runningMission!=null){finishMission(token);return;}halt(familyRun?"Farm help finished: "+autoChanged+" visible changes, "+autoUnconfirmed+" unconfirmed. Check your farm!":"Auto finished: "+autoHits+" taps, "+autoChanged+" visual changes, "+autoUnconfirmed+" unconfirmed, "+autoSkips+" skipped");return;}
            cycleHits=0;updateStatus();main.postDelayed(()->step(token),15000);return;
        }
        updateStatus();main.postDelayed(()->step(token),Math.max(1200,delay));
    }
    private void finishMission(int token){
        if(!running||generation!=token||runningMission==null)return;
        if(runningCoin){halt("Coin job: "+autoHits+" taps attempted. Check collected products in game. Selling is manual.");return;}
        if(!missionReturn||autoHits==0||actionPoints.get(13).size()!=1||SystemClock.elapsedRealtime()+4000>=autoDeadline){halt("Mission help finished. Open its mission screen to check progress.");return;}
        PointF target=actionPoints.get(13).get(0);
        int[] template=learned.get(visualKey(13,target));
        if(!usefulSample(template)||overlapsPanel(target,dp(26))){halt("Open the mission screen yourself to check progress.");return;}
        for(PointF anchor:autoAnchors)if(Math.hypot(anchor.x-target.x,anchor.y-target.y)<dp(65)){halt("Mission navigation overlaps a landmark. Open mission screen yourself.");return;}
        for(PointF job:runPoints)if(Math.hypot(job.x-target.x,job.y-target.y)<dp(48)){halt("Mission navigation overlaps a farming job. Open mission screen yourself.");return;}
        index=0;safetyMessage="Checking saved mission button…";if(status!=null)status.setText(safetyMessage);
        capture(b->{
            if(!running||generation!=token)return;
            if(!inGame()||!geometryMatches()||dialogWarning()||SystemClock.elapsedRealtime()>=autoDeadline||!autoSceneMatches(b)||overlapsPanel(target,dp(26))||!visualMatch(template,visualSample(b,target))){halt("Mission button not confirmed. Open its screen yourself.");return;}
            Path path=new Path();path.moveTo(target.x,target.y);
            GestureDescription gesture=new GestureDescription.Builder().addStroke(new GestureDescription.StrokeDescription(path,0,55)).build();
            boolean sent=dispatchGuardedGesture(gesture,new GestureResultCallback(){
                @Override public void onCompleted(GestureDescription g){
                    if(!running||generation!=token)return;
                    stop();final int after=generation;
                    safetyMessage="Checking mission screen…";updateStatus();
                    main.postDelayed(()->{if(after==generation&&inGame())checkMissionProgress();},1800);
                }
                @Override public void onCancelled(GestureDescription g){if(generation==token)halt("Mission navigation cancelled. Check progress yourself.");}
            },main);
            if(!sent)halt("Could not open mission screen.");
        });
    }
    private void readyRun(){readyCheck(false);}
    private void readyFarm(){readyCheck(true);}
    private void readyCheck(boolean all){
        if(running||capturing||recorder!=null)return;
        if(!all&&selectedAction>=12){halt("For Missions use Run: every saved step must match in order");return;}
        if(!inGame()||!geometryMatches()||dialogWarning()){halt("Record and learn safe targets in the current farm first");return;}
        if(!smart){halt("Enable Smart mode to check ready targets");return;}
        final String key=all?"ready-farm":"ready",name=all?"Ready farm":"Ready run";
        final int action=all?-1:selectedAction,activeProfile=profile;
        long now=SystemClock.elapsedRealtime();
        if(key.equals(pendingKey)&&!pendingName.isEmpty()&&now<=readyUntil&&readyAction==action&&readyProfile==profile&&!readyPoints.isEmpty()){
            ArrayList<PointF> selected=new ArrayList<>(readyPoints);ArrayList<int[]> templates=new ArrayList<>(readyTemplates);
            confirmSequence(selected,templates,name,key,1);return;
        }
        stop();final int token=generation;
        final ArrayList<PointF> candidates=new ArrayList<>();
        final ArrayList<int[]> samples=new ArrayList<>();
        // Harvest and collection only: no planting, feeding, spending or cross-screen tasks.
        for(int a:all?new int[]{0,2}:new int[]{selectedAction}){
            for(PointF p:actionPoints.get(a)){candidates.add(p);samples.add(learned.get(visualKey(a,p)));}
        }
        if(candidates.isEmpty()){halt("Record the routine's farm spots first");return;}
        capture(b->{
            if(token!=generation||recorder!=null||!inGame()||!geometryMatches()||(!all&&action!=selectedAction)||activeProfile!=profile)return;
            if(b==null||dialogWarning()){halt("Could not check the current farm view");return;}
            ArrayList<PointF> good=new ArrayList<>();ArrayList<int[]> templates=new ArrayList<>();
            for(int i=0;i<candidates.size();i++){
                PointF p=candidates.get(i);int[] learnedSample=samples.get(i);
                if(learnedSample==null||overlapsPanel(p,dp(24))||!visualMatch(learnedSample,visualSample(b,p)))continue;
                boolean duplicate=false;for(PointF old:good)if(Math.hypot(p.x-old.x,p.y-old.y)<dp(12)){duplicate=true;break;}
                if(!duplicate&&good.size()<50){good.add(p);templates.add(learnedSample);}
            }
            if(good.isEmpty()){halt("No learned targets match now. Check farm view or learn again.");return;}
            readyPoints=good;readyTemplates=templates;readyAction=action;readyProfile=activeProfile;
            pendingKey=key;pendingName=name;pendingUntil=SystemClock.elapsedRealtime()+5000;readyUntil=pendingUntil;
            updateStatus();
        });
    }
    private void record(){
        if(!inGame()||running||capturing||points.size()>=50)return;
        if(recordedRotation!=-1&&!geometryMatches()){halt("Return to the saved screen layout first");return;}
        clearScan();pendingName="";
        int minY=dp(100);final Point before=dimensions();final int beforeRotation=rotation();
        hidePanel();
        TextView v=new TextView(this);v.setText("Set up "+actionName(selectedAction)+": tap a safe farm spot.\nTap this top instruction area to cancel.");v.setGravity(Gravity.TOP|Gravity.CENTER_HORIZONTAL);v.setTextSize(16);v.setTextColor(Color.WHITE);v.setBackgroundColor(0x33224433);
        recorder=v;
        v.setOnTouchListener((view,event)->{
            if(!FamilyAccess.advanced()){stop();removeRecorder();showPanel();return true;}
            if(event.getAction()==MotionEvent.ACTION_CANCEL){removeRecorder();showPanel();return true;}
            if(event.getAction()==MotionEvent.ACTION_UP){
                float x=event.getRawX(),y=event.getRawY();
                removeRecorder();
                if(inGame()&&rotation()==beforeRotation&&dimensions().equals(before)&&y>minY&&x>=dp(16)&&x<before.x-dp(16)&&y<before.y-dp(16)){Point d=dimensions();recordedRotation=rotation();recordedWidth=d.x;recordedHeight=d.y;PointF fresh=new PointF(x,y);learned.remove(visualKey(fresh));saveVisuals();points.add(fresh);saveRoutines();}
                showPanel();return true;
            }return true;
        });
        try{wm.addView(v,params(-1,-1,Gravity.TOP|Gravity.LEFT));}catch(RuntimeException e){recorder=null;showPanel();}
    }
    private void resetLayout(){
        if(running||capturing)return;
        long now=SystemClock.elapsedRealtime();
        if(now>resetUntil){resetUntil=now+5000;Toast.makeText(this,"Press Reset layout again within 5 seconds to clear this farm's saved spots and swipe.",Toast.LENGTH_LONG).show();return;}
        resetUntil=0;stop();clearAll();geometryNotice=false;updateStatus();
    }
    private void loadSwipe(){
        swipePath.clear();swipeDuration=450;
        try{org.json.JSONArray a=new org.json.JSONArray(saved.getString(prefKey("swipe"),"[]"));
            if(a.length()>80)return;
            for(int i=0;i<a.length();i++){org.json.JSONArray q=a.getJSONArray(i);float x=(float)q.getDouble(0),y=(float)q.getDouble(1);if(!Float.isFinite(x)||!Float.isFinite(y)||x<0||y<0||x>=recordedWidth||y>=recordedHeight){swipePath.clear();return;}swipePath.add(new PointF(x,y));}
            swipeDuration=Math.max(200,Math.min(2000,saved.getLong(prefKey("swipeDuration"),450)));
        }catch(Exception e){swipePath.clear();}
    }
    private void saveSwipe(){
        org.json.JSONArray a=new org.json.JSONArray();
        try{for(PointF p:swipePath)a.put(new org.json.JSONArray().put(p.x).put(p.y));saved.edit().putString(prefKey("swipe"),a.toString()).putLong(prefKey("swipeDuration"),swipeDuration).apply();}catch(Exception ignored){}
    }
    private void recordSwipe(){
        if(running||capturing||!inGame()||dialogWarning())return;
        if(recordedRotation!=-1&&!geometryMatches()){halt("Return to the saved screen layout first");return;}
        stop();hidePanel();final Point d=dimensions();final int rot=rotation();final int minY=dp(155);
        TextView v=new TextView(this);v.setText("Record one swipe in a safe farm area.\nDo not start or end on buttons.");v.setGravity(Gravity.TOP|Gravity.CENTER_HORIZONTAL);v.setTextSize(16);v.setTextColor(Color.WHITE);v.setBackgroundColor(0x33224433);
        recorder=v;ArrayList<PointF> trace=new ArrayList<>();
        v.setOnTouchListener((view,event)->{
            if(!FamilyAccess.advanced()){stop();removeRecorder();showPanel();return true;}
            int a=event.getActionMasked();float x=event.getRawX(),y=event.getRawY();
            if(a==MotionEvent.ACTION_DOWN){trace.clear();if(y>minY&&x>=0&&x<d.x&&y<d.y)trace.add(new PointF(x,y));return true;}
            if(a==MotionEvent.ACTION_MOVE&&!trace.isEmpty()&&trace.size()<79){PointF q=trace.get(trace.size()-1);if(Math.hypot(q.x-x,q.y-y)>=dp(6))trace.add(new PointF(x,y));return true;}
            if(a==MotionEvent.ACTION_UP||a==MotionEvent.ACTION_CANCEL){
                if(a==MotionEvent.ACTION_UP&&!trace.isEmpty())trace.add(new PointF(x,y));
                removeRecorder();boolean valid=a==MotionEvent.ACTION_UP&&trace.size()>=2&&rotation()==rot&&dimensions().equals(d)&&inGame();
                for(PointF p:trace)if(p.x<dp(12)||p.x>=d.x-dp(12)||p.y<minY||p.y>=d.y-dp(12))valid=false;
                if(valid&&Math.hypot(trace.get(0).x-x,trace.get(0).y-y)>=dp(24)){
                    recordedRotation=rot;recordedWidth=d.x;recordedHeight=d.y;swipePath.clear();swipePath.addAll(trace);swipeDuration=Math.max(200,Math.min(2000,event.getEventTime()-event.getDownTime()));saveRoutines();saveSwipe();safetyMessage="Swipe saved. Review the screen before replay.";
                }else safetyMessage="Swipe not saved. Previous swipe retained.";
                showPanel();return true;
            }return true;
        });
        try{wm.addView(v,params(-1,-1,Gravity.TOP|Gravity.LEFT));}catch(RuntimeException e){recorder=null;showPanel();}
    }
    private void runSwipe(){
        if(running||capturing)return;
        if(!inGame()||!geometryMatches()||swipePath.size()<2){halt("Record a swipe in the matching layout first");return;}
        if(smart){halt("Swipe replay is manual only; turn Smart off after reviewing the view");return;}
        if(dialogWarning()){halt("Unexpected dialog — stopped");return;}
        long now=SystemClock.elapsedRealtime();if(!"swipe".equals(pendingKey)||pendingName.isEmpty()||now>pendingUntil){pendingKey="swipe";pendingName="Swipe";pendingUntil=now+5000;updateStatus();return;}
        pendingName="";pendingUntil=0;clearScan();int[] pos=new int[2];if(panel!=null)panel.getLocationOnScreen(pos);
        Path p=new Path();boolean first=true;for(PointF q:swipePath){if(panel!=null&&q.x>=pos[0]&&q.x<=pos[0]+panel.getWidth()&&q.y>=pos[1]&&q.y<=pos[1]+panel.getHeight()){halt("Swipe overlaps helper controls; use compact view");return;}if(first){p.moveTo(q.x,q.y);first=false;}else p.lineTo(q.x,q.y);}
        running=true;runName="Swipe";completed=0;rounds=1;int token=++generation;updateStatus();
        boolean sent=dispatchGuardedGesture(new GestureDescription.Builder().addStroke(new GestureDescription.StrokeDescription(p,0,swipeDuration)).build(),new GestureResultCallback(){
            @Override public void onCompleted(GestureDescription g){if(token==generation)halt("Recorded swipe completed");}
            @Override public void onCancelled(GestureDescription g){if(token==generation)halt("Android cancelled swipe");}
        },main);
        if(!sent)halt("Android refused swipe");
    }
    private void start(){
        if(running||capturing)return;
        if(selectedAction>=13){halt("Navigation-only routine. Use approved mission help.");return;}
        if(selectedAction==12){smart=true;pendingName=pendingKey.equals("action-12")?pendingName:"";}
        if(points.isEmpty()||!inGame()||!geometryMatches()){halt("Select and record a routine in its saved layout first");return;}
        ArrayList<int[]> templates=new ArrayList<>();for(PointF p:points)templates.add(learned.get(visualKey(p)));
        begin(new ArrayList<>(points),templates,actionName(selectedAction),"action-"+selectedAction,selectedAction==12?1:repeat);
    }
    private void startAll(){
        if(running||capturing||readingText||semanticRun)return;
        if(editing){halt("Finish editing saved spots, or tap Farm all for automatic recognition.");return;}
        if(!inGame()||!geometryMatches()){halt("Saved farm needs spots in their original layout. Tap Farm all for automatic recognition.");return;}
        ArrayList<PointF> combined=new ArrayList<>();ArrayList<int[]> templates=new ArrayList<>();
        // Only combine compatible main-farm routines; neighbour cleaning is separate.
        for(int i:new int[]{0,1,2,3,4,6})for(PointF p:actionPoints.get(i)){combined.add(p);templates.add(learned.get(visualKey(i,p)));}
        if(combined.isEmpty()){halt("Record main farm routines first");return;}
        begin(combined,templates,"Farm All","all",1);
    }
    private void begin(ArrayList<PointF> sequence,ArrayList<int[]> templates,String name,String key,int count){
        clearScan();if(dialogWarning()){halt("Unexpected dialog — stopped");return;}
        if(smart){for(int[] template:templates)if(template==null){halt("Learn each routine’s view before Smart replay");return;}}
        safetyMessage="";confirmSequence(sequence,templates,name,key,count);
    }
    private String pendingName="";
    private long pendingUntil=0;
    private void confirmSequence(ArrayList<PointF> sequence,ArrayList<int[]> templates,String name,String key,int count){
        long now=SystemClock.elapsedRealtime();
        if(!key.equals(pendingKey)||pendingName.isEmpty()||now>pendingUntil){
            pendingKey=key;pendingName=name;pendingUntil=now+5000;
            if(status!=null)status.setText("Check farm view: "+sequence.size()+" saved taps.\nPress "+name+" again within 5s to run. Avoid purchase dialogs.");
            return;
        }
        pendingName="";pendingUntil=0;
        runPoints.clear();runPoints.addAll(sequence);runVisuals.clear();runVisuals.addAll(templates);runName=name;
        running=true;editing=false;index=0;completed=0;rounds=count;int run=++generation;updateStatus();main.postDelayed(()->step(run),1200);
    }
    private void step(int run){
        if(!running||generation!=run)return;
        if(trainedSession!=null){scanTrainedJobs(run);return;}
        if(!familyRun&&!FamilyAccess.advanced()){halt("Grown-up setup has locked.");hidePanel();showPanel();return;}
        if(!inGame()||!geometryMatches()){halt("Game view or display geometry changed");refresh();return;}
        if(autoPass&&SystemClock.elapsedRealtime()>=autoDeadline){halt("Auto time limit reached");return;}
        PointF p=runPoints.get(index);
        if(autoPass){
            if(index<0||index>=autoActions.size()){halt("Auto action plan invalid");return;}
            if(attemptedAuto.contains(index)){advanceAuto(run,false);return;}
            if(dialogWarning()){halt("Auto stopped: unexpected dialog");return;}
            capture(b->{
                if(!running||generation!=run)return;
                if(!inGame()||!geometryMatches()||dialogWarning()||!autoSceneMatches(b)){halt("Auto stopped: landmarks changed or screenshot unavailable");return;}
                if(overlapsPanel(p,dp(26))){halt("Auto stopped: move controls away from targets");return;}
                if(!visualMatch(runVisuals.get(index),visualSample(b,p))){advanceAuto(run,false);return;}
                tap(run,p);
            });return;
        }
        int[] pos=new int[2];if(panel!=null){panel.getLocationOnScreen(pos);if(p.x>=pos[0]&&p.x<pos[0]+panel.getWidth()&&p.y>=pos[1]&&p.y<pos[1]+panel.getHeight()){halt("Saved spot overlaps controls; move the panel");return;}}
        if(dialogWarning()){halt("Unexpected dialog — stopped");return;}
        if(smart){capture(b->{if(!running||generation!=run)return;if(!inGame()){halt("Game closed during Smart check");return;}if(b==null){halt("Smart check: screenshot unavailable. Stopped.");return;}if(!geometryMatches()||!visualMatch(runVisuals.get(index),visualSample(b,p))){halt("Smart check: spot "+(index+1)+" differs from learned view. Stopped.");return;}tap(run,p);});return;}
        tap(run,p);
    }
    private void verifyAutoTap(int run,PointF p){
        // Verify observable appearance, not server rewards. Never retry an attempted target in this session.
        main.postDelayed(()->{
            if(!running||generation!=run||!autoPass)return;
            if(!inGame()||!geometryMatches()||dialogWarning()||SystemClock.elapsedRealtime()>=autoDeadline){halt("Auto stopped after tap: screen changed or time limit");return;}
            capture(b->{
                if(!running||generation!=run||!autoPass)return;
                if(!inGame()||!geometryMatches()||dialogWarning()||!autoSceneMatches(b)||overlapsPanel(p,dp(26))){halt("Auto stopped: cannot verify post-tap farm view");return;}
                int[] actual=visualSample(b,p);
                if(actual==null){halt("Auto stopped: target verification unavailable");return;}
                if(!visualMatch(runVisuals.get(index),actual))autoChanged++;else {
                    autoUnconfirmed++;
                    if(productionAction(autoActions.get(index))){autoHits++;halt(familyRun?"Check your farm supplies before restarting.":"Production action unconfirmed. Check stock or the game screen before restarting.");return;}
                }
                advanceAuto(run,true);
            });
        },1500);
    }
    private void tap(int run,PointF p){
        if(!running||generation!=run)return;
        if(!familyRun&&!FamilyAccess.advanced()){halt("Grown-up setup has locked.");return;}
        if(!inGame()||!geometryMatches()||dialogWarning()||(autoPass&&SystemClock.elapsedRealtime()>=autoDeadline)){halt("Screen changed or session expired — stopped");return;}
        if(trainedSession!=null&&(!freshActionFrame()||trainedSession.pendingSource()!=index)){finishTrainedRun("Current action frame or reservation is unavailable");return;}
        if(panel!=null){int[] q=new int[2];panel.getLocationOnScreen(q);if(p.x>=q[0]&&p.x<q[0]+panel.getWidth()&&p.y>=q[1]&&p.y<q[1]+panel.getHeight()){halt("Saved spot overlaps controls; move the panel");return;}}
        Path path=new Path();path.moveTo(p.x,p.y);
        GestureDescription gesture=new GestureDescription.Builder().addStroke(new GestureDescription.StrokeDescription(path,0,55)).build();
        final int source=index;
        final TrainedFarmSession queue=trainedSession;
        final ReadFrame evidenceBefore=queue==null?null:lastReadFrame;
        final int[] beforeSample=queue==null?null:lastTrainedRead.samples[source];
        if(autoPass)attemptedAuto.add(source);
        boolean sent=dispatchGuardedGesture(gesture,new GestureResultCallback(){
            @Override public void onCompleted(GestureDescription g){
                if(!running||generation!=run)return;
                if(queue!=null&&trainedSession==queue){
                    trace("Android completed trained gesture; reading its result");
                    safetyMessage="Checking the action result…";updateStatus();
                    main.postDelayed(()->verifyTrainedTap(run,source,evidenceBefore,beforeSample,null,-1L),1500);return;
                }
                if(autoPass){verifyAutoTap(run,p);return;}
                index++;if(index==runPoints.size()){index=0;completed++;}
                if(completed>=rounds){halt("Completed "+completed+" round(s) of recorded taps");return;}updateStatus();main.postDelayed(()->step(run),smart?Math.max(1200,delay):delay);
            }
            @Override public void onCancelled(GestureDescription g){if(generation==run){halt("Android cancelled a tap");}}
        },main);
        if(!sent){halt("Android refused the tap");}
    }
    private void stop(){
        if(duty!=null)duty.stop("Assistance stopped. Tap Farm all to start a new session.");
        dutyTimer.removeCallbacksAndMessages(null);stopWork();
    }
    // Cancels Android work without discarding the worker's attempt ledgers. A
    // clean foreground pause uses this; explicit STOP also destroys the worker.
    private void cancelWorkIo(){
        cancelVision();
        if(gestureCycle!=null){gestureCycle.stop();gestureCycle=null;}gestureWatchdog.removeCallbacksAndMessages(null);
        if(readingText&&screenReadCycle!=null){
            screenReadCycle.cancel(SystemClock.elapsedRealtime());
            saveReadReport(screenReadCycle,"Read cancelled during "+screenReadCycle.stageName());
        }
        screenReadCycle=null;textSerial++;readingText=false;textWatchdog.removeCallbacksAndMessages(null);
        captureSerial++;capturing=false;captureWatchdog.removeCallbacksAndMessages(null);
        lastTrainedRead=null;lastReadFrame=null;lastScreen=null;farmObjects=null;semanticTextSafe=false;textFreeVisualOnly=false;
        restoreReadPanel();generation++;main.removeCallbacksAndMessages(null);
    }
    private void stopWork(){
        traceActive=false;clearVisualPreview();cancelWorkIo();
        if(trainedSession!=null){trainedSession.cancel();trainedSession=null;}
        if(surveySession!=null){surveySession.stop();surveySession=null;}
        if(watchPolicy!=null){watchPolicy.stop();watchPolicy=null;}
        visualGestureBudget=null;
        lastTrainedRead=null;lastReadFrame=null;
        sessionFirstRead=sessionLatestRead=null;sessionGestureAttempted=false;
        visualBaseline=null;visualBaselineTarget=null;visualAttempts.clear();restoreReadPanel();
        freeRewardMode=false;fallbackHarvestOnly=false;textFreeVisualOnly=false;semanticRun=false;semanticAttempted.clear();
        autoPass=false;familyRun=false;runningMission=null;missionReturn=false;runningCoin=false;
        readyUntil=0;readyPoints.clear();readyTemplates.clear();clearScan();
        safetyMessage="";pendingKey="";pendingName="";pendingUntil=0;running=false;
    }
    @Override public void onConfigurationChanged(Configuration c){
        super.onConfigurationChanged(c);
        Point size=dimensions();
        if(!dutyLive()||!duty.geometryMatches(size.x,size.y,rotation())){stop();removeRecorder();hidePanel();}
        refresh();
    }
    @Override public void onInterrupt(){dutyControlSerial.incrementAndGet();dutyControls.removeCallbacksAndMessages(null);stop();removeRecorder();hidePanel();}
    @Override public void onDestroy(){if(connectedService==this)connectedService=null;dutyControlSerial.incrementAndGet();dutyControls.removeCallbacksAndMessages(null);stop();visionWorker.shutdownNow();if(textReader!=null){textReader.close();textReader=null;}removeRecorder();hidePanel();if(registered){unregisterReceiver(screenReceiver);registered=false;}super.onDestroy();}
}
