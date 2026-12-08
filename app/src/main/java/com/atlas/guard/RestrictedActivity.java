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
import android.widget.*;
import java.io.ByteArrayInputStream;
public class RestrictedActivity extends Activity {
 private WebView web;
 private boolean open=false;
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
  text(l,"Acesso de teste protegido por PIN. O filtro familiar permanece ligado até você autorizar uma sessão.");
  EditText pin=new EditText(this);pin.setHint("PIN");pin.setSingleLine(true);pin.setInputType(InputType.TYPE_CLASS_NUMBER|InputType.TYPE_NUMBER_VARIATION_PASSWORD);l.addView(pin);
  Button go=new Button(this);go.setText("Desbloquear área");l.addView(go);
  go.setOnClickListener(v->{
   if(!"1234".equals(pin.getText().toString())){pin.setText("");pin.setError("PIN incorreto");if(++attempts>=5){go.setEnabled(false);timer.postDelayed(()->{attempts=0;go.setEnabled(true);},30000);}return;}
   ((InputMethodManager)getSystemService(Context.INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(pin.getWindowToken(),0);
   if(!FilterService.running){pin.setError("Ative a proteção DNS no menu antes do teste");return;}
   new android.app.AlertDialog.Builder(this).setTitle("Sessão temporária")
    .setMessage("Durante esta sessão, o filtro de conteúdo adulto fica suspenso no dispositivo inteiro, não apenas nesta área. O bloqueio de anúncios continua. O filtro familiar volta ao sair ou após 5 minutos. Respostas DNS em cache podem persistir.")
    .setNegativeButton("Cancelar",null).setPositiveButton("Autorizar 5 minutos",(d,w)->showBrowser()).show();
  });
 }
 private void showBrowser(){
  if(!FilterService.running){showPin();return;}
  FilterService.setRestrictedSession(true);open=true;timer.postDelayed(expire,300000);
  LinearLayout l=base();text(l,"Área restrita • sessão de até 5 minutos");
  EditText address=new EditText(this);address.setSingleLine(true);address.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_URI);address.setHint("Digite um endereço HTTPS");l.addView(address);
  Button visit=new Button(this);visit.setText("Abrir endereço");l.addView(visit);
  web=new WebView(this);l.addView(web,new LinearLayout.LayoutParams(-1,0,1));
  WebSettings settings=web.getSettings();settings.setJavaScriptEnabled(true);settings.setDomStorageEnabled(true);settings.setAllowFileAccess(false);settings.setAllowContentAccess(false);settings.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);settings.setSafeBrowsingEnabled(true);settings.setCacheMode(WebSettings.LOAD_NO_CACHE);settings.setJavaScriptCanOpenWindowsAutomatically(false);
  CookieManager.getInstance().setAcceptThirdPartyCookies(web,false);
  web.setWebViewClient(new WebViewClient(){
   @Override public boolean shouldOverrideUrlLoading(WebView w,WebResourceRequest r){return !open||!"https".equalsIgnoreCase(r.getUrl().getScheme());}
   @Override public WebResourceResponse shouldInterceptRequest(WebView w,WebResourceRequest r){if(!open||Blocklist.ads(r.getUrl().getHost()))return new WebResourceResponse("text/plain","UTF-8",new ByteArrayInputStream(new byte[0]));return null;}
  });
  visit.setOnClickListener(v->{String a=address.getText().toString().trim();if(!a.contains("://"))a="https://"+a;Uri u=Uri.parse(a);if(!open||!"https".equalsIgnoreCase(u.getScheme())||u.getHost()==null||u.getUserInfo()!=null){address.setError("Endereço HTTPS inválido");return;}web.loadUrl(u.toString());});
 }
 private void lock(){
  timer.removeCallbacks(expire);if(open){open=false;FilterService.setRestrictedSession(false);}
  if(web!=null){web.stopLoading();web.clearHistory();web.destroy();web=null;}
 }
 @Override protected void onPause(){boolean wasOpen=open;lock();if(wasOpen&&!isFinishing())showPin();super.onPause();}
 @Override public void onBackPressed(){lock();finish();}
 @Override protected void onDestroy(){lock();timer.removeCallbacksAndMessages(null);super.onDestroy();}
}
