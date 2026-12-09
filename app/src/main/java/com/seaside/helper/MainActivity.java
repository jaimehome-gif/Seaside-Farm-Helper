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
    private Button settingsButton, grownUpButton, approveButton, namesButton, toolsButton;
    private TextView setupInfo;
    private boolean lastAdvanced=false;
    private final android.os.Handler familyClock=new android.os.Handler(android.os.Looper.getMainLooper());
    private final Runnable familyTick=new Runnable(){public void run(){if(lastAdvanced!=FamilyAccess.advanced())refreshFamily();familyClock.postDelayed(this,1000);}};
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
        title.setText("My Farm Helper 3.44");
        title.setTextSize(20); title.setTextColor(Color.rgb(23,61,50));
        root.addView(title);
        TextView info = new TextView(this);setupInfo=info;
        info.setText("Open the game and tap Farm all. Experimental automatic mode uses verified game controls, including explicitly free stocked jobs. Tap Free rewards for earned resources first. Exchanges and gift codes require manual review. STOP ends the session. Purchases are excluded. External automation may violate game rules.");
        root.addView(info);
        permissionStatus = new TextView(this); permissionStatus.setTextSize(14); root.addView(permissionStatus);
        settingsButton = new Button(this); settingsButton.setText("Enable tap controls");
        settingsButton.setOnClickListener(v -> new android.app.AlertDialog.Builder(this).setTitle("Android permission").setMessage("Android requires you to enable Farm Helper accessibility yourself. This lets the helper read the game screen and perform separately configured farming actions. You can turn it off at any time.").setNegativeButton("Cancel",null).setPositiveButton("Open Android settings",(d,w)->startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))).show()); root.addView(settingsButton);
        Button launch = new Button(this); launch.setText("Play game");launch.setTextSize(19);launch.setMinimumHeight((int)(56*getResources().getDisplayMetrics().density));
        launch.setOnClickListener(v -> {
            Intent game = getPackageManager().getLaunchIntentForPackage(FarmTapService.GAME);
            if (game == null) Toast.makeText(this,"Family Farm Seaside is not installed",Toast.LENGTH_LONG).show();
            else startActivity(game);
        }); root.addView(launch);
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
            if(i==0)new android.app.AlertDialog.Builder(this).setTitle("Smart view — experimental").setMessage("Unlock Settings first. Open the game, then Setup on the compact panel. Record safe positions for one routine. With the game showing the correct ready items, tap Learn view. Smart mode is on by default. Old pre-3.0 visual samples must be learned again. Use Record many in Setup to select several ready spots and learn their appearance in one operation. Ready run checks the selected routine; Ready farm checks saved Harvest and Collect spots together. Review the matching count and press again within five seconds to run one checked pass. A changed screen stops the pass. For Auto Farm, record Harvest and Collect spots. Optionally record already-stocked, single-tap Plant, Feed or Restock actions and enable the desired combination using Auto production in Setup. Production is off by default; an unconfirmed production action stops the run. Never train purchase controls. Then Train Auto with two fixed, textured background landmarks away from the targets and controls. Choose one or three passes in Setup, then press AUTO twice. The first AUTO press checks both landmarks and counts matching targets. Confirm with AUTO again. It checks every target before and after tapping, skips unmatched spots, never retries an attempted spot in the same session, and stops after five minutes or an empty pass. A visual change is not proof of a successful harvest or reward. Keep the game visible and supervise. On a mission screen, grown-ups can open Setup > Read missions, then return to the helper and choose Farm tools > Approve mission help. Read missions combines Android accessibility labels and local Latin screenshot text recognition. Recognition can be wrong. Label item binds a learned routine to one exact item; changed spots or samples require a fresh label. Optionally teach exactly one Open missions button in the farm view and one Close missions button in the mission view, then enable navigation in the mission approval. Starting on the mission view rereads the approved goal and only closes a visually matching button. The helper checks the farm and button before opening it, then reads the mission progress twice; both readings must agree. If the screen differs it stops. If unavailable, enter the mission manually. Mission help runs only the approved trained routine, with a capped number of taps; it can read matching visible mission progress, but cannot independently verify server rewards. Grown-ups can also use Mission setup to select a dedicated routine: record and learn safe task actions on the current mission screen, then use Run twice for one ordered pass. No automatic navigation, purchasing or reward claiming. Check actual progress in the game. Smart on checks learned spots before replay. Scan compares up to eight learned ready appearances at the current zoom and ranks candidates. Review every candidate before saving. The mission reader can associate a written objective such as Harvest 6 Corn with a unique matching progress counter to its right. Icon-only tasks and missing or ambiguous progress still require manual review. Read screen distinguishes visible order, kitchen, fishing, store and event panels and reports readable stock/count fields without making purchases, delivering items or claiming rewards. Known non-mission panels are excluded from mission recognition. In Kitchen or Helicopter Order panels, Teach icon saves a small locally labelled example. Read screen reports possible named shortages for matching icons above counters. Teach examples on that same panel type and zoom, review the result, and clear mistaken labels with Clear icons. This feature does not tap game controls or submit orders. Review lets you choose correct candidates and save them without tapping the game. Record swipe saves one drag per farm; use Swipe twice to replay with Smart off. Rotating preserves saved layouts. Dismiss the preview before recording or running. Review all targets before replay. Some in-game dialogs cannot be detected.").setPositiveButton("OK",null).show();
            else if(i==1)reminderDialog();else if(i==2)chooseExport();else if(i==3)exportBackup();else if(i==4)chooseRestore();else if(i==5)showDiagnostic();else if(i==6)updateDialog();else if(i==7)manageReminders();else if(i==8)chooseMissionHelp();else chooseCoinJob();
        }).show();});root.addView(tools);
        web = new WebView(this);
        web.getSettings().setJavaScriptEnabled(true);
        web.getSettings().setDomStorageEnabled(true);
        web.getSettings().setAllowFileAccess(false);
        web.getSettings().setAllowContentAccess(false);
        web.getSettings().setBlockNetworkLoads(true);
        web.setWebViewClient(new WebViewClient(){
            @Override public void onPageFinished(WebView view,String url){refreshFamily();}
            @Override public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request){
                return !request.getUrl().toString().startsWith("file:///android_asset/helper.html");
            }
        });
        root.addView(web,new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,0,1));
        setContentView(root);root.requestApplyInsets();
        web.loadUrl("file:///android_asset/helper.html");refreshFamily();familyClock.postDelayed(familyTick,1000);
    }
    private void refreshFamily(){
        boolean advanced=FamilyAccess.advanced();lastAdvanced=advanced;
        if(grownUpButton==null)return;
        grownUpButton.setText(advanced?"Lock Settings":"Settings");
        int visibility=advanced?android.view.View.VISIBLE:android.view.View.GONE;
        for(android.view.View v:new android.view.View[]{setupInfo,approveButton,namesButton,toolsButton})if(v!=null)v.setVisibility(visibility);
        boolean enabled=tapServiceEnabled();settingsButton.setVisibility(advanced||!enabled?android.view.View.VISIBLE:android.view.View.GONE);permissionStatus.setVisibility(advanced||!enabled?android.view.View.VISIBLE:android.view.View.GONE);
        if(web!=null)web.evaluateJavascript("if(typeof setFamilyView==='function')setFamilyView("+(!advanced)+")",null);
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
        if(!tapServiceEnabled()){note("Enable tap controls and train the farm first.");return;}
        LinearLayout fields=new LinearLayout(this);fields.setOrientation(LinearLayout.VERTICAL);fields.setPadding(24,8,24,8);
        TextView text=new TextView(this);text.setText("Choose a farm and optionally approve all trained, already-stocked jobs in one go. Harvest and Collect are included. Auto farm prioritises ready targets across the approved job types. Stay nearby; no purchases or reward claiming. Visual checks are not proof of success.");fields.addView(text);
        Spinner farm=new Spinner(this);farm.setAdapter(new ArrayAdapter<String>(this,android.R.layout.simple_spinner_dropdown_item,new String[]{"Seaside","Island","Cloud"}));fields.addView(farm);
        CheckBox plant=new CheckBox(this),feed=new CheckBox(this),restock=new CheckBox(this);
        plant.setText("Plant saved crops");feed.setText("Feed animals");restock.setText("Restock machines");CheckBox all=new CheckBox(this);all.setText("All trained farm jobs (already-stocked only)");fields.addView(all);fields.addView(plant);fields.addView(feed);fields.addView(restock);all.setOnCheckedChangeListener((button,checked)->{plant.setChecked(checked);feed.setChecked(checked);restock.setChecked(checked);});
        CheckBox quick=new CheckBox(this);quick.setText("Remember Auto farm for harvest and collection only");quick.setChecked(FamilyAccess.quickConfigured(this));fields.addView(quick);
        new android.app.AlertDialog.Builder(this).setTitle("Farm setup")
          .setView(fields).setNegativeButton("Cancel",null).setPositiveButton("Approve and open game",(d,w)->{
            Intent game=getPackageManager().getLaunchIntentForPackage(FarmTapService.GAME);
            if(game==null){note("Family Farm Seaside is not installed.");return;}
            int mask=(plant.isChecked()?1:0)|(feed.isChecked()?2:0)|(restock.isChecked()?4:0);
            if(!FamilyAccess.configureQuick(this,farm.getSelectedItemPosition(),quick.isChecked())){note("Train Harvest or Collect and two farm landmarks first, or turn off Remember Auto farm.");return;}
            if(!FamilyAccess.approveHelp(mask,farm.getSelectedItemPosition())){note("Unlock Settings again.");return;}
            refreshFamily();startActivity(game);
          }).show();
    }
    private String pendingBackup;
    private static final String[] BACKUP_KEYS={"seaside-helper-v1","seaside-resource-plans-v1","seaside-official-bonus-guide-v1","seaside-extra-checks-v1","seaside-daily-v3","seaside-cloud-unlocks-v1","seaside-rates-v1","seaside-game-file-checks-v1","seaside-blueprints-v1","seaside-chain-v1","seaside-claim-board-v1","seaside-cycle-plans-v1","seaside-missions-v1","seaside-money-v1"};
    private static final String[] PROFILE_PREFIX={"","Island_","Cloud_"};
    private static final int MAX_BACKUP=2*1024*1024;
    private void note(String text){Toast.makeText(this,text,Toast.LENGTH_LONG).show();}
    private boolean tapServiceEnabled(){
        android.view.accessibility.AccessibilityManager m=(android.view.accessibility.AccessibilityManager)getSystemService(ACCESSIBILITY_SERVICE);
        if(m!=null)for(android.accessibilityservice.AccessibilityServiceInfo i:m.getEnabledAccessibilityServiceList(android.accessibilityservice.AccessibilityServiceInfo.FEEDBACK_ALL_MASK)){
            android.content.pm.ServiceInfo si=i.getResolveInfo().serviceInfo;
            if(si!=null&&getPackageName().equals(si.packageName)&&FarmTapService.class.getName().equals(si.name))return true;
        }return false;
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
        dialog.show();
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
        caption.setText(p.getString("plotName","Crop")+" · "+time+"\nBefore tap (left)     After tap (right)\n"+
            (p.getBoolean("plotChanged",false)?"The plot changed. Check your inventory.":"A harvest change was not confirmed."));
        body.addView(caption);
        ImageView image=new ImageView(this);image.setImageBitmap(bitmap);image.setAdjustViewBounds(true);
        image.setScaleType(ImageView.ScaleType.FIT_CENTER);body.addView(image,new LinearLayout.LayoutParams(-1,(int)(140*getResources().getDisplayMetrics().density)));
        android.app.AlertDialog.Builder dialog=new android.app.AlertDialog.Builder(this).setTitle("Last comparable harvest").setView(body)
            .setPositiveButton("Done",null);
        if(FamilyAccess.advanced())dialog.setNeutralButton("Clear pictures",(dlg,which)->{
            if(FamilyAccess.advanced())p.edit().remove("plotPair").remove("plotName").remove("plotAt").remove("plotChanged").apply();
        });
        android.app.AlertDialog shown=dialog.show();
        shown.setOnDismissListener(dlg->{image.setImageDrawable(null);bitmap.recycle();});
    }
    private void exportBackup(){
        if(web==null)return;
        org.json.JSONArray keys=new org.json.JSONArray(java.util.Arrays.asList(BACKUP_KEYS));
        web.evaluateJavascript("(function(){var o={};"+keys.toString()+".forEach(function(k){var v=localStorage.getItem(k);if(v!==null)o[k]=v;});return JSON.stringify(o);})()",value->{
            try{
                Object raw=new org.json.JSONTokener(value).nextValue();if(!(raw instanceof String))throw new IllegalArgumentException();
                org.json.JSONObject planner=new org.json.JSONObject((String)raw),backup=new org.json.JSONObject(),routines=new org.json.JSONObject(),labels=new org.json.JSONObject();
                android.content.SharedPreferences prefs=getSharedPreferences("farm-routines-v1",MODE_PRIVATE),names=getSharedPreferences("farm-custom-labels",MODE_PRIVATE);
                for(String prefix:PROFILE_PREFIX)if(prefs.contains(prefix+"points")){
                    org.json.JSONObject profile=new org.json.JSONObject();
                    profile.put("points",new org.json.JSONArray(prefs.getString(prefix+"points","[]")));
                    for(String k:new String[]{"rotation","width","height"})profile.put(k,prefs.getInt(prefix+k,-1));
                    profile.put("swipe",new org.json.JSONArray(prefs.getString(prefix+"swipe","[]"))).put("swipeDuration",prefs.getLong(prefix+"swipeDuration",450));
                    routines.put(prefix.isEmpty()?"Seaside":prefix.substring(0,prefix.length()-1),profile);
                }
                for(int i:new int[]{8,9})labels.put("slot"+i,names.getString("slot"+i,"Custom "+(i-7)));
                backup.put("format","seaside-helper-backup-1").put("planner",planner).put("routines",routines).put("labels",labels);
                pendingBackup=backup.toString();if(pendingBackup.getBytes(java.nio.charset.StandardCharsets.UTF_8).length>MAX_BACKUP){pendingBackup=null;note("Backup is too large");return;}
                startActivityForResult(new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("application/json").putExtra(Intent.EXTRA_TITLE,"Farm-Helper-backup.json"),43);
            }catch(Exception e){note("Could not collect helper backup");}
        });
    }
    private void chooseRestore(){
        if(tapServiceEnabled()){note("Disable the Farm Helper accessibility service before restoring. Re-enable it afterwards.");return;}
        new android.app.AlertDialog.Builder(this).setTitle("Restore helper backup").setMessage("Restore replaces saved helper plans, routine locations and custom names. Visual samples are cleared for safety, and notifications are not restored. Only use your own trusted backup. It does not restore your Family Farm account.").setNegativeButton("Cancel",null).setPositiveButton("Choose backup",(d,w)->startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("application/json"),44)).show();
    }
    private String readBackup(android.net.Uri uri)throws Exception{
        try(java.io.InputStream in=getContentResolver().openInputStream(uri);java.io.ByteArrayOutputStream out=new java.io.ByteArrayOutputStream()){
            if(in==null)throw new java.io.IOException();byte[] buf=new byte[8192];int n;while((n=in.read(buf))!=-1){if(out.size()+n>MAX_BACKUP)throw new java.io.IOException("Too large");out.write(buf,0,n);}return out.toString("UTF-8");
        }
    }
    private void restoreBackup(android.net.Uri uri){
        if(tapServiceEnabled()){note("Disable tap controls before restoring");return;}
        try{
            org.json.JSONObject b=new org.json.JSONObject(readBackup(uri));
            if(!"seaside-helper-backup-1".equals(b.optString("format")))throw new IllegalArgumentException();
            org.json.JSONObject planner=b.getJSONObject("planner"),routines=b.getJSONObject("routines"),labels=b.getJSONObject("labels"),checked=new org.json.JSONObject();
            for(String key:BACKUP_KEYS)if(planner.has(key)){
                String data=planner.getString(key);Object parsed=new org.json.JSONTokener(data).nextValue();
                if(!(parsed instanceof org.json.JSONObject)&&!(parsed instanceof org.json.JSONArray))throw new IllegalArgumentException();
                if(key.equals("seaside-helper-v1")){
                    if(!(parsed instanceof org.json.JSONObject))throw new IllegalArgumentException();
                    for(String field:new String[]{"timers","profits","stock","tasks"})((org.json.JSONObject)parsed).getJSONArray(field);
                }
                checked.put(key,data);
            }
            android.content.SharedPreferences.Editor edit=getSharedPreferences("farm-routines-v1",MODE_PRIVATE).edit().clear();
            for(String prefix:PROFILE_PREFIX){
                String profile=prefix.isEmpty()?"Seaside":prefix.substring(0,prefix.length()-1);
                if(!routines.has(profile))continue;
                org.json.JSONObject p=routines.getJSONObject(profile);int rotation=p.getInt("rotation"),width=p.getInt("width"),height=p.getInt("height");org.json.JSONArray outer=p.getJSONArray("points");
                if(outer.length()>15)throw new IllegalArgumentException();
                boolean empty=true;
                for(int i=0;i<outer.length();i++){org.json.JSONArray a=outer.getJSONArray(i);if(a.length()>50)throw new IllegalArgumentException();
                    for(int j=0;j<a.length();j++){empty=false;org.json.JSONArray pt=a.getJSONArray(j);if(pt.length()!=2)throw new IllegalArgumentException();double x=pt.getDouble(0),y=pt.getDouble(1);if(!Double.isFinite(x)||!Double.isFinite(y)||x<0||y<0||x>=width||y>=height)throw new IllegalArgumentException();}
                }
                org.json.JSONArray swipe=p.optJSONArray("swipe");if(swipe==null)swipe=new org.json.JSONArray();
                if(swipe.length()>80||swipe.length()==1)throw new IllegalArgumentException();
                long duration=p.optLong("swipeDuration",450);if(duration<200||duration>2000)throw new IllegalArgumentException();
                for(int j=0;j<swipe.length();j++){empty=false;org.json.JSONArray pt=swipe.getJSONArray(j);if(pt.length()!=2)throw new IllegalArgumentException();double x=pt.getDouble(0),y=pt.getDouble(1);if(!Double.isFinite(x)||!Double.isFinite(y)||x<0||y<0||x>=width||y>=height)throw new IllegalArgumentException();}
                if(empty)continue;
                if(rotation<0||rotation>3||width<1||height<1||width>10000||height>10000)throw new IllegalArgumentException();
                edit.putString(prefix+"points",outer.toString()).putInt(prefix+"rotation",rotation).putInt(prefix+"width",width).putInt(prefix+"height",height).putString(prefix+"swipe",swipe.toString()).putLong(prefix+"swipeDuration",duration);
            }
            android.content.SharedPreferences.Editor names=getSharedPreferences("farm-custom-labels",MODE_PRIVATE).edit().clear();
            for(int i:new int[]{8,9}){String v=labels.optString("slot"+i,"Custom "+(i-7));if(v.length()>18)throw new IllegalArgumentException();names.putString("slot"+i,v);}
            if(web==null)throw new IllegalStateException();
            String script="(function(){try{var data=JSON.parse("+org.json.JSONObject.quote(checked.toString())+");var keys="+new org.json.JSONArray(java.util.Arrays.asList(BACKUP_KEYS)).toString()+";var old={};keys.forEach(function(k){old[k]=localStorage.getItem(k);});try{keys.forEach(function(k){if(Object.prototype.hasOwnProperty.call(data,k))localStorage.setItem(k,data[k]);else localStorage.removeItem(k);});return true;}catch(e){keys.forEach(function(k){if(old[k]===null)localStorage.removeItem(k);else localStorage.setItem(k,old[k]);});return false;}}catch(e){return false;}})()";
            web.evaluateJavascript(script,result->{if(!"true".equals(result)){note("Planner restore failed; routine backup not applied.");return;}edit.apply();names.apply();web.reload();note("Helper backup restored. Re-enable tap controls and learn views again.");});
        }catch(Exception e){note("Invalid or oversized backup; no restore applied.");}
    }
    private void updateDialog(){
        new android.app.AlertDialog.Builder(this).setTitle("Farm Helper 3.14 — updates").setMessage("Open the official project build page in your browser. Download the latest successful build artifact, extract the ZIP and install the APK. Export a helper backup first. Debug signatures can differ between builds; do not uninstall your existing helper until your backup is saved.").setNegativeButton("Close",null).setPositiveButton("Open builds",(d,w)->{
            try{startActivity(new Intent(Intent.ACTION_VIEW,android.net.Uri.parse("https://github.com/jaimehome-gif/Seaside-Farm-Helper/actions")));}catch(Exception e){note("No browser available.");}
        }).show();
    }
    private void manageReminders(){
        java.util.ArrayList<ReminderReceiver.Entry> list=ReminderReceiver.entries(this);
        if(list.isEmpty()){note("No saved pending reminders.");return;}
        String[] rows=new String[list.size()];for(int i=0;i<rows.length;i++){ReminderReceiver.Entry e=list.get(i);rows[i]=e.name+" — "+java.text.DateFormat.getDateTimeInstance().format(new java.util.Date(e.due));}
        new android.app.AlertDialog.Builder(this).setTitle("Pending reminders (tap to cancel)").setItems(rows,(d,i)->{
            ReminderReceiver.Entry entry=list.get(i);
            new android.app.AlertDialog.Builder(this).setTitle("Cancel reminder?").setMessage(entry.name).setNegativeButton("Keep",null).setPositiveButton("Cancel reminder",(x,y)->{ReminderReceiver.cancel(this,entry.id);note("Reminder cancelled");}).show();
        }).setNegativeButton("Close",null).show();
    }
    private void reminderDialog(){
        if(android.os.Build.VERSION.SDK_INT>=33&&checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)!=android.content.pm.PackageManager.PERMISSION_GRANTED){
            requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS},41);return;
        }
        android.app.NotificationManager manager=(android.app.NotificationManager)getSystemService(NOTIFICATION_SERVICE);
        if(!manager.areNotificationsEnabled()){Toast.makeText(this,"Enable notifications in Android app settings",Toast.LENGTH_LONG).show();return;}
        LinearLayout fields=new LinearLayout(this);fields.setOrientation(LinearLayout.VERTICAL);fields.setPadding(24,8,24,8);
        EditText name=new EditText(this),mins=new EditText(this);name.setHint("Farm task name");name.setSingleLine();name.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(100)});mins.setHint("Minutes until ready");mins.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);mins.setText("30");fields.addView(name);fields.addView(mins);
        new android.app.AlertDialog.Builder(this).setTitle("Notify me when ready").setView(fields).setNegativeButton("Cancel",null).setPositiveButton("Schedule",(d,w)->{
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
        if(code==43){
            if(result==RESULT_OK&&data!=null&&data.getData()!=null&&pendingBackup!=null){
                try(java.io.OutputStream out=getContentResolver().openOutputStream(data.getData(),"wt")){if(out==null)throw new java.io.IOException();out.write(pendingBackup.getBytes(java.nio.charset.StandardCharsets.UTF_8));note("Helper backup saved.");}catch(Exception e){note("Backup could not be saved.");}
            }pendingBackup=null;return;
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
        if(permissionStatus==null)return;
        android.view.accessibility.AccessibilityManager manager=(android.view.accessibility.AccessibilityManager)getSystemService(ACCESSIBILITY_SERVICE);
        boolean enabled=false;
        if(manager!=null)for(android.accessibilityservice.AccessibilityServiceInfo info:manager.getEnabledAccessibilityServiceList(android.accessibilityservice.AccessibilityServiceInfo.FEEDBACK_ALL_MASK)){
            android.content.pm.ServiceInfo service=info.getResolveInfo().serviceInfo;
            if(service!=null&&getPackageName().equals(service.packageName)&&FarmTapService.class.getName().equals(service.name)){enabled=true;break;}
        }
        permissionStatus.setText(enabled?"Tap controls: enabled":"Tap controls: not enabled — planner still works");
        permissionStatus.setTextColor(enabled?Color.rgb(22,105,55):Color.rgb(135,70,20));
        settingsButton.setText(enabled?"Manage tap permission":"Enable tap controls");
    }
    @Override protected void onDestroy(){ familyClock.removeCallbacksAndMessages(null);if(web!=null){web.destroy();web=null;} super.onDestroy(); }
}
