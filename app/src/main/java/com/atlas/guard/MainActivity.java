package com.atlas.guard;
import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.net.VpnService;
import android.os.Bundle;
import android.provider.Settings;
import android.widget.*;
import android.view.View;
public class MainActivity extends Activity {
 private TextView status;
 private final android.os.Handler h=new android.os.Handler(android.os.Looper.getMainLooper());
 private final Runnable refresh=new Runnable(){public void run(){if(status!=null) status.setText(FilterService.running?"Proteção DNS ativa  •  bloqueios locais: "+FilterService.blocked.get():(FilterService.lastError.isEmpty()?"Proteção DNS desligada":FilterService.lastError));h.postDelayed(this,1000);}};
 private TextView label(String s,int size){TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(Color.WHITE);t.setPadding(0,12,0,12);return t;}
 private void button(LinearLayout l,String s,View.OnClickListener a){Button b=new Button(this);b.setText(s);b.setAllCaps(false);b.setOnClickListener(a);l.addView(b);}
 @Override public void onCreate(Bundle b){super.onCreate(b);
  ScrollView scroll=new ScrollView(this);LinearLayout l=new LinearLayout(this);l.setOrientation(1);l.setPadding(28,50,28,30);l.setBackgroundColor(0xff111b24);scroll.addView(l);setContentView(scroll);
  l.addView(label("ATLAS GUARD",30));l.addView(label("Proteção de anúncios e conteúdo adulto",18));status=label("",16);l.addView(status);
  button(l,"Ativar proteção DNS",v->{Intent i=VpnService.prepare(this);if(i!=null)startActivityForResult(i,7);else activate();});
  button(l,"Desativar proteção",v->stopService(new Intent(this,FilterService.class)));
  button(l,"YouTube • navegador experimental",v->startActivity(new Intent(this,VideoActivity.class)));
  button(l,"Abrir configurações de rede",v->startActivity(new Intent(Settings.ACTION_WIRELESS_SETTINGS)));
  l.addView(label("Configure o DNS privado do Android como Desativado para evitar conflito com a VPN. Outros apps podem ignorar o DNS do sistema. Não combine com outra VPN. Se a internet falhar, desligue a proteção.",15));
  l.addView(label("O filtro usa lista local e AdGuard Family: DNS HTTPS com alternativa UDP sem criptografia se necessário. Se ambos falharem repetidamente, a VPN se desliga. Não há coleta de histórico pelo Atlas Guard. O YouTube oficial não é alterado. O navegador experimental pode falhar; não faça login nesta versão.",15));
 }
 private void activate(){startForegroundService(new Intent(this,FilterService.class));}
 @Override protected void onActivityResult(int r,int c,Intent d){super.onActivityResult(r,c,d);if(r==7&&c==RESULT_OK)activate();}
 @Override protected void onResume(){super.onResume();h.removeCallbacks(refresh);h.post(refresh);}
 @Override protected void onPause(){h.removeCallbacks(refresh);super.onPause();}
}
