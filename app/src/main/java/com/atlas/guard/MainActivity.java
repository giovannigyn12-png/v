package com.atlas.guard;
import android.app.Activity;
import android.content.*;
import android.graphics.Color;
import android.net.VpnService;
import android.os.Bundle;
import android.provider.Settings;
import android.widget.*;
import android.view.View;
public class MainActivity extends Activity {
 private TextView status,log;
 private boolean testing=false;
 private final android.os.Handler h=new android.os.Handler(android.os.Looper.getMainLooper());
 private final Runnable refresh=new Runnable(){public void run(){if(status!=null)status.setText(FilterService.running?"VPN ativa":"VPN desligada "+FilterService.lastError);if(log!=null){String r=Diagnostics.report();if(!r.contentEquals(log.getText()))log.setText(r);}h.postDelayed(this,700);}};
 private TextView label(String s,int size){TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(Color.WHITE);t.setPadding(0,8,0,8);return t;}
 private void button(LinearLayout l,String s,View.OnClickListener a){Button b=new Button(this);b.setText(s);b.setAllCaps(false);b.setOnClickListener(a);l.addView(b);}
 @Override public void onCreate(Bundle b){super.onCreate(b);
  ScrollView scroll=new ScrollView(this);LinearLayout l=new LinearLayout(this);l.setOrientation(1);l.setPadding(22,24,22,28);l.setBackgroundColor(0xff111b24);scroll.addView(l);setContentView(scroll);
  l.addView(label("ATLAS GUARD 0.1.5",24));status=label("",16);l.addView(status);
  button(l,"Ativar proteção DNS",v->{Diagnostics.add("UI: ativar");Intent i=VpnService.prepare(this);if(i!=null)startActivityForResult(i,7);else activate();});
  button(l,"Desativar proteção",v->{FilterService.stopNow();stopService(new Intent(this,FilterService.class));});
  button(l,"YouTube • navegador integrado",v->startActivity(new Intent(this,VideoActivity.class)));
  button(l,"Área restrita • PIN",v->startActivity(new Intent(this,RestrictedActivity.class)));
  button(l,"Executar teste de conexão",v->test());
  button(l,"Copiar relatório de diagnóstico",v->{((ClipboardManager)getSystemService(CLIPBOARD_SERVICE)).setPrimaryClip(ClipData.newPlainText("Atlas Guard",Diagnostics.report()));Toast.makeText(this,"Relatório copiado",Toast.LENGTH_SHORT).show();});
  button(l,"Limpar relatório",v->{Diagnostics.clear();Diagnostics.add("Relatório limpo");});
  CheckBox cb=new CheckBox(this);cb.setText("Mostrar domínios reais (opcional; pode revelar histórico)");cb.setChecked(Diagnostics.showDomains);cb.setOnCheckedChangeListener((x,on)->{Diagnostics.showDomains=on;Diagnostics.add("Exibição de domínios: "+on);});l.addView(cb);
  l.addView(label("DIAGNÓSTICO AO VIVO",18));
  log=label(Diagnostics.report(),12);log.setTypeface(android.graphics.Typeface.MONOSPACE);log.setTextIsSelectable(true);log.setBackgroundColor(0xff080e14);log.setPadding(12,12,12,12);l.addView(log);

  button(l,"Configurações de VPN do Android",v->{try{startActivity(new Intent(Settings.ACTION_VPN_SETTINGS));}catch(Exception e){startActivity(new Intent(Settings.ACTION_WIRELESS_SETTINGS));}});
  l.addView(label("Relatório em memória, até 120 eventos; não enviado automaticamente. DNS HTTPS com fallback UDP sem criptografia. Caso a conexão falhe, desligue a VPN. YouTube oficial não é alterado.",14));
 }
 private void activate(){startForegroundService(new Intent(this,FilterService.class));}
 private void test(){
  if(testing){Toast.makeText(this,"Teste em execução",Toast.LENGTH_SHORT).show();return;}
  testing=true;Diagnostics.add("TESTE iniciado, VPN="+FilterService.running);Diagnostics.network(this);
  new Thread(()->{try{
   for(String host:new String[]{"example.com","www.google.com","m.youtube.com"}){
    long t=android.os.SystemClock.elapsedRealtime();Diagnostics.add("TESTE DNS sistema "+host+" início");
    try{java.net.InetAddress[] a=java.net.InetAddress.getAllByName(host);Diagnostics.add("TESTE DNS OK "+host+" endereços="+a.length+" ms="+(android.os.SystemClock.elapsedRealtime()-t));}
    catch(Exception e){Diagnostics.add("TESTE DNS FALHA "+host+" "+Diagnostics.reason(e));}
   }
   try{java.net.HttpURLConnection c=(java.net.HttpURLConnection)new java.net.URL("https://example.com/").openConnection();c.setConnectTimeout(5000);c.setReadTimeout(5000);try{Diagnostics.add("TESTE HTTPS example.com HTTP "+c.getResponseCode());}finally{c.disconnect();}}catch(Exception e){Diagnostics.add("TESTE HTTPS FALHA "+Diagnostics.reason(e));}
  }finally{Diagnostics.add("TESTE finalizado");runOnUiThread(()->testing=false);}},"atlas-test").start();
 }
 @Override protected void onActivityResult(int r,int c,Intent d){super.onActivityResult(r,c,d);if(r==7&&c==RESULT_OK)activate();else if(r==7)Diagnostics.add("VPN não autorizada");}
 @Override protected void onResume(){super.onResume();h.removeCallbacks(refresh);h.post(refresh);}
 @Override protected void onPause(){h.removeCallbacks(refresh);super.onPause();}
}
