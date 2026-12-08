package com.atlas.guard;
import android.app.Activity;
import android.os.Bundle;
import android.net.Uri;
import android.webkit.*;
import android.widget.*;
import java.io.ByteArrayInputStream;
import java.util.Locale;
public class VideoActivity extends Activity{
 private WebView web;
 private final android.os.Handler timer=new android.os.Handler(android.os.Looper.getMainLooper());
 private static final String SCRIPT="(function(){if(!document.getElementById('atlas-filter')){let s=document.createElement('style');s.id='atlas-filter';s.textContent='ytd-display-ad-renderer,ytd-promoted-sparkles-web-renderer,ytd-ad-slot-renderer,ytm-promoted-sparkles-web-renderer,ytm-companion-ad-renderer,.video-ads .ytp-ad-overlay-container,.ytp-ad-image-overlay{display:none!important}';(document.head||document.documentElement).appendChild(s)}document.querySelectorAll('.ytp-ad-skip-button,.ytp-ad-skip-button-modern,.ytp-skip-ad-button').forEach(b=>{if(b.getClientRects().length&&!b.disabled)b.click()});let p=document.querySelector('.html5-video-player.ad-showing');if(p){let v=p.querySelector('video');if(v&&Number.isFinite(v.duration)&&v.duration>0&&v.currentTime<v.duration-.25){try{v.currentTime=v.duration-.1}catch(e){}}}})();";
 private final Runnable filter=new Runnable(){public void run(){if(web!=null&&allowed(Uri.parse(web.getUrl()==null?"":web.getUrl())))web.evaluateJavascript(SCRIPT,null);timer.postDelayed(this,750);}};
 static boolean allowed(Uri u){String h=u.getHost();return "https".equalsIgnoreCase(u.getScheme())&&h!=null&&(h.equalsIgnoreCase("youtube.com")||h.toLowerCase(Locale.ROOT).endsWith(".youtube.com"));}
 @Override public void onCreate(Bundle b){super.onCreate(b);LinearLayout l=new LinearLayout(this);l.setOrientation(1);TextView t=new TextView(this);t.setText("YouTube experimental • sem login • bloqueio não garantido");t.setPadding(16,28,16,8);l.addView(t);Button home=new Button(this);home.setText("Página inicial do YouTube");l.addView(home);Button back=new Button(this);back.setText("Voltar ao menu principal");back.setOnClickListener(v->finish());l.addView(back);
 web=new WebView(this);l.addView(web,new LinearLayout.LayoutParams(-1,0,1));setContentView(l);
 WebSettings s=web.getSettings();s.setJavaScriptEnabled(true);s.setDomStorageEnabled(true);s.setAllowFileAccess(false);s.setAllowContentAccess(false);s.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);s.setSafeBrowsingEnabled(true);s.setJavaScriptCanOpenWindowsAutomatically(false);s.setMediaPlaybackRequiresUserGesture(true);CookieManager.getInstance().setAcceptThirdPartyCookies(web,false);
 web.setWebViewClient(new WebViewClient(){
  @Override public boolean shouldOverrideUrlLoading(WebView w,WebResourceRequest r){return r.isForMainFrame()&&!allowed(r.getUrl());}
  @Override public WebResourceResponse shouldInterceptRequest(WebView w,WebResourceRequest r){if(Blocklist.match(r.getUrl().getHost()))return new WebResourceResponse("text/plain","UTF-8",new ByteArrayInputStream(new byte[0]));return null;}
  @Override public void onReceivedError(WebView w,WebResourceRequest r,WebResourceError e){if(r.isForMainFrame())Diagnostics.add("WEBVIEW ERRO "+Diagnostics.name(r.getUrl().getHost())+" código="+e.getErrorCode()+" "+e.getDescription());}
  @Override public void onPageFinished(WebView w,String u){if(allowed(Uri.parse(u)))w.evaluateJavascript(SCRIPT,null);}
 });web.setWebChromeClient(new WebChromeClient());home.setOnClickListener(v->web.loadUrl("https://m.youtube.com/"));web.loadUrl("https://m.youtube.com/");
 }
 @Override protected void onResume(){super.onResume();timer.removeCallbacks(filter);timer.post(filter);if(web!=null)web.onResume();}
 @Override protected void onPause(){timer.removeCallbacks(filter);if(web!=null)web.onPause();super.onPause();}
 @Override public void onBackPressed(){if(web!=null&&web.canGoBack())web.goBack();else super.onBackPressed();}
 @Override protected void onDestroy(){timer.removeCallbacks(filter);if(web!=null){web.stopLoading();web.destroy();web=null;}super.onDestroy();}
}
