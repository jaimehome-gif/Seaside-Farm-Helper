package com.seaside.helper;
import android.app.Activity;
import android.os.Bundle;
import android.content.Intent;
import android.provider.Settings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.webkit.WebResourceRequest;
import android.widget.*;
import android.view.ViewGroup;
import android.graphics.Color;

public class MainActivity extends Activity {
    private WebView web;
    private TextView permissionStatus;
    private Button settingsButton, grownUpButton, approveButton, namesButton, toolsButton, launchButton, stopButton, remindersButton;
    private TextView setupInfo;
    private boolean lastAdvanced=false;
    private boolean exportingEvidence=false;
    private boolean gameAvailable,permissionEnabled;
    private int reminderTicks;
    private final android.os.Handler familyClock=new android.os.Handler(android.os.Looper.getMainLooper());
    private final Runnable familyTick=new Runnable(){public void run(){if(lastAdvanced!=FamilyAccess.advanced())refreshFamily();else refreshReadiness();if(++reminderTicks>=30){reminderTicks=0;refreshReminderStatus();}familyClock.postDelayed(this,1000);}};
    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(12, 12, 12, 0);
        root.setOnApplyWindowInsetsListener((v,insets)->{
            if(android.os.Build.VERSION.SDK_INT>=30){android.graphics.Insets safe=insets.getInsets(android.view.WindowInsets.Type.systemBars()|android.view.WindowInsets.Type.displayCutout());root.setPadding(12+safe.left,12+safe.top,12+safe.right,safe.bottom);}
            else root.setPadding(12+insets.getSystemWindowInsetLeft(),12+insets.getSystemWindowInsetTop(),12+insets.getSystemWindowInsetRight(),insets.getSystemWindowInsetBottom());return insets;
        });
        root.setBackgroundColor(Color.rgb(237,243,237));
        TextView title = new TextView(this);
        title.setText("My Farm Helper 3.54");
        title.setTextSize(20); title.setTextColor(Color.rgb(23,61,50));
        root.addView(title);
        TextView info = new TextView(this);setupInfo=info;
        info.setText("Start Farm all opens the game and checks the current farm. Remembered, approved training can watch ready jobs for up to 24 hours while the game is visible and unlocked. Without training, the visual helper keeps its short action limit. Screen lock or another app pauses help; a changed or uncertain screen needs your review. STOP ends the session. Purchases are excluded. External automation may violate game rules.");
        root.addView(info);
        permissionStatus = new TextView(this); permissionStatus.setTextSize(14); root.addView(permissionStatus);
        settingsButton = new Button(this); settingsButton.setText("Enable farming help");
        settingsButton.setOnClickListener(v -> openTapSettings()); root.addView(settingsButton);
        launchButton = new Button(this); launchButton.setText("Play game");launchButton.setTextSize(19);launchButton.setMinimumHeight((int)(56*getResources().getDisplayMetrics().density));
        launchButton.setOnClickListener(v -> openFarm());root.addView(launchButton);
        stopButton=new Button(this);stopButton.setText("STOP farming help");stopButton.setTextColor(Color.rgb(150,25,25));
        stopButton.setOnClickListener(v->{FarmTapService.requestStop();refreshReadiness();});root.addView(stopButton);
        remindersButton=new Button(this);remindersButton.setVisibility(android.view.View.GONE);remindersButton.setOnClickListener(v->manageReminders());root.addView(remindersButton);
        Button diagnosticButton=new Button(this);diagnosticButton.setText("Last farm report");
        diagnosticButton.setOnClickListener(v->showDiagnostic());root.addView(diagnosticButton);
        grownUpButton=new Button(this);grownUpButton.setText("Settings");grownUpButton.setOnClickListener(v->{if(FamilyAccess.advanced()){FamilyAccess.lock();refreshFamily();}else askPin();});root.addView(grownUpButton);
        approveButton=new Button(this);approveButton.setText("Farm setup");approveButton.setOnClickListener(v->approveFamilyHelp());root.addView(approveButton);
        Button names=new Button(this);namesButton=names;names.setText("Name custom routines");
        names.setOnClickListener(v->{if(!FamilyAccess.advanced())return;
            android.content.SharedPreferences prefs=getSharedPreferences("farm-custom-labels",MODE_PRIVATE);
            LinearLayout fields=new LinearLayout(this);fields.setOrientation(LinearLayout.VERTICAL);fields.setPadding(24,8,24,8);
            EditText first=new EditText(this),second=new EditText(this);
            first.setHint("Custom 1");second.setHint("Custom 2");
            first.setSingleLine();second.setSingleLine();
            first.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(18)});
            second.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(18)});
            first.setText(prefs.getString("slot8","Custom 1"));second.setText(prefs.getString("slot9","Custom 2"));
            fields.addView(first);fields.addView(second);
            new android.app.AlertDialog.Builder(this).setTitle("Name your tap routines").setView(fields)
                .setNegativeButton("Cancel",null).setPositiveButton("Save",(d,w)->prefs.edit().putString("slot8",first.getText().toString().trim()).putString("slot9",second.getText().toString().trim()).apply()).show();
        });root.addView(names);
        Button tools=new Button(this);toolsButton=tools;tools.setText("Farm tools · reminders · backup");
        tools.setOnClickListener(v->{if(!FamilyAccess.advanced())return;new android.app.AlertDialog.Builder(this).setTitle("Farm tools").setItems(new String[]{"Smart view instructions","Set background reminder","Export installed game APKs","Export helper backup","Restore helper backup","Last automation diagnostic","Check for updates","Manage scheduled reminders","Approve mission help","Approve coin job"},(d,i)->{
            if(!FamilyAccess.advanced())return;
            if(i==0)new android.app.AlertDialog.Builder(this).setTitle("Smart view — experimental").setMessage("Unlock Settings first. Open the game, then Setup on the compact panel. Record safe positions for one routine. With the game showing the correct ready items, tap Learn view. Smart mode is on by default. Old pre-3.0 visual samples must be learned again. Use Record many in Setup to select several ready spots and learn their appearance in one operation. Ready run checks the selected routine; Ready farm checks saved Harvest and Collect spots together. Review the matching count and press again within five seconds to run one checked pass. A changed screen stops the pass. For Auto Farm, record Harvest and Collect spots. Optionally record already-stocked, single-tap Plant, Feed or Restock actions and enable the desired combination using Auto production in Setup. Production is off by default; an unconfirmed production action stops the run. Never train purchase controls. Then Train Auto with two fixed, textured background landmarks away from the targets and controls. Choose a two- or five-minute session in Setup, then press AUTO twice. The first AUTO press checks both landmarks and counts matching targets. Confirm with AUTO again. It rotates through the enabled job types, checks every target on a new screen before tapping, and waits for unfinished jobs to become ready. Separate trained actions at the same spot are kept; conflicting states stop the run. Each job is attempted once per session, with at most 75 attempts and the chosen time limit. It rereads the farm after every action. A missing Android gesture callback stops the session. A visual change is not proof of a successful harvest or reward. Keep the game visible and supervise. On a mission screen, grown-ups can open Setup > Read missions, then return to the helper and choose Farm tools > Approve mission help. Read missions combines Android accessibility labels and local Latin screenshot text recognition. Recognition can be wrong. Label item binds a learned routine to one exact item; changed spots or samples require a fresh label. Optionally teach exactly one Open missions button in the farm view and one Close missions button in the mission view, then enable navigation in the mission approval. Starting on the mission view rereads the approved goal and only closes a visually matching button. The helper checks the farm and button before opening it, then reads the mission progress twice; both readings must agree. If the screen differs it stops. If unavailable, enter the mission manually. Mission help runs only the approved trained routine, with a capped number of taps; it can read matching visible mission progress, but cannot independently verify server rewards. Grown-ups can also use Mission setup to select a dedicated routine: record and learn safe task actions on the current mission screen, then use Run twice for one ordered pass. No automatic navigation, purchasing or reward claiming. Check actual progress in the game. Smart on checks learned spots before replay. Scan compares up to eight learned ready appearances at the current zoom and ranks candidates. Review every candidate before saving. The mission reader can associate a written objective such as Harvest 6 Corn with a unique matching progress counter to its right. Icon-only tasks and missing or ambiguous progress still require manual review. Read screen distinguishes visible order, kitchen, fishing, store and event panels and reports readable stock/count fields without making purchases, delivering items or claiming rewards. Known non-mission panels are excluded from mission recognition. In Kitchen or Helicopter Order panels, Teach icon saves a small locally labelled example. Read screen reports possible named shortages for matching icons above counters. Teach examples on that same panel type and zoom, review the result, and clear mistaken labels with Clear icons. This feature does not tap game controls or submit orders. Review lets you choose correct candidates and save them without tapping the game. Record swipe saves one drag per farm; use Swipe twice to replay with Smart off. Rotating preserves saved layouts. Dismiss the preview before recording or running. Review all targets before replay. Some in-game dialogs cannot be detected.").setPositiveButton("OK",null).show();
            else if(i==1)reminderDialog();else if(i==2)chooseExport();else if(i==3)exportBackup();else if(i==4)chooseRestore();else if(i==5)showDiagnostic();else if(i==6)updateDialog();else if(i==7)manageReminders();else if(i==8)chooseMissionHelp();else chooseCoinJob();
        }).show();});root.addView(tools);
        web = new WebView(this);
        web.getSettings().setJavaScriptEnabled(true);
        web.getSettings().setDomStorageEnabled(true);
        web.getSettings().setAllowFileAccess(false);
        web.getSettings().setAllowContentAccess(false);
        web.getSettings().setBlockNetworkLoads(true);
        web.setWebViewClient(new WebViewClient(){
            @Override public void onPageFinished(WebView view,String url){backupPageReady=true;if(!backupBusy&&!recoverInterruptedRestore())refreshFamily();}
            @Override public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request){
                return !request.getUrl().toString().startsWith("file:///android_asset/helper.html");
            }
        });
        root.addView(web,new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,0,1));
        setContentView(root);root.requestApplyInsets();
        web.loadUrl("file:///android_asset/helper.html");refreshFamily();
    }
    private void refreshFamily(){
        boolean advanced=FamilyAccess.advanced();lastAdvanced=advanced;
        if(grownUpButton==null)return;
        grownUpButton.setText(advanced?"Lock Settings":"Settings");
        int visibility=advanced?android.view.View.VISIBLE:android.view.View.GONE;
        for(android.view.View v:new android.view.View[]{setupInfo,approveButton,namesButton,toolsButton})if(v!=null)v.setVisibility(visibility);
        gameAvailable=gameIntent()!=null;permissionEnabled=tapServiceEnabled();refreshReadiness();
        if(web!=null)web.evaluateJavascript("if(typeof setFamilyView==='function')setFamilyView("+(!advanced)+")",null);
    }
    private Intent gameIntent(){
        try{return getPackageManager().getLaunchIntentForPackage(FarmTapService.GAME);}catch(RuntimeException unavailable){return null;}
    }
    private HelperReadiness readiness(){
        int sdk=android.os.Build.VERSION.SDK_INT;
        if(sdk<30)return HelperReadiness.evaluate(sdk,gameAvailable,false,false,false,"");
        return HelperReadiness.evaluate(sdk,gameAvailable,permissionEnabled,FarmTapService.isConnected(),FarmTapService.assistanceActive(),FarmTapService.assistanceStatus());
    }
    private void refreshReadiness(){
        if(permissionStatus==null||launchButton==null)return;
        HelperReadiness ready=readiness();
        if(!ready.message.contentEquals(permissionStatus.getText()))permissionStatus.setText(ready.message);
        permissionStatus.setVisibility(android.view.View.VISIBLE);
        permissionStatus.setTextColor(ready.state==HelperReadiness.State.READY||ready.state==HelperReadiness.State.ACTIVE?Color.rgb(22,105,55):Color.rgb(135,70,20));
        if(!ready.primaryLabel.contentEquals(launchButton.getText()))launchButton.setText(ready.primaryLabel);
        launchButton.setEnabled(ready.canOpenGame);
        settingsButton.setText(ready.state==HelperReadiness.State.DISCONNECTED?"Reconnect farming help":permissionEnabled?"Manage helper access":"Enable farming help");
        settingsButton.setVisibility(ready.showPermission||(FamilyAccess.advanced()&&android.os.Build.VERSION.SDK_INT>=30)?android.view.View.VISIBLE:android.view.View.GONE);
        stopButton.setVisibility(android.os.Build.VERSION.SDK_INT>=30&&FarmTapService.assistanceActive()?android.view.View.VISIBLE:android.view.View.GONE);
    }
    private void openTapSettings(){
        if(android.os.Build.VERSION.SDK_INT<30){note("Automatic screen checks require Android 11 or later. Your planner and reminders still work.");return;}
        String message=permissionEnabled&&!FarmTapService.isConnected()?"Android has the permission enabled, but the helper is not connected. In Accessibility settings, turn Seaside Farm Helper off and on, then return here.":"Android requires you to enable Seaside Farm Helper accessibility yourself. After you start help, it reads visible game labels and local screenshots to check farming gestures. Saved evidence stays on this device unless you export it. The helper pauses outside the game or on a locked screen. STOP cancels the session. You can disable access at any time.";
        new android.app.AlertDialog.Builder(this).setTitle("Android Accessibility access").setMessage(message).setNegativeButton("Cancel",null).setPositiveButton("Open Android settings",(d,w)->{
            try{startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS));}catch(RuntimeException unavailable){note("Open Android Settings, then Accessibility, then Seaside Farm Helper.");}
        }).show();
    }
    private void openFarm(){
        Intent game=gameIntent();gameAvailable=game!=null;permissionEnabled=tapServiceEnabled();
        HelperReadiness ready=readiness();refreshReadiness();
        if(game==null){note("Family Farm Seaside is not installed or is disabled.");return;}
        boolean requested=false;
        if(ready.canStart){requested=FarmTapService.requestFarmStart();if(!requested){refreshFamily();note(FarmTapService.isConnected()?"Finish the current screen check or close Setup, then start Farm all again.":"The helper is not connected yet. Reopen Accessibility settings if it does not reconnect.");return;}}
        try{startActivity(game);}catch(RuntimeException unavailable){if(requested)FarmTapService.requestStop();refreshFamily();note("The game could not be opened. Open Family Farm Seaside from your home screen.");}
    }
    private void refreshReminderStatus(){
        if(remindersButton==null)return;
        int due=0;long now=System.currentTimeMillis();for(ReminderReceiver.Entry entry:ReminderReceiver.entries(this))if(ReminderPolicy.isDue(entry.due,now))due++;
        remindersButton.setText(due==1?"1 reminder ready · tap to review":due+" reminders ready · tap to review");
        remindersButton.setVisibility(due>0?android.view.View.VISIBLE:android.view.View.GONE);
    }
    private void askPin(){
        final boolean create=!FamilyAccess.hasPin(this);
        LinearLayout fields=new LinearLayout(this);fields.setOrientation(LinearLayout.VERTICAL);fields.setPadding(24,8,24,8);
        EditText first=new EditText(this),second=new EditText(this);
        first.setHint("Six-digit PIN");second.setHint("Repeat PIN");
        for(EditText e:new EditText[]{first,second}){e.setInputType(android.text.InputType.TYPE_CLASS_NUMBER|android.text.InputType.TYPE_NUMBER_VARIATION_PASSWORD);e.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(6)});}
        fields.addView(first);if(create)fields.addView(second);
        new android.app.AlertDialog.Builder(this).setTitle(create?"Set up a Settings PIN":"Settings")
          .setMessage(create?"An adult should choose a private PIN. The helper cannot verify age. This local lock is not device parental control.":"Enter the PIN to unlock advanced tools for ten minutes.")
          .setView(fields).setNegativeButton("Cancel",null).setPositiveButton(create?"Set PIN":"Unlock",(d,w)->{
            try{
                String pin=first.getText().toString();
                if(create&&!pin.equals(second.getText().toString())){note("PINs do not match.");return;}
                boolean ok=create?FamilyAccess.create(this,pin):FamilyAccess.unlock(this,pin);
                if(ok){refreshFamily();note("Advanced tools unlocked for ten minutes.");}else note("PIN incorrect or temporarily locked. Use six digits.");
            }catch(Exception e){note("PIN could not be saved or checked.");}
          }).show();
    }
    private void chooseMissionHelp(){
        if(!FamilyAccess.advanced())return;
        if(!tapServiceEnabled()){note("Enable tap controls and train your farm first.");return;}
        java.util.ArrayList<MissionGoal> found=FamilyAccess.detectedMissions();
        if(found.isEmpty()){missionApprovalForm(null);return;}
        String[] rows=new String[found.size()+1];
        for(int i=0;i<found.size();i++)rows[i]=found.get(i).label();
        rows[found.size()]="Enter mission manually";
        new android.app.AlertDialog.Builder(this).setTitle("Choose a mission to help")
          .setItems(rows,(d,i)->{if(FamilyAccess.advanced())missionApprovalForm(i<found.size()?found.get(i):null);})
          .setNegativeButton("Cancel",null).show();
    }
    private void chooseCoinJob(){
        if(!FamilyAccess.advanced()||web==null)return;
        if(!tapServiceEnabled()){note("Enable tap controls and train the item first.");return;}
        web.evaluateJavascript("typeof coinCandidates314==='function'?coinCandidates314():[]",value->{
            if(!FamilyAccess.advanced()||isFinishing())return;
            try{
                org.json.JSONArray rows=new org.json.JSONArray(value);
                if(rows.length()==0){note("Save a profitable Harvest or Collect job with an exact item label, then enter your current coin budget in Coins and Ranch Cash.");return;}
                java.util.ArrayList<org.json.JSONObject> candidates=new java.util.ArrayList<>();
                java.util.ArrayList<String> labels=new java.util.ArrayList<>();
                for(int i=0;i<Math.min(10,rows.length());i++){
                    org.json.JSONObject j=rows.getJSONObject(i);
                    int action=j.getInt("action");String item=j.getString("item"),name=j.getString("name");
                    if((action!=0&&action!=2)||MissionGoal.of(action,item,0,1)==null||j.getLong("net")<=0||j.getInt("batches")<=0||name.length()>60)continue;
                    candidates.add(j);labels.add(name+" — "+j.getLong("net")+" net coins per planned batch");
                }
                if(candidates.isEmpty()){note("No valid coin jobs available.");return;}
                new android.app.AlertDialog.Builder(this).setTitle("Choose ranked coin preparation job").setItems(labels.toArray(new String[0]),(d,i)->{
                    if(FamilyAccess.advanced())approveCoinJob(candidates.get(i));
                }).setNegativeButton("Cancel",null).show();
            }catch(Exception e){note("Could not read the saved coin jobs.");}
        });
    }
    private void approveCoinJob(org.json.JSONObject job){
        if(!FamilyAccess.advanced())return;
        final String item=job.optString("item");final int action=job.optInt("action",-1);
        LinearLayout fields=new LinearLayout(this);fields.setOrientation(LinearLayout.VERTICAL);fields.setPadding(24,8,24,8);
        TextView intro=new TextView(this);intro.setText("Prepare ready "+item+" for the chosen job. This does not sell products, award coins, buy supplies or verify live balances. A tap may not equal a production batch.");fields.addView(intro);
        Spinner farm=new Spinner(this);farm.setAdapter(new ArrayAdapter<String>(this,android.R.layout.simple_spinner_dropdown_item,new String[]{"Seaside","Island","Cloud"}));fields.addView(farm);
        EditText cap=new EditText(this);cap.setHint("Maximum taps, 1–30");cap.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);cap.setText(String.valueOf(Math.min(10,job.optInt("batches",1))));fields.addView(cap);
        CheckBox confirm=new CheckBox(this);confirm.setText("I checked the exact item routine, ready products, current supplies and coin reserve. No purchase or sell controls are trained. I will supervise.");fields.addView(confirm);
        new android.app.AlertDialog.Builder(this).setTitle("Approve coin preparation").setView(fields).setNegativeButton("Cancel",null).setPositiveButton("Approve and open game",(d,w)->{
            if(!FamilyAccess.advanced()||!confirm.isChecked()){note("Review the job in Settings first.");return;}
            try{
                int limit=Integer.parseInt(cap.getText().toString());
                MissionGoal goal=MissionGoal.of(action,item,0,limit);
                Intent game=getPackageManager().getLaunchIntentForPackage(FarmTapService.GAME);
                if(game==null){note("Family Farm Seaside is not installed.");return;}
                if(limit<1||limit>30||!FamilyAccess.approveCoin(goal,farm.getSelectedItemPosition())){note("Use a valid item and a tap limit of 1–30.");return;}
                refreshFamily();startActivity(game);
            }catch(NumberFormatException e){note("Enter a tap limit from 1 to 30.");}
        }).show();
    }
    private void missionApprovalForm(MissionGoal detected){
        if(!FamilyAccess.advanced())return;
        LinearLayout fields=new LinearLayout(this);fields.setOrientation(LinearLayout.VERTICAL);fields.setPadding(24,8,24,8);
        TextView intro=new TextView(this);intro.setText(detected==null?"Enter the exact mission shown in the game. If Read missions found nothing, the game may draw its text as graphics.":"Check the detected requirement against the game. Correct any errors before approving.");fields.addView(intro);
        int[] actions={0,2,1,3,11};
        Spinner action=new Spinner(this);action.setAdapter(new ArrayAdapter<String>(this,android.R.layout.simple_spinner_dropdown_item,new String[]{"Harvest","Collect","Plant","Feed","Restock"}));fields.addView(action);
        Spinner farm=new Spinner(this);farm.setAdapter(new ArrayAdapter<String>(this,android.R.layout.simple_spinner_dropdown_item,new String[]{"Seaside","Island","Cloud"}));fields.addView(farm);
        EditText item=new EditText(this),done=new EditText(this),total=new EditText(this);
        item.setHint("Required item, e.g. Wheat");item.setSingleLine();item.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(60)});
        done.setHint("Progress shown in game");done.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);done.setText("0");
        total.setHint("Total required");total.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        for(EditText e:new EditText[]{done,total})e.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(9)});
        if(detected!=null){for(int i=0;i<actions.length;i++)if(actions[i]==detected.action)action.setSelection(i);item.setText(detected.item);done.setText(String.valueOf(detected.done));total.setText(String.valueOf(detected.total));}
        fields.addView(item);fields.addView(done);fields.addView(total);
        CheckBox confirm=new CheckBox(this);confirm.setText("I checked that every trained spot in this routine is for this item and is free of purchase controls. Supplies are ready. I will supervise.");fields.addView(confirm);
        CheckBox navigation=new CheckBox(this);navigation.setText("Allow the trained Close missions and Open missions buttons for the return trip.");fields.addView(navigation);
        ScrollView scroll=new ScrollView(this);scroll.addView(fields);
        new android.app.AlertDialog.Builder(this).setTitle("Approve mission help").setView(scroll)
          .setNegativeButton("Cancel",null).setPositiveButton("Approve",(d,w)->{
            if(!FamilyAccess.advanced()||!confirm.isChecked()){note("Review and confirm the routine in Settings.");return;}
            try{
                MissionGoal goal=MissionGoal.of(actions[action.getSelectedItemPosition()],item.getText().toString(),Integer.parseInt(done.getText().toString()),Integer.parseInt(total.getText().toString()));
                if(goal==null){note("Enter a supported unfinished mission with valid progress.");return;}
                Intent game=getPackageManager().getLaunchIntentForPackage(FarmTapService.GAME);
                if(game==null){note("Family Farm Seaside is not installed.");return;}
                if(!FamilyAccess.approveMission(goal,farm.getSelectedItemPosition(),navigation.isChecked())){note("Unlock Settings again.");return;}
                refreshFamily();note("Open the approved mission or trained farm view, then Help my mission.");startActivity(game);
            }catch(NumberFormatException e){note("Enter the progress and total shown in the game.");}
          }).show();
    }
    private void approveFamilyHelp(){
        if(!FamilyAccess.advanced())return;
        if(android.os.Build.VERSION.SDK_INT<30){note("Automatic screen checks require Android 11 or later. The planner and reminders still work.");return;}
        if(!tapServiceEnabled()){note("Enable tap controls and train the farm first.");return;}
        LinearLayout fields=new LinearLayout(this);fields.setOrientation(LinearLayout.VERTICAL);fields.setPadding(24,8,24,8);
        TextView text=new TextView(this);text.setText("Choose this farm's trained jobs. Harvest and Collect are included; Plant, Feed and Restock need the approvals below and supplies already in stock. Remembered approvals apply only to this saved layout. Changing its training needs fresh approval. Farm all can watch approved trained jobs for up to 24 hours while the game is visible and unlocked. It pauses outside the game and stops for uncertain changes. Without approved training, visual help keeps its short action limit. STOP ends help. Visual checks are not proof of a successful harvest.");fields.addView(text);
        Spinner farm=new Spinner(this);farm.setAdapter(new ArrayAdapter<String>(this,android.R.layout.simple_spinner_dropdown_item,new String[]{"Seaside","Island","Cloud"}));fields.addView(farm);
        CheckBox plant=new CheckBox(this),feed=new CheckBox(this),restock=new CheckBox(this);
        plant.setText("Plant saved crops with supplies already in stock");feed.setText("Feed trained animals with stocked feed");restock.setText("Restock trained machines with stocked ingredients");CheckBox all=new CheckBox(this);all.setText("Approve all three stocked production jobs");fields.addView(all);fields.addView(plant);fields.addView(feed);fields.addView(restock);all.setOnCheckedChangeListener((button,checked)->{plant.setChecked(checked);feed.setChecked(checked);restock.setChecked(checked);});
        CheckBox quick=new CheckBox(this);quick.setText("Remember these approved jobs on this farm");quick.setChecked(FamilyAccess.quickConfigured(this));fields.addView(quick);
        ScrollView scroll=new ScrollView(this);scroll.addView(fields);
        new android.app.AlertDialog.Builder(this).setTitle("Farm setup")
          .setView(scroll).setNegativeButton("Cancel",null).setPositiveButton("Approve and open game",(d,w)->{
            Intent game=getPackageManager().getLaunchIntentForPackage(FarmTapService.GAME);
            if(game==null){note("Family Farm Seaside is not installed.");return;}
            int mask=(plant.isChecked()?1:0)|(feed.isChecked()?2:0)|(restock.isChecked()?4:0);
            if(!FamilyAccess.configureQuick(this,farm.getSelectedItemPosition(),quick.isChecked(),mask)){note("Learn the selected farm's safe jobs and two landmarks first, or turn off Remember these approved jobs.");return;}
            if(!FamilyAccess.approveHelp(mask,farm.getSelectedItemPosition())){note("Unlock Settings again.");return;}
            refreshFamily();startActivity(game);
          }).show();
    }
    private boolean backupBusy,backupPageReady;
    private int backupGeneration;
    private final android.os.Handler backupWatchdog=new android.os.Handler(android.os.Looper.getMainLooper());
    private android.app.AlertDialog backupProgress;
    private static final int MAX_BACKUP=FarmBackup.MAX_BYTES;
    private void note(String text){Toast.makeText(this,text,Toast.LENGTH_LONG).show();}
    private boolean tapServiceEnabled(){
        try{
            android.view.accessibility.AccessibilityManager m=(android.view.accessibility.AccessibilityManager)getSystemService(ACCESSIBILITY_SERVICE);
            if(m!=null)for(android.accessibilityservice.AccessibilityServiceInfo i:m.getEnabledAccessibilityServiceList(android.accessibilityservice.AccessibilityServiceInfo.FEEDBACK_ALL_MASK)){
                android.content.pm.ResolveInfo resolved=i.getResolveInfo();android.content.pm.ServiceInfo si=resolved==null?null:resolved.serviceInfo;
                if(si!=null&&getPackageName().equals(si.packageName)&&FarmTapService.class.getName().equals(si.name))return true;
            }
        }catch(RuntimeException unavailable){}
        return false;
    }
    private void showDiagnostic(){
        android.content.SharedPreferences p=getSharedPreferences("farm-diagnostics",MODE_PRIVATE);
        final String detail=DiagnosticReport.format(installedVersion(),android.os.Build.VERSION.SDK_INT,p.getAll());
        android.app.AlertDialog.Builder dialog=new android.app.AlertDialog.Builder(this)
            .setTitle("Last automation diagnostic").setMessage(detail).setPositiveButton("Done",null)
            .setNegativeButton("Copy report",(button,which)->{
                android.content.ClipboardManager clipboard=(android.content.ClipboardManager)getSystemService(CLIPBOARD_SERVICE);
                if(clipboard==null){note("Clipboard unavailable.");return;}
                clipboard.setPrimaryClip(android.content.ClipData.newPlainText("Farm Helper report",detail));
                note("Farm report copied. Paste it when asking for help.");
            });
        if(p.contains("plotPair"))dialog.setNeutralButton("Last harvest",(button,which)->showLastHarvest());
        if(FarmEvidenceStore.exists(this)){
            LinearLayout evidence=new LinearLayout(this);evidence.setOrientation(LinearLayout.VERTICAL);evidence.setPadding(24,8,24,8);
            TextView explanation=new TextView(this);explanation.setText(DiagnosticReport.evidenceSummary(p.getAll())+" Nothing is uploaded automatically.");evidence.addView(explanation);
            Button export=new Button(this);export.setText(DiagnosticReport.evidenceIsCurrent(p.getAll())?"Export farm evidence":"Export previous evidence");export.setOnClickListener(v->chooseEvidenceExport());evidence.addView(export);
            Button clear=new Button(this);clear.setText("Clear saved images");clear.setOnClickListener(v->{
                try{FarmEvidenceStore.clear(this);p.edit().remove("plotPair").remove("plotName").remove("plotAt").remove("plotChanged").remove("plotOutcome").remove("plotVersion").apply();export.setEnabled(false);clear.setEnabled(false);note("Saved game images cleared.");}
                catch(Exception failure){note("Saved images could not be cleared. Try again.");}
            });evidence.addView(clear);dialog.setView(evidence);
        }
        dialog.show();
    }
    private void chooseEvidenceExport(){
        if(exportingEvidence)return;
        if(!FarmEvidenceStore.exists(this)){note("No farm images are saved yet. Run Farm all first.");return;}
        Intent save=new Intent(Intent.ACTION_CREATE_DOCUMENT);save.addCategory(Intent.CATEGORY_OPENABLE);save.setType("application/zip");
        save.putExtra(Intent.EXTRA_TITLE,"Seaside-Farm-Evidence-"+new java.text.SimpleDateFormat("yyyyMMdd-HHmmss",java.util.Locale.ROOT).format(new java.util.Date())+".zip");
        try{startActivityForResult(save,45);}catch(RuntimeException failure){note("No file picker is available for the evidence export.");}
    }
    private String installedVersion(){
        try{
            android.content.pm.PackageInfo info=getPackageManager().getPackageInfo(getPackageName(),0);
            long code=android.os.Build.VERSION.SDK_INT>=28?info.getLongVersionCode():info.versionCode;
            return info.versionName+" ("+code+")";
        }catch(android.content.pm.PackageManager.NameNotFoundException e){return "not available";}
    }
    private void showLastHarvest(){
        android.content.SharedPreferences p=getSharedPreferences("farm-diagnostics",MODE_PRIVATE);
        String encoded=p.getString("plotPair","");
        if(encoded.isEmpty())return;
        byte[] bytes=android.util.Base64.decode(encoded,android.util.Base64.DEFAULT);
        android.graphics.Bitmap bitmap=android.graphics.BitmapFactory.decodeByteArray(bytes,0,bytes.length);
        if(bitmap==null)return;
        LinearLayout body=new LinearLayout(this);body.setOrientation(LinearLayout.VERTICAL);body.setPadding(24,12,24,12);
        TextView caption=new TextView(this);
        String time=java.text.DateFormat.getDateTimeInstance().format(new java.util.Date(p.getLong("plotAt",0)));
        String version=p.getString("plotVersion",""),outcome=p.getString("plotOutcome","");
        caption.setText(p.getString("plotName","Crop")+" · "+time+(version.isEmpty()?"":" · App "+version)+"\nBefore tap (left)     After tap (right)\n"+
            (outcome.isEmpty()?(p.getBoolean("plotChanged",false)?"The plot changed. Check your inventory.":"A harvest change was not confirmed."):outcome+"\nCheck your inventory to confirm actual progress."));
        body.addView(caption);
        ImageView image=new ImageView(this);image.setImageBitmap(bitmap);image.setAdjustViewBounds(true);
        image.setScaleType(ImageView.ScaleType.FIT_CENTER);body.addView(image,new LinearLayout.LayoutParams(-1,(int)(140*getResources().getDisplayMetrics().density)));
        android.app.AlertDialog.Builder dialog=new android.app.AlertDialog.Builder(this).setTitle("Last comparable harvest").setView(body)
            .setPositiveButton("Done",null);
        if(FamilyAccess.advanced())dialog.setNeutralButton("Clear pictures",(dlg,which)->{
            if(FamilyAccess.advanced()){
                try{FarmEvidenceStore.clear(this);p.edit().remove("plotPair").remove("plotName").remove("plotAt").remove("plotChanged").remove("plotOutcome").remove("plotVersion").apply();}
                catch(Exception failure){note("Saved images could not be cleared. Try again.");}
            }
        });
        android.app.AlertDialog shown=dialog.show();
        shown.setOnDismissListener(dlg->{image.setImageDrawable(null);bitmap.recycle();});
    }
    private void beginBackupWork(String message){
        backupBusy=true;final int token=++backupGeneration;
        backupProgress=new android.app.AlertDialog.Builder(this).setTitle("Helper backup").setMessage(message).setCancelable(false).show();
        backupWatchdog.postDelayed(()->{
            if(token!=backupGeneration||!backupBusy)return;endBackupWork();
            note(journalPrefs().contains("rollback")?"Restore did not finish. Keep tap controls disabled and reopen the helper for recovery.":"Backup preparation timed out. No helper data was changed.");
        },25000);
    }
    private void endBackupWork(){endBackupWork(true);}
    private void endBackupWork(boolean resumePlanner){
        backupBusy=false;backupGeneration++;backupWatchdog.removeCallbacksAndMessages(null);if(backupProgress!=null){backupProgress.dismiss();backupProgress=null;}
        // A page with the old in-memory plans must stay paused until reload or successful recovery.
        if(resumePlanner&&!journalPrefs().contains("rollback")&&backupActivityReady()){
            try{web.evaluateJavascript("window.farmBackupPaused=false;",null);}catch(RuntimeException ignored){}
        }
    }
    private boolean backupActivityReady(){return !isFinishing()&&!isDestroyed()&&web!=null;}
    private void readPlanner(java.util.function.Consumer<java.util.Map<String,String>> done){
        final int token=backupGeneration;
        String keys=FarmBackup.json(java.util.Arrays.asList(FarmBackup.KEYS));
        try{web.evaluateJavascript("(function(){window.farmBackupPaused=true;var o={};"+keys+".forEach(function(k){var v=localStorage.getItem(k);if(v!==null)o[k]=v;});return JSON.stringify(o);})()",value->{
            if(!backupActivityReady()||token!=backupGeneration||!backupBusy)return;
            java.util.Map<String,String> result=null;
            try{
                java.util.Map<String,Object> raw=FarmBackup.object(FarmBackup.parse(FarmBackup.string(FarmBackup.parse(value),MAX_BACKUP)));
                result=new java.util.LinkedHashMap<>();
                for(String key:FarmBackup.KEYS)if(raw.containsKey(key))result.put(key,FarmBackup.string(raw.get(key),MAX_BACKUP));
            }catch(RuntimeException e){result=null;}
            done.accept(result);
        });}catch(RuntimeException e){done.accept(null);}
    }
    private java.util.Map<String,Object> makeBackup(java.util.Map<String,String> planner){
        java.util.Map<String,Object> backup=new java.util.LinkedHashMap<>(),profiles=new java.util.LinkedHashMap<>(),icons=new java.util.LinkedHashMap<>(),labels=new java.util.LinkedHashMap<>();
        android.content.SharedPreferences routines=getSharedPreferences("farm-routines-v1",MODE_PRIVATE),names=getSharedPreferences("farm-custom-labels",MODE_PRIVATE);
        for(int i=0;i<FarmBackup.PROFILES.length;i++){
            String prefix=FarmBackup.PREFIXES[i];if(!routines.contains(prefix+"points"))continue;
            java.util.Map<String,Object> profile=new java.util.LinkedHashMap<>();
            java.util.List<Object> points=FarmBackup.array(FarmBackup.parse(routines.getString(prefix+"points","[]")),15);
            java.util.Map<String,Object> visuals=FarmBackup.object(FarmBackup.parse(routines.getString(prefix+"visuals","{}"))),items=new java.util.LinkedHashMap<>();
            profile.put("points",points);profile.put("visuals",visuals);
            for(String key:new String[]{"rotation","width","height"})profile.put(key,routines.getInt(prefix+key,-1));
            profile.put("swipe",FarmBackup.parse(routines.getString(prefix+"swipe","[]")));profile.put("swipeDuration",routines.getLong(prefix+"swipeDuration",450));
            profile.put("autoAnchors",FarmBackup.parse(routines.getString(prefix+"autoAnchors","[]")));
            for(int action:new int[]{0,1,2,3,11}){
                String name=routines.getString(prefix+"itemName"+action,""),signature=routines.getString(prefix+"itemSignature"+action,"");
                if(name.isEmpty()||signature.isEmpty()||action>=points.size())continue;
                // Editing a learned routine invalidates its old item binding in the service too.
                try{
                    if(!signature.equals(FarmBackup.signature(action,FarmBackup.array(points.get(action),50),visuals)))continue;
                    java.util.Map<String,Object> item=new java.util.LinkedHashMap<>();item.put("name",name);item.put("signature",signature);items.put(Integer.toString(action),item);
                }catch(IllegalArgumentException ignored){}
            }
            profile.put("items",items);profiles.put(FarmBackup.PROFILES[i],profile);
        }
        for(String kind:new String[]{"HELICOPTER","KITCHEN"})icons.put(kind,FarmBackup.parse(routines.getString("icons-v1-"+kind,"[]")));
        for(int i=8;i<=9;i++)labels.put("slot"+i,names.getString("slot"+i,"Custom "+(i-7)));
        backup.put("format",FarmBackup.FORMAT);backup.put("appVersion",installedVersion());backup.put("exportedAt",System.currentTimeMillis());
        backup.put("planner",planner);backup.put("routines",profiles);backup.put("labels",labels);backup.put("icons",icons);
        return backup;
    }
    private java.io.File preparedBackup(){return new java.io.File(getCacheDir(),"prepared-farm-backup.json");}
    private FarmBackup.Data verifiedBackup(String json){return FarmBackup.read(json,Math.max(1,Math.round(85*getResources().getDisplayMetrics().density)));}
    private void exportBackup(){
        if(!FamilyAccess.advanced()||web==null||backupBusy)return;
        if(journalPrefs().contains("rollback")){note("Finish recovery of the interrupted restore before exporting.");return;}
        beginBackupWork("Preparing plans, saved spots and learned views…");
        readPlanner(planner->{
            if(planner==null){endBackupWork();note("Could not read planner data. No backup was created.");return;}
            try{
                if(!FamilyAccess.advanced())throw new IllegalStateException("Settings locked");
                String json=FarmBackup.json(makeBackup(planner));verifiedBackup(json);
                android.util.AtomicFile target=new android.util.AtomicFile(preparedBackup());java.io.FileOutputStream out=null;
                try{out=target.startWrite();out.write(json.getBytes(java.nio.charset.StandardCharsets.UTF_8));target.finishWrite(out);}
                catch(Exception e){if(out!=null)target.failWrite(out);throw e;}
                endBackupWork();
                startActivityForResult(new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("application/json").putExtra(Intent.EXTRA_TITLE,"Farm-Helper-complete-backup.json"),43);
            }catch(Exception e){endBackupWork();note("Could not prepare a complete backup. Check saved data and try again; existing helper data is unchanged.");}
        });
    }
    private void chooseRestore(){
        if(!FamilyAccess.advanced()||backupBusy)return;
        if(journalPrefs().contains("rollback")){recoverInterruptedRestore();return;}
        if(tapServiceEnabled()){note("Disable the Farm Helper accessibility service before restoring. Re-enable it afterwards.");return;}
        new android.app.AlertDialog.Builder(this).setTitle("Restore helper backup")
            .setMessage("Replace helper plans, saved spots, learned views, farm landmarks, item labels and product pictures from your own backup. Review the restored farm layout before running it. Remembered farming consent is cleared; PINs, approvals and reminders are not imported. Older backups contain no learned views. This does not change your Family Farm account.")
            .setNegativeButton("Cancel",null).setPositiveButton("Choose backup",(d,w)->startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("application/json"),44)).show();
    }
    private String readBackup(android.net.Uri uri)throws Exception{
        try(java.io.InputStream in=getContentResolver().openInputStream(uri)){return readBackup(in);}
    }
    private String readBackup(java.io.InputStream in)throws Exception{
        if(in==null)throw new java.io.IOException("No input");
        java.io.ByteArrayOutputStream out=new java.io.ByteArrayOutputStream();byte[] buf=new byte[8192];int n;
        while((n=in.read(buf))!=-1){if(out.size()+n>MAX_BACKUP)throw new java.io.IOException("Too large");out.write(buf,0,n);}
        return java.nio.charset.StandardCharsets.UTF_8.newDecoder().onMalformedInput(java.nio.charset.CodingErrorAction.REPORT)
            .onUnmappableCharacter(java.nio.charset.CodingErrorAction.REPORT).decode(java.nio.ByteBuffer.wrap(out.toByteArray())).toString();
    }
    private android.content.SharedPreferences journalPrefs(){return getSharedPreferences("farm-restore-transaction",MODE_PRIVATE);}
    private java.util.Map<String,Object> preferenceSnapshot(String name){
        java.util.Map<String,Object> result=new java.util.LinkedHashMap<>();
        for(java.util.Map.Entry<String,?> entry:getSharedPreferences(name,MODE_PRIVATE).getAll().entrySet()){
            Object v=entry.getValue();String type=v instanceof String?"string":v instanceof Integer?"int":v instanceof Long?"long":v instanceof Float?"float":v instanceof Boolean?"boolean":v instanceof java.util.Set?"set":null;
            if(type==null)throw new IllegalArgumentException("Unsupported stored preference");
            result.put(entry.getKey(),java.util.Arrays.asList(type,v instanceof java.util.Set?new java.util.ArrayList<>((java.util.Set<?>)v):v));
        }
        return result;
    }
    private java.util.Map<String,Object> decodeSnapshot(Object raw){
        java.util.Map<String,Object> result=new java.util.LinkedHashMap<>();
        for(java.util.Map.Entry<String,Object> entry:FarmBackup.object(raw).entrySet()){
            java.util.List<Object> pair=FarmBackup.array(entry.getValue(),2);if(pair.size()!=2)throw new IllegalArgumentException();
            String type=FarmBackup.string(pair.get(0),10);Object value=pair.get(1);
            switch(type){
                case "string":value=FarmBackup.string(value,MAX_BACKUP);break;
                case "int":if(!(value instanceof Number)||((Number)value).doubleValue()!=((Number)value).intValue())throw new IllegalArgumentException();value=((Number)value).intValue();break;
                case "long":if(!(value instanceof Number)||((Number)value).doubleValue()!=((Number)value).longValue())throw new IllegalArgumentException();value=((Number)value).longValue();break;
                case "float":if(!(value instanceof Number)||!Float.isFinite(((Number)value).floatValue()))throw new IllegalArgumentException();value=((Number)value).floatValue();break;
                case "boolean":if(!(value instanceof Boolean))throw new IllegalArgumentException();break;
                case "set":java.util.Set<String> values=new java.util.HashSet<>();for(Object item:FarmBackup.array(value,1000))values.add(FarmBackup.string(item,20000));value=values;break;
                default:throw new IllegalArgumentException("Invalid preference snapshot");
            }
            result.put(entry.getKey(),value);
        }
        return result;
    }
    @SuppressWarnings("unchecked")
    private boolean replacePreferences(String name,java.util.Map<String,Object> values){
        try{
            android.content.SharedPreferences.Editor edit=getSharedPreferences(name,MODE_PRIVATE).edit().clear();
            for(java.util.Map.Entry<String,Object> entry:values.entrySet()){
                String key=entry.getKey();Object v=entry.getValue();
                if(v instanceof String)edit.putString(key,(String)v);else if(v instanceof Integer)edit.putInt(key,(Integer)v);
                else if(v instanceof Long)edit.putLong(key,(Long)v);else if(v instanceof Float)edit.putFloat(key,(Float)v);
                else if(v instanceof Boolean)edit.putBoolean(key,(Boolean)v);else if(v instanceof java.util.Set)edit.putStringSet(key,(java.util.Set<String>)v);
                else throw new IllegalArgumentException("Invalid preference value");
            }
            return edit.commit();
        }catch(RuntimeException e){return false;}
    }
    private boolean clearRestoredConsent(){
        FamilyAccess.lock();
        return getSharedPreferences("family-access-v1",MODE_PRIVATE).edit().remove("quickFarmSignature").remove("quickFarmProfile")
            .remove("quickFarmProductionMask").remove("quickFarmScopeVersion").commit();
    }
    private void writePlanner(java.util.Map<String,String> values,java.util.function.Consumer<Boolean> done){
        final int token=backupGeneration;
        String script="(function(){window.farmBackupPaused=true;var keys="+FarmBackup.json(java.util.Arrays.asList(FarmBackup.KEYS))+",data=JSON.parse("+FarmBackup.json(FarmBackup.json(values))+"),old={};try{keys.forEach(function(k){old[k]=localStorage.getItem(k);});keys.forEach(function(k){if(Object.prototype.hasOwnProperty.call(data,k))localStorage.setItem(k,data[k]);else localStorage.removeItem(k);});if(!keys.every(function(k){return localStorage.getItem(k)===(Object.prototype.hasOwnProperty.call(data,k)?data[k]:null);}))throw Error();return true;}catch(e){keys.forEach(function(k){try{if(!Object.prototype.hasOwnProperty.call(old,k))return;if(old[k]===null)localStorage.removeItem(k);else localStorage.setItem(k,old[k]);}catch(ignore){}});return false;}})()";
        try{web.evaluateJavascript(script,result->{if(backupActivityReady()&&token==backupGeneration&&backupBusy)done.accept("true".equals(result));});}
        catch(RuntimeException e){done.accept(false);}
    }
    private void restoreBackup(android.net.Uri uri){
        if(!FamilyAccess.advanced()||backupBusy||tapServiceEnabled()){note("Unlock Settings and disable tap controls before restoring.");return;}
        final FarmBackup.Data incoming;
        try{incoming=verifiedBackup(readBackup(uri));}catch(Exception e){note("Invalid or oversized backup. No data was changed.");return;}
        beginBackupWork("Checking the backup and saving a recovery copy…");
        readPlanner(oldPlanner->{
            if(oldPlanner==null||!FamilyAccess.advanced()||tapServiceEnabled()){endBackupWork();note("Restore cancelled before changes. Keep tap controls disabled and try again.");return;}
            final java.util.Map<String,Object> journal=new java.util.LinkedHashMap<>();
            try{
                journal.put("routines",preferenceSnapshot("farm-routines-v1"));journal.put("labels",preferenceSnapshot("farm-custom-labels"));journal.put("planner",oldPlanner);
                String encoded=FarmBackup.json(journal);FarmBackup.parse(encoded);
                if(!journalPrefs().edit().putString("rollback",encoded).commit())throw new IllegalStateException("Recovery copy not saved");
            }catch(RuntimeException e){endBackupWork();note("Could not save a recovery copy. Restore was not started.");return;}
            if(!clearRestoredConsent()){rollbackRestore(journal,"Could not clear remembered farming consent.");return;}
            boolean routines=replacePreferences("farm-routines-v1",incoming.routines),labels=replacePreferences("farm-custom-labels",incoming.labels);
            if(!routines||!labels){rollbackRestore(journal,"Could not save restored routines.");return;}
            writePlanner(incoming.planner,ok->{
                if(!ok||!journalPrefs().edit().clear().commit()){rollbackRestore(journal,"Could not finish the planner restore.");return;}
                endBackupWork(false);refreshFamily();backupPageReady=false;web.reload();
                note(incoming.legacy?"Older backup restored. It contains no learned views; learn them again before saved routines can run. Remembered farming consent is off.":"Complete helper backup restored. Review saved views before running; remembered farming consent is off. Re-enable tap controls when ready.");
            });
        });
    }
    private boolean recoverInterruptedRestore(){
        if(backupBusy||!backupPageReady||web==null)return false;
        android.content.SharedPreferences journal=journalPrefs();if(!journal.contains("rollback"))return false;
        if(tapServiceEnabled()){note("An interrupted restore needs recovery. Disable tap controls, then reopen the helper.");return true;}
        try{
            java.util.Map<String,Object> saved=FarmBackup.object(FarmBackup.parse(journal.getString("rollback","")));
            // Decode both native snapshots before changing either store.
            decodeSnapshot(saved.get("routines"));decodeSnapshot(saved.get("labels"));FarmBackup.object(saved.get("planner"));
            beginBackupWork("Recovering data from an interrupted restore…");rollbackRestore(saved,"The previous restore was interrupted.");
        }catch(RuntimeException e){note("Interrupted-restore recovery could not be read. Keep tap controls disabled; your saved data has not been changed by this recovery.");}
        return true;
    }
    private void rollbackRestore(java.util.Map<String,Object> journal,String reason){
        try{
            java.util.Map<String,Object> routines=decodeSnapshot(journal.get("routines")),labels=decodeSnapshot(journal.get("labels"));
            java.util.Map<String,String> planner=new java.util.LinkedHashMap<>();java.util.Map<String,Object> rawPlanner=FarmBackup.object(journal.get("planner"));
            for(String key:FarmBackup.KEYS)if(rawPlanner.containsKey(key))planner.put(key,FarmBackup.string(rawPlanner.get(key),MAX_BACKUP));
            boolean consent=clearRestoredConsent(),r=replacePreferences("farm-routines-v1",routines),l=replacePreferences("farm-custom-labels",labels);
            writePlanner(planner,ok->{
                boolean complete=consent&&r&&l&&ok&&journalPrefs().edit().clear().commit();
                endBackupWork(false);refreshFamily();
                if(complete){backupPageReady=false;web.reload();note(reason+" Previous data was restored; remembered farming consent remains off.");}
                else note("Restore is incomplete. Keep tap controls disabled and reopen the helper to retry recovery.");
            });
        }catch(RuntimeException e){endBackupWork();note("Restore recovery is incomplete. Keep tap controls disabled and reopen the helper.");}
    }
    private void updateDialog(){
        new android.app.AlertDialog.Builder(this).setTitle("Farm Helper 3.54 — updates").setMessage("Install the signed APK supplied with the verified release record. GitHub build artifacts are unsigned staging files and are not installable releases. Open builds to check build status. Export and verify your helper backup before replacing an older installation with a different signature. Do not uninstall Family Farm Seaside.").setNegativeButton("Close",null).setPositiveButton("Build status",(d,w)->{
            try{startActivity(new Intent(Intent.ACTION_VIEW,android.net.Uri.parse("https://github.com/jaimehome-gif/Seaside-Farm-Helper/actions")));}catch(Exception e){note("No browser available.");}
        }).show();
    }
    private void manageReminders(){
        java.util.ArrayList<ReminderReceiver.Entry> list=ReminderReceiver.entries(this);
        if(list.isEmpty()){note("No saved pending reminders.");return;}
        long now=System.currentTimeMillis();
        String[] rows=new String[list.size()];for(int i=0;i<rows.length;i++){ReminderReceiver.Entry e=list.get(i);rows[i]=(ReminderPolicy.isDue(e.due,now)?"Ready · ":"Upcoming · ")+e.name+" — "+java.text.DateFormat.getDateTimeInstance().format(new java.util.Date(e.due));}
        new android.app.AlertDialog.Builder(this).setTitle(FamilyAccess.advanced()?"Saved reminders (tap to manage)":"Saved farm reminders").setItems(rows,(d,i)->{
            ReminderReceiver.Entry entry=list.get(i);
            String detail=entry.name+"\n"+java.text.DateFormat.getDateTimeInstance().format(new java.util.Date(entry.due));
            if(!ReminderReceiver.notificationsAvailable(this))detail+="\nNotifications are off or unavailable. This reminder stays saved until Android accepts its notification, or you cancel it in Settings.";
            if(!FamilyAccess.advanced()){new android.app.AlertDialog.Builder(this).setTitle(ReminderPolicy.isDue(entry.due,System.currentTimeMillis())?"Reminder ready":"Upcoming reminder").setMessage(detail+"\nUnlock Settings to manage reminders.").setPositiveButton("Done",null).show();return;}
            new android.app.AlertDialog.Builder(this).setTitle("Cancel reminder?").setMessage(detail).setNegativeButton("Keep",null).setPositiveButton("Cancel reminder",(x,y)->{if(!FamilyAccess.advanced()){note("Unlock Settings to cancel a reminder.");return;}ReminderReceiver.cancel(this,entry.id);refreshReminderStatus();note("Reminder cancelled");}).show();
        }).setNegativeButton("Close",null).show();
    }
    private void reminderDialog(){
        if(!FamilyAccess.advanced()){note("Unlock Settings to schedule a reminder.");return;}
        if(android.os.Build.VERSION.SDK_INT>=33&&checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)!=android.content.pm.PackageManager.PERMISSION_GRANTED){
            requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS},41);return;
        }
        if(!ReminderReceiver.notificationsAvailable(this)){
            new android.app.AlertDialog.Builder(this).setTitle("Enable reminder notifications").setMessage("Farm reminder notifications are off or unavailable. Existing reminders remain saved and show as ready here when due. Enable this app's Farm reminders channel in Android settings to receive alerts.").setNegativeButton("Close",null).setPositiveButton("Open notification settings",(d,w)->{
                try{startActivity(new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE,getPackageName()));}catch(RuntimeException unavailable){note("Open Android Settings, then Apps, Seaside Farm Helper, Notifications.");}
            }).show();return;
        }
        LinearLayout fields=new LinearLayout(this);fields.setOrientation(LinearLayout.VERTICAL);fields.setPadding(24,8,24,8);
        EditText name=new EditText(this),mins=new EditText(this);name.setHint("Farm task name");name.setSingleLine();name.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(100)});mins.setHint("Minutes until ready");mins.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);mins.setText("30");fields.addView(name);fields.addView(mins);
        new android.app.AlertDialog.Builder(this).setTitle("Notify me when ready").setView(fields).setNegativeButton("Cancel",null).setPositiveButton("Schedule",(d,w)->{
            if(!FamilyAccess.advanced()){note("Unlock Settings to schedule a reminder.");return;}
            try{String label=name.getText().toString().trim();int minutes=Integer.parseInt(mins.getText().toString());if(label.isEmpty()||minutes<1||minutes>10080)throw new IllegalArgumentException();
                ReminderReceiver.create(this,label,minutes);
                note("Reminder scheduled. Android may delay delivery; reminders are restored after reboot when allowed.");
            }catch(Exception e){note("Could not schedule. Enter a name, 1–10080 minutes, and keep fewer than 100 reminders.");}
        }).show();
    }
    @Override public void onRequestPermissionsResult(int code,String[] permissions,int[] results){super.onRequestPermissionsResult(code,permissions,results);if(code==41&&results.length>0&&results[0]==android.content.pm.PackageManager.PERMISSION_GRANTED)reminderDialog();}
    private void chooseExport(){
        try{getPackageManager().getApplicationInfo(FarmTapService.GAME,0);}catch(Exception e){Toast.makeText(this,"Install Family Farm Seaside from Google Play first",Toast.LENGTH_LONG).show();return;}
        new android.app.AlertDialog.Builder(this).setTitle("Export installed game files").setMessage("Save a ZIP containing only the installed base APK and configuration APKs. No account files, credentials, or saved game data are collected. This does not modify or uninstall the game.").setNegativeButton("Cancel",null).setPositiveButton("Save ZIP",(d,w)->{
            Intent create=new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("application/zip").putExtra(Intent.EXTRA_TITLE,"FamilyFarm-original-apks.zip");
            startActivityForResult(create,42);
        }).show();
    }
    @Override protected void onActivityResult(int code,int result,Intent data){
        super.onActivityResult(code,result,data);
        if(code==45){
            if(result!=RESULT_OK||data==null||data.getData()==null||exportingEvidence)return;
            exportingEvidence=true;final android.net.Uri destination=data.getData();note("Saving farm evidence…");
            new Thread(()->{
                String message;
                try(java.io.OutputStream output=getContentResolver().openOutputStream(destination,"wt")){
                    if(output==null)throw new java.io.IOException("Cannot open chosen file");
                    FarmEvidenceStore.export(this,output,System.currentTimeMillis());
                    message="Farm evidence saved. Attach the ZIP here when asking for help.";
                }catch(Exception failure){message="Evidence export failed. Remove the incomplete ZIP and try another location.";}
                final String done=message;runOnUiThread(()->{exportingEvidence=false;note(done);});
            },"farm-evidence-export").start();return;
        }
        if(code==43){
            if(result==RESULT_OK&&data!=null&&data.getData()!=null){
                boolean written=false;
                try{
                    String prepared;
                    try(java.io.InputStream in=new android.util.AtomicFile(preparedBackup()).openRead()){prepared=readBackup(in);}
                    verifiedBackup(prepared);
                    try(java.io.OutputStream out=getContentResolver().openOutputStream(data.getData(),"wt")){if(out==null)throw new java.io.IOException();out.write(prepared.getBytes(java.nio.charset.StandardCharsets.UTF_8));}
                    written=true;
                    String verified=readBackup(data.getData());if(!prepared.equals(verified))throw new java.io.IOException("Saved backup differs");verifiedBackup(verified);
                    new android.util.AtomicFile(preparedBackup()).delete();note("Complete helper backup saved and checked. Keep this file before replacing the helper.");
                }catch(Exception e){note(written?"Backup was written but could not be verified. Keep the existing helper and save again to another location.":"Backup could not be saved. Keep the existing helper and try again.");}
            }else new android.util.AtomicFile(preparedBackup()).delete();return;
        }
        if(code==44){if(!FamilyAccess.advanced()){note("Unlock Settings to restore.");return;}if(result==RESULT_OK&&data!=null&&data.getData()!=null)restoreBackup(data.getData());return;}
        if(code!=42||result!=RESULT_OK||data==null||data.getData()==null)return;
        android.net.Uri destination=data.getData();
        Toast.makeText(this,"Exporting APK files…",Toast.LENGTH_LONG).show();
        new Thread(()->{
            String message;
            try{
                android.content.pm.ApplicationInfo app=getPackageManager().getApplicationInfo(FarmTapService.GAME,0);
                java.util.ArrayList<String> paths=new java.util.ArrayList<>();paths.add(app.sourceDir);if(app.splitSourceDirs!=null)java.util.Collections.addAll(paths,app.splitSourceDirs);
                try(java.io.OutputStream output=getContentResolver().openOutputStream(destination,"wt")){
                    if(output==null)throw new java.io.IOException("Cannot open chosen file");
                    try(java.util.zip.ZipOutputStream zip=new java.util.zip.ZipOutputStream(output)){
                        byte[] buffer=new byte[65536];
                        for(int i=0;i<paths.size();i++){String filename=i==0?"base.apk":"split_"+i+"_"+new java.io.File(paths.get(i)).getName();zip.putNextEntry(new java.util.zip.ZipEntry(filename));
                            try(java.io.InputStream in=new java.io.FileInputStream(paths.get(i))){int n;while((n=in.read(buffer))!=-1)zip.write(buffer,0,n);}zip.closeEntry();}
                    }
                }
                message="Exported "+paths.size()+" APK files. Upload the ZIP for inspection.";
            }catch(Exception e){message="Export failed; Android may restrict APK access. Delete the incomplete ZIP if present.";}
            final String done=message;runOnUiThread(()->Toast.makeText(this,done,Toast.LENGTH_LONG).show());
        }).start();
    }
    @Override protected void onResume(){
        super.onResume();refreshFamily();
        if(backupPageReady&&!backupBusy)recoverInterruptedRestore();
        ReminderReceiver.deliverDue(this);refreshReminderStatus();reminderTicks=0;
        familyClock.removeCallbacks(familyTick);familyClock.postDelayed(familyTick,1000);
    }
    @Override protected void onPause(){familyClock.removeCallbacks(familyTick);super.onPause();}
    @Override protected void onDestroy(){ familyClock.removeCallbacksAndMessages(null);endBackupWork(false);if(web!=null){web.destroy();web=null;} super.onDestroy(); }
}
