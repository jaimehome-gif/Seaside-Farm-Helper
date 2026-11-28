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
    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(12, 12, 12, 0);
        root.setBackgroundColor(Color.rgb(237,243,237));
        TextView title = new TextView(this);
        title.setText("Seaside Farm Helper 2.0\nTap sequences + offline planner");
        title.setTextSize(20); title.setTextColor(Color.rgb(23,61,50));
        root.addView(title);
        TextView info = new TextView(this);
        info.setText("Optional Accessibility permission enables the floating tap controls. Record positions yourself; never record purchase or confirmation buttons. External automation may violate game rules. Disable the service anytime in Settings.");
        root.addView(info);
        Button settings = new Button(this); settings.setText("Open Accessibility settings");
        settings.setOnClickListener(v -> startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))); root.addView(settings);
        Button launch = new Button(this); launch.setText("Open Family Farm Seaside");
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
    @Override protected void onDestroy(){ if(web!=null){web.destroy();web=null;} super.onDestroy(); }
}
