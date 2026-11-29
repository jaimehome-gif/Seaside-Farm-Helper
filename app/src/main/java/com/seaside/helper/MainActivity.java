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
        title.setText("Seaside Farm Helper 2.2");
        title.setTextSize(20); title.setTextColor(Color.rgb(23,61,50));
        root.addView(title);
        TextView info = new TextView(this);
        info.setText("Open the game for seven saved routines. Choose Edit / Run to set up spots. Review the farm view and press the action twice to run. Never record purchase buttons. External automation may violate game rules.");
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
