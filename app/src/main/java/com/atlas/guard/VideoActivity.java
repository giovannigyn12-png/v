package com.atlas.guard;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.*;
import android.util.Rational;
import android.view.*;
import android.webkit.*;
import android.widget.*;
import java.io.ByteArrayInputStream;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicLong;

public class VideoActivity extends Activity {
 private WebView web; private LinearLayout chrome,root; private TextView info;
 private String service,home,name,pkg; private boolean background=true,pipSupported; private View full;private WebChromeClient.CustomViewCallback fullCallback;private boolean registered=false; private String pipAction;
 private final BroadcastReceiver remote=new BroadcastReceiver(){@Override public void onReceive(Context c,Intent i){if(!pipAction.equals(i.getAction())||web==null)return;String cmd=i.getStringExtra("cmd");if("play".equals(cmd)||"pause".equals(cmd)||"back".equals(cmd))mediaCommand(cmd);}};
 private void mediaCommand(String cmd){if(web==null)return;String js="(function(){let a=[...document.querySelectorAll('video,audio')];let v=a.find(x=>!x.paused)||a.find(x=>x.readyState>0)||a[0];if(!v)return false;try{"+("play".equals(cmd)?"v.play().catch(()=>{});":"pause".equals(cmd)?"v.pause();":"v.currentTime=Math.max(0,v.currentTime-10);")+"return true}catch(e){return false}})()";web.evaluateJavascript(js,x->{if("false".equals(x))toast("O site não disponibilizou um player HTML ativo");});}
 private PictureInPictureParams params(){java.util.ArrayList<RemoteAction> a=new java.util.ArrayList<>();a.add(remoteAction(android.R.drawable.ic_media_play,"Reproduzir","play",101));a.add(remoteAction(android.R.drawable.ic_media_pause,"Pausar","pause",102));a.add(remoteAction(android.R.drawable.ic_media_rew,"Voltar 10 segundos","back",103));return new PictureInPictureParams.Builder().setAspectRatio(new Rational(16,9)).setActions(a).build();}
 private RemoteAction remoteAction(int icon,String title,String cmd,int id){Intent i=new Intent(pipAction).setPackage(getPackageName()).putExtra("cmd",cmd);return new RemoteAction(android.graphics.drawable.Icon.createWithResource(this,icon),title,title,PendingIntent.getBroadcast(this,id,i,PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT));}
 private final Handler timer=new Handler(Looper.getMainLooper());private final AtomicLong filtered=new AtomicLong();
 private static final int BG=0xff061121,CYAN=0xff21dbf4,WHITE=0xffeff8ff,MUTED=0xff9fb6cc;
 private static final String SCRIPT="(function(){if(!document.getElementById('atlas-filter')){let s=document.createElement('style');s.id='atlas-filter';s.textContent='ytd-display-ad-renderer,ytd-promoted-sparkles-web-renderer,ytd-ad-slot-renderer,ytm-promoted-sparkles-web-renderer,ytm-companion-ad-renderer,.video-ads .ytp-ad-overlay-container,.ytp-ad-image-overlay{display:none!important}';(document.head||document.documentElement).appendChild(s)}document.querySelectorAll('.ytp-ad-skip-button,.ytp-ad-skip-button-modern,.ytp-skip-ad-button').forEach(b=>{if(b.getClientRects().length&&!b.disabled)b.click()});let p=document.querySelector('.html5-video-player.ad-showing');if(p){let v=p.querySelector('video');if(v&&Number.isFinite(v.duration)&&v.duration>0&&v.currentTime<v.duration-.25){try{v.currentTime=v.duration-.1}catch(e){}}}})();";
 private final Runnable tick=new Runnable(){public void run(){if(web==null)return;String url=web.getUrl();if(url!=null&&allowed(Uri.parse(url))&&!service.equals("spotify"))web.evaluateJavascript(SCRIPT,null);web.evaluateJavascript("(function(){let a=[...document.querySelectorAll('video,audio')];return a.length===0?0:a.some(v=>!v.paused&&!v.ended)?2:1})()",v->{if(info!=null)info.setText(("2".equals(v)?"Reproduzindo":"1".equals(v)?"Player pausado":"Aguardando mídia")+" • "+filtered.get()+" requisições filtradas");});timer.postDelayed(this,1000);}};
 private int dp(int n){return (int)(n*getResources().getDisplayMetrics().density+.5f);}
 private boolean hostIs(String h,String d){return h.equals(d)||h.endsWith("."+d);}
 private boolean allowed(Uri u){String h=u.getHost();if(h==null||!"https".equalsIgnoreCase(u.getScheme()))return false;h=h.toLowerCase(Locale.ROOT);if(Blocklist.match(h))return false;return service.equals("spotify")?hostIs(h,"spotify.com"):hostIs(h,"youtube.com");}
 private TextView label(String s,int size,int color){TextView t=new TextView(this);t.setText(s);t.setTextColor(color);t.setTextSize(size);t.setPadding(dp(10),dp(6),dp(10),dp(6));return t;}
 private Button b(String text,View.OnClickListener f){Button b=new Button(this);b.setText(text);b.setTextColor(WHITE);b.setTextSize(12);b.setAllCaps(false);b.setMinHeight(dp(44));GradientDrawable g=new GradientDrawable();g.setColor(0xff12334b);g.setCornerRadius(dp(10));g.setStroke(dp(1),0xff254761);b.setBackground(g);b.setOnClickListener(f);return b;}
 private void addButton(LinearLayout row,String s,View.OnClickListener f){LinearLayout.LayoutParams a=new LinearLayout.LayoutParams(0,-2,1);a.setMargins(dp(3),dp(2),dp(3),dp(2));row.addView(b(s,f),a);}
 @Override public void onCreate(Bundle state){super.onCreate(state);pipAction=getPackageName()+".WEB_MEDIA_"+System.identityHashCode(this);if(Build.VERSION.SDK_INT>=33)registerReceiver(remote,new IntentFilter(pipAction),Context.RECEIVER_NOT_EXPORTED);else registerReceiver(remote,new IntentFilter(pipAction));registered=true;Blocklist.load(this);service=getIntent().getStringExtra("service");if(!"spotify".equals(service)&&!"music".equals(service))service="youtube";
  if(service.equals("spotify")){home="https://open.spotify.com/";name="Spotify";pkg="com.spotify.music";}else if(service.equals("music")){home="https://music.youtube.com/";name="YouTube Music";pkg="com.google.android.apps.youtube.music";}else{home="https://m.youtube.com/";name="YouTube";pkg="com.google.android.youtube";}
  pipSupported=getPackageManager().hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE);
  getWindow().setStatusBarColor(BG);getWindow().setNavigationBarColor(BG);root=new LinearLayout(this);root.setOrientation(1);root.setBackgroundColor(BG);chrome=new LinearLayout(this);chrome.setOrientation(1);chrome.setPadding(dp(6),dp(4),dp(6),dp(4));root.addView(chrome);
  chrome.addView(label("PHYLAX  /  "+name,20,CYAN));info=label("Player integrado • experimental",12,MUTED);chrome.addView(info);
  LinearLayout controls=new LinearLayout(this);addButton(controls,"Voltar",v->onBackPressed());addButton(controls,"Início",v->web.loadUrl(home));addButton(controls,"Recarregar",v->web.reload());addButton(controls,"Mini player",v->mini());chrome.addView(controls);
  LinearLayout transport=new LinearLayout(this);addButton(transport,"▶ Reproduzir",v->mediaCommand("play"));addButton(transport,"Ⅱ Pausar",v->mediaCommand("pause"));addButton(transport,"↶ 10 s",v->mediaCommand("back"));chrome.addView(transport);LinearLayout options=new LinearLayout(this);Switch keep=new Switch(this);keep.setText("Tentar continuar em segundo plano");keep.setTextColor(WHITE);keep.setChecked(true);keep.setOnCheckedChangeListener((a,on)->background=on);options.addView(keep,new LinearLayout.LayoutParams(0,-2,1));chrome.addView(options);
  LinearLayout extras=new LinearLayout(this);addButton(extras,"Voltar ao Phylax",v->finish());addButton(extras,"Abrir app oficial",v->official());addButton(extras,"Ajuda",v->help());chrome.addView(extras);
  web=new WebView(this);root.addView(web,new LinearLayout.LayoutParams(-1,0,1));setContentView(root);
  WebSettings s=web.getSettings();s.setJavaScriptEnabled(true);s.setDomStorageEnabled(true);s.setAllowFileAccess(false);s.setAllowContentAccess(false);s.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);s.setSafeBrowsingEnabled(true);s.setJavaScriptCanOpenWindowsAutomatically(false);s.setMediaPlaybackRequiresUserGesture(true);s.setSupportMultipleWindows(false);CookieManager.getInstance().setAcceptCookie(true);CookieManager.getInstance().setAcceptThirdPartyCookies(web,false);
  web.setWebViewClient(new WebViewClient(){
   @Override public boolean shouldOverrideUrlLoading(WebView w,WebResourceRequest r){if(r.isForMainFrame()&&!allowed(r.getUrl())){toast("Navegação externa bloqueada pelo Phylax");return true;}return false;}
   @Override public WebResourceResponse shouldInterceptRequest(WebView w,WebResourceRequest r){if(Blocklist.match(r.getUrl().getHost())){filtered.incrementAndGet();return new WebResourceResponse("text/plain","UTF-8",new ByteArrayInputStream(new byte[0]));}return null;}
   @Override public void onPageStarted(WebView w,String u,android.graphics.Bitmap icon){if(!allowed(Uri.parse(u))){w.stopLoading();toast("Endereço bloqueado");}}
   @Override public void onReceivedError(WebView w,WebResourceRequest r,WebResourceError e){if(r.isForMainFrame()){Diagnostics.add("MÍDIA ERRO "+Diagnostics.name(r.getUrl().getHost())+" "+e.getErrorCode());toast("Falha ao carregar. Verifique a conexão ou a compatibilidade do serviço.");}}
   @Override public void onPageFinished(WebView w,String u){if(allowed(Uri.parse(u))&&!service.equals("spotify"))w.evaluateJavascript(SCRIPT,null);}
  });
  web.setWebChromeClient(new WebChromeClient(){
   @Override public void onShowCustomView(View v,CustomViewCallback cb){if(full!=null){cb.onCustomViewHidden();return;}full=v;fullCallback=cb;chrome.setVisibility(View.GONE);web.setVisibility(View.GONE);root.addView(v,new LinearLayout.LayoutParams(-1,0,1));}
   @Override public void onHideCustomView(){exitFull();}
   @Override public void onPermissionRequest(PermissionRequest r){Uri origin=r.getOrigin();if(!allowed(origin)||!service.equals("spotify")){r.deny();return;}for(String resource:r.getResources())if(PermissionRequest.RESOURCE_PROTECTED_MEDIA_ID.equals(resource)){new AlertDialog.Builder(VideoActivity.this).setTitle("Conteúdo protegido").setMessage("Permitir que o Spotify use o recurso de mídia protegida do Android? Isso não altera o seu plano.").setPositiveButton("Permitir",(d,w)->r.grant(new String[]{PermissionRequest.RESOURCE_PROTECTED_MEDIA_ID})).setNegativeButton("Negar",(d,w)->r.deny()).setOnCancelListener(d->r.deny()).show();return;}r.deny();}
  });
  if(state==null||web.restoreState(state)==null)web.loadUrl(home);
 }
 private void exitFull(){if(full==null)return;root.removeView(full);full=null;web.setVisibility(View.VISIBLE);chrome.setVisibility(isInPictureInPictureMode()?View.GONE:View.VISIBLE);if(fullCallback!=null){WebChromeClient.CustomViewCallback cb=fullCallback;fullCallback=null;cb.onCustomViewHidden();}}
 private void official(){Intent i=getPackageManager().getLaunchIntentForPackage(pkg);if(i!=null){startActivity(i);return;}toast("O aplicativo oficial não está instalado");}
 private void help(){new AlertDialog.Builder(this).setTitle(name+" no Phylax").setMessage("Este é o player web integrado. Os filtros bloqueiam domínios de publicidade conhecidos; o YouTube e o YouTube Music também usam o filtro experimental anterior. Não há garantia de remover anúncios de áudio ou vídeo. O Spotify pode exigir login e suporte a DRM. O login Google pode não funcionar em WebView. Use Mini player para multitarefa; tela apagada e reprodução contínua dependem do site. O filtro familiar DNS permanece disponível no painel principal.").setPositiveButton("Entendi",null).show();}
 private void mini(){if(!pipSupported){toast("Janela flutuante indisponível neste dispositivo");return;}try{if(!enterPictureInPictureMode(params()))toast("Permita janela flutuante nos ajustes do Android");}catch(Exception e){toast("Janela flutuante indisponível");}}
 @Override public void onPictureInPictureModeChanged(boolean in,Configuration c){super.onPictureInPictureModeChanged(in,c);if(chrome!=null)chrome.setVisibility(in||full!=null?View.GONE:View.VISIBLE);}
 @Override protected void onResume(){super.onResume();if(web!=null)web.onResume();timer.removeCallbacks(tick);timer.post(tick);}
 @Override protected void onPause(){super.onPause();if(web!=null&&!background&&!isInPictureInPictureMode())web.onPause();}
 @Override protected void onStop(){super.onStop();if(web!=null&&!background&&!isInPictureInPictureMode()){web.evaluateJavascript("document.querySelectorAll('video,audio').forEach(x=>x.pause())",null);web.onPause();timer.removeCallbacks(tick);}}
 @Override public void onBackPressed(){if(full!=null){exitFull();return;}if(web!=null&&web.canGoBack())web.goBack();else finish();}
 @Override protected void onSaveInstanceState(Bundle b){super.onSaveInstanceState(b);if(web!=null)web.saveState(b);}
 private void toast(String s){Toast.makeText(this,s,Toast.LENGTH_SHORT).show();}
 @Override protected void onDestroy(){timer.removeCallbacks(tick);if(registered){unregisterReceiver(remote);registered=false;}if(full!=null)exitFull();if(web!=null){web.stopLoading();root.removeView(web);web.destroy();web=null;}super.onDestroy();}
}
