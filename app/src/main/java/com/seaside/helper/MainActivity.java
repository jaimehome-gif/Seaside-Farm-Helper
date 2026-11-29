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
    private Button settingsButton;
    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(12, 12, 12, 0);
        root.setBackgroundColor(Color.rgb(237,243,237));
        TextView title = new TextView(this);
        title.setText("Seaside Farm Helper 2.5");
        title.setTextSize(20); title.setTextColor(Color.rgb(23,61,50));
        root.addView(title);
        TextView info = new TextView(this);
        info.setText("Choose Seaside, Island or Cloud on the game panel. Record routines in Edit mode, then review and press twice to run. Avoid purchase buttons. External automation may violate game rules.");
        root.addView(info);
        permissionStatus = new TextView(this); permissionStatus.setTextSize(14); root.addView(permissionStatus);
        settingsButton = new Button(this); settingsButton.setText("Enable tap controls");
        settingsButton.setOnClickListener(v -> startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))); root.addView(settingsButton);
        Button launch = new Button(this); launch.setText("OPEN GAME · FARM ROUTINES");
        launch.setOnClickListener(v -> {
            Intent game = getPackageManager().getLaunchIntentForPackage(FarmTapService.GAME);
            if (game == null) Toast.makeText(this,"Family Farm Seaside is not installed",Toast.LENGTH_LONG).show();
            else startActivity(game);
        }); root.addView(launch);
        Button names=new Button(this);names.setText("Name custom routines");
        names.setOnClickListener(v->{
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
        Button tools=new Button(this);tools.setText("Smart help · reminders · export game APKs");
        tools.setOnClickListener(v->new android.app.AlertDialog.Builder(this).setTitle("Farm tools").setItems(new String[]{"Smart view instructions","Set background reminder","Export installed game APKs"},(d,i)->{
            if(i==0)new android.app.AlertDialog.Builder(this).setTitle("Smart view — experimental").setMessage("Record the safe positions for one routine. With the game showing the correct ready items, tap Learn view. Smart on checks the learned appearance at each saved position. It stops on mismatches; it does not search the whole screen. Review all targets before replay. Some in-game dialogs cannot be detected.").setPositiveButton("OK",null).show();
            else if(i==1)reminderDialog();else chooseExport();
        }).show());root.addView(tools);
        web = new WebView(this);
        web.getSettings().setJavaScriptEnabled(true);
        web.getSettings().setDomStorageEnabled(true);
        web.getSettings().setAllowFileAccess(false);
        web.getSettings().setAllowContentAccess(false);
        web.getSettings().setBlockNetworkLoads(true);
        web.setWebViewClient(new WebViewClient(){
            @Override public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request){
                return !request.getUrl().toString().startsWith("file:///android_asset/helper.html");
            }
        });
        root.addView(web,new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,0,1));
        setContentView(root);
        web.loadUrl("file:///android_asset/helper.html");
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
                int id=(int)(System.currentTimeMillis()&0x7fffffff);
                Intent intent=new Intent(this,ReminderReceiver.class).putExtra("name",label).putExtra("id",id);
                android.app.PendingIntent pi=android.app.PendingIntent.getBroadcast(this,id,intent,android.app.PendingIntent.FLAG_IMMUTABLE|android.app.PendingIntent.FLAG_UPDATE_CURRENT);
                android.app.AlarmManager am=(android.app.AlarmManager)getSystemService(ALARM_SERVICE);
                am.setAndAllowWhileIdle(android.app.AlarmManager.ELAPSED_REALTIME_WAKEUP,android.os.SystemClock.elapsedRealtime()+minutes*60000L,pi);
                Toast.makeText(this,"Reminder scheduled. Android may delay delivery; reboot clears it.",Toast.LENGTH_LONG).show();
            }catch(Exception e){Toast.makeText(this,"Enter a name and 1–10080 minutes",Toast.LENGTH_LONG).show();}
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
        super.onResume();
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
    @Override protected void onDestroy(){ if(web!=null){web.destroy();web=null;} super.onDestroy(); }
}
