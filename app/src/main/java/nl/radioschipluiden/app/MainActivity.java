package nl.radioschipluiden.app;
import android.app.Activity;
import android.os.Bundle;
import android.webkit.*;
import android.view.View;
import android.graphics.Color;
import android.content.Intent;
import android.net.Uri;
public class MainActivity extends Activity {
 WebView web;
 @Override public void onCreate(Bundle b) { super.onCreate(b);
 getWindow().setStatusBarColor(Color.rgb(20,36,58)); getWindow().setNavigationBarColor(Color.rgb(20,36,58));
 setupWeb(); }
 private void setupWeb(){web=new WebView(this); web.setBackgroundColor(Color.rgb(20,36,58)); setContentView(web);
 WebSettings s=web.getSettings(); s.setJavaScriptEnabled(true); s.setDomStorageEnabled(true); s.setMediaPlaybackRequiresUserGesture(true); s.setCacheMode(WebSettings.LOAD_NO_CACHE); s.setAllowFileAccess(false); s.setAllowContentAccess(false); s.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
 web.setWebViewClient(new WebViewClient(){ @Override public boolean onRenderProcessGone(WebView w,RenderProcessGoneDetail detail){if(android.os.Build.VERSION.SDK_INT>=26){if(w==web){setContentView(new android.widget.FrameLayout(MainActivity.this));w.destroy();setupWeb();}return true;}return false;}
 @Override public boolean shouldOverrideUrlLoading(WebView w, WebResourceRequest q){ if(!q.isForMainFrame())return false; Uri u=q.getUrl(); String h=u.getHost(); if("https".equals(u.getScheme())&&("radioschipluiden.nl".equalsIgnoreCase(h)||"www.radioschipluiden.nl".equalsIgnoreCase(h)))return false; if("https".equals(u.getScheme())||"http".equals(u.getScheme()))try{startActivity(new Intent(Intent.ACTION_VIEW,u));}catch(Exception ignored){} return true; }});
 web.setWebChromeClient(new WebChromeClient()); web.loadUrl("https://radioschipluiden.nl/");
 }
 @Override public void onBackPressed(){if(web.canGoBack())web.goBack();else super.onBackPressed();}
 @Override protected void onDestroy(){web.destroy();super.onDestroy();}
}