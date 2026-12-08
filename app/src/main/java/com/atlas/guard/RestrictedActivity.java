package com.atlas.guard;
import android.app.Activity;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.net.Uri;
import android.graphics.Color;
import android.view.WindowManager;
import android.view.inputmethod.InputMethodManager;
import android.content.Context;
import android.text.InputType;
import android.webkit.*;
import androidx.webkit.ProxyConfig;
import androidx.webkit.ProxyController;
import androidx.webkit.WebViewFeature;
import android.widget.*;
import java.io.ByteArrayInputStream;
public class RestrictedActivity extends Activity {
 private WebView web;
 private volatile boolean open=false;
 private RestrictedProxy proxy;
 private boolean proxyConfigured=false;
 private int generation=0;
 private int attempts=0;
 private final Handler timer=new Handler(Looper.getMainLooper());
 private final Runnable expire=()->{lock();showPin();};
 private LinearLayout base(){
  LinearLayout l=new LinearLayout(this);l.setOrientation(1);l.setPadding(20,20,20,20);l.setBackgroundColor(0xff111b24);setContentView(l);
  Button back=new Button(this);back.setText("Voltar ao menu principal");back.setOnClickListener(v->{lock();finish();});l.addView(back);
  return l;
 }
 private void text(LinearLayout l,String s){TextView t=new TextView(this);t.setText(s);t.setTextColor(Color.WHITE);t.setTextSize(16);t.setPadding(0,12,0,12);l.addView(t);}
 @Override public void onCreate(Bundle b){super.onCreate(b);getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);showPin();}
 private void showPin(){
  LinearLayout l=base();text(l,"Área restrita");
  text(l,"Acesso de teste protegido por PIN. O filtro familiar continua ativo nos demais aplicativos.");
  EditText pin=new EditText(this);pin.setHint("PIN");pin.setSingleLine(true);pin.setInputType(InputType.TYPE_CLASS_NUMBER|InputType.TYPE_NUMBER_VARIATION_PASSWORD);l.addView(pin);
  Button go=new Button(this);go.setText("Desbloquear área");l.addView(go);
  go.setOnClickListener(v->{
   if(!"1234".equals(pin.getText().toString())){pin.setText("");pin.setError("PIN incorreto");if(++attempts>=5){go.setEnabled(false);timer.postDelayed(()->{attempts=0;go.setEnabled(true);},30000);}return;}
   ((InputMethodManager)getSystemService(Context.INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(pin.getWindowToken(),0);
   if(!FilterService.running){pin.setError("Ative a proteção DNS no menu antes do teste");return;}
   new android.app.AlertDialog.Builder(this).setTitle("Sessão temporária")
    .setMessage("A sessão usa um caminho de rede separado para esta janela. O DNS familiar do dispositivo permanece ativo. A sessão termina ao sair ou após 60 minutos. Isolamento experimental.")
    .setNegativeButton("Cancelar",null).setPositiveButton("Autorizar 60 minutos",(d,w)->showBrowser()).show();
  });
 }
 private void showBrowser(){
  if(!FilterService.running){showPin();return;}
  if(!WebViewFeature.isFeatureSupported(WebViewFeature.PROXY_OVERRIDE)){Toast.makeText(this,"Atualize Android System WebView. Sessão indisponível.",Toast.LENGTH_LONG).show();return;}
  try{proxy=new RestrictedProxy();}catch(java.io.IOException e){Toast.makeText(this,"Falha ao iniciar sessão",Toast.LENGTH_LONG).show();return;}
  open=true;proxyConfigured=true;final int token=++generation;timer.postDelayed(expire,3600000L);
  LinearLayout waiting=base();text(waiting,"Preparando sessão isolada…");
  try{ProxyController.getInstance().setProxyOverride(new ProxyConfig.Builder().addProxyRule("127.0.0.1:"+proxy.port()).removeImplicitRules().build(),command->timer.post(command),()->{if(open&&token==generation&&!isFinishing())renderBrowser();});}
  catch(Exception e){lock();showPin();Toast.makeText(this,"Proxy indisponível",Toast.LENGTH_LONG).show();}
 }
 private void renderBrowser(){
  LinearLayout l=base();text(l,"Área restrita • sessão de até 60 minutos");
  HorizontalScrollView shortcuts=new HorizontalScrollView(this);LinearLayout buttons=new LinearLayout(this);buttons.setOrientation(0);shortcuts.addView(buttons);l.addView(shortcuts);
  String[] sites={"pornhub.com","xvideos.com","xnxx.com","xhamster.com","redtube.com","youporn.com","youjizz.com","spankbang.com"};
  for(String site:sites){Button shortcut=new Button(this);shortcut.setText(site);shortcut.setAllCaps(false);shortcut.setOnClickListener(v->{if(open&&FilterService.running&&web!=null)web.loadUrl("https://"+site+"/");});buttons.addView(shortcut);}
  EditText address=new EditText(this);address.setSingleLine(true);address.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_URI);address.setHint("Digite um endereço HTTPS");l.addView(address);
  Button visit=new Button(this);visit.setText("Abrir endereço");l.addView(visit);
  web=new WebView(this);l.addView(web,new LinearLayout.LayoutParams(-1,0,1));
  WebSettings settings=web.getSettings();settings.setJavaScriptEnabled(true);settings.setDomStorageEnabled(true);settings.setAllowFileAccess(false);settings.setAllowContentAccess(false);settings.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);settings.setSafeBrowsingEnabled(true);settings.setCacheMode(WebSettings.LOAD_NO_CACHE);settings.setJavaScriptCanOpenWindowsAutomatically(false);
  CookieManager.getInstance().setAcceptThirdPartyCookies(web,false);
  web.setWebViewClient(new WebViewClient(){
   @Override public boolean shouldOverrideUrlLoading(WebView w,WebResourceRequest r){return !open||!FilterService.running||!"https".equalsIgnoreCase(r.getUrl().getScheme());}
   @Override public WebResourceResponse shouldInterceptRequest(WebView w,WebResourceRequest r){if(!open||!FilterService.running||Blocklist.ads(r.getUrl().getHost()))return new WebResourceResponse("text/plain","UTF-8",new ByteArrayInputStream(new byte[0]));return null;}
  });
  visit.setOnClickListener(v->{String a=address.getText().toString().trim();if(!a.contains("://"))a="https://"+a;Uri u=Uri.parse(a);if(!open||!"https".equalsIgnoreCase(u.getScheme())||u.getHost()==null||u.getUserInfo()!=null){address.setError("Endereço HTTPS inválido");return;}web.loadUrl(u.toString());});
 }
 private void lock(){
  timer.removeCallbacks(expire);open=false;generation++;if(proxy!=null){proxy.close();proxy=null;}
  if(web!=null){web.stopLoading();web.clearHistory();web.destroy();web=null;}
  if(proxyConfigured){proxyConfigured=false;try{ProxyController.getInstance().clearProxyOverride(command->timer.post(command),()->{});}catch(Exception ignored){}}
 }
 @Override protected void onPause(){boolean wasOpen=open;lock();if(wasOpen&&!isFinishing())showPin();super.onPause();}
 @Override public void onBackPressed(){lock();finish();}
 @Override protected void onDestroy(){lock();timer.removeCallbacksAndMessages(null);super.onDestroy();}
}
