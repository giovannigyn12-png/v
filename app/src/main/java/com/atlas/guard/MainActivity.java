package com.atlas.guard;
import android.app.*;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.*;
import android.net.*;
import android.os.*;
import android.provider.Settings;
import android.view.*;
import android.widget.*;
import java.util.Locale;

public class MainActivity extends Activity {
 private static final int BG=0xff061121, CARD=0xff0c2237, EDGE=0xff254761, CYAN=0xff21dbf4, BLUE=0xff2369ee, WHITE=0xffeff8ff, MUTED=0xff9fb6cc;
 private LinearLayout root,body,nav; private TextView state,detail,counts,focusClock,log,audioStatus; private Button power,focusButton;
 private SharedPreferences prefs; private int page=0; private boolean testing=false;
 private final Handler h=new Handler(Looper.getMainLooper());
 private final Runnable refresh=new Runnable(){public void run(){update();h.postDelayed(this,750);}};
 private int dp(float v){return (int)(v*getResources().getDisplayMetrics().density+.5f);}
 private GradientDrawable bg(int color,int stroke,int radius){GradientDrawable g=new GradientDrawable();g.setColor(color);g.setCornerRadius(dp(radius));if(stroke!=0)g.setStroke(dp(1),stroke);return g;}
 private GradientDrawable gradient(){GradientDrawable g=new GradientDrawable(GradientDrawable.Orientation.TL_BR,new int[]{0xff123e59,0xff0b213b,0xff10294b});g.setCornerRadius(dp(22));g.setStroke(dp(1),0xff35b6df);return g;}
 private TextView text(String s,int size,int color,boolean bold){TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(color);if(bold)t.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));t.setIncludeFontPadding(false);t.setLineSpacing(dp(3),1);return t;}
 private LinearLayout column(){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.VERTICAL);return l;}
 private LinearLayout row(){LinearLayout l=new LinearLayout(this);l.setGravity(Gravity.CENTER_VERTICAL);return l;}
 private void add(LinearLayout l,View v,int top){LinearLayout.LayoutParams a=new LinearLayout.LayoutParams(-1,-2);a.topMargin=dp(top);l.addView(v,a);}
 private void heading(String title,String sub){add(body,text(title,25,WHITE,true),8);add(body,text(sub,14,MUTED,false),7);}
 private LinearLayout card(){LinearLayout l=column();l.setPadding(dp(16),dp(16),dp(16),dp(16));l.setBackground(bg(CARD,EDGE,18));add(body,l,12);return l;}
 private Button button(String s,boolean primary,View.OnClickListener listener){Button b=new Button(this);b.setAllCaps(false);b.setText(s);b.setTextSize(14);b.setTextColor(primary?0xff031421:WHITE);b.setMinHeight(dp(48));b.setMinimumHeight(dp(48));b.setPadding(dp(12),dp(8),dp(12),dp(8));b.setBackground(new RippleDrawable(android.content.res.ColorStateList.valueOf(0x44ffffff),bg(primary?CYAN:0xff142f48,primary?0:EDGE,13),null));b.setOnClickListener(listener);return b;}
 private void action(LinearLayout l,String s,boolean primary,View.OnClickListener a){add(l,button(s,primary,a),10);}
 private void label(LinearLayout l,String title,String description){add(l,text(title,17,WHITE,true),0);add(l,text(description,13,MUTED,false),6);}
 @Override public void onCreate(Bundle b){super.onCreate(b);prefs=getSharedPreferences("phylax",MODE_PRIVATE);Blocklist.load(this);getWindow().setStatusBarColor(BG);getWindow().setNavigationBarColor(BG);getWindow().getDecorView().setSystemUiVisibility(0);show(0);}
 private void show(int i){page=i;state=detail=counts=focusClock=log=audioStatus=null;power=focusButton=null;
  root=column();root.setBackgroundColor(BG);
  LinearLayout header=row();header.setPadding(dp(20),dp(14),dp(20),dp(12));
  Shield mark=new Shield();header.addView(mark,new LinearLayout.LayoutParams(dp(38),dp(43)));
  LinearLayout word=column();word.setPadding(dp(10),0,0,0);TextView brand=text("PHYLAX",25,WHITE,true);brand.setLetterSpacing(.13f);word.addView(brand);word.addView(text("SEU GUARDIÃO DIGITAL",10,CYAN,true));header.addView(word,new LinearLayout.LayoutParams(0,-2,1));header.addView(text("0.3.0",12,MUTED,false));root.addView(header);
  ScrollView scroll=new ScrollView(this);scroll.setFillViewport(true);body=column();body.setPadding(dp(18),dp(4),dp(18),dp(22));scroll.addView(body);root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
  if(i==0)home();else if(i==1)media();else if(i==2)protection();else if(i==3)insights();else settings();
  nav=row();nav.setPadding(dp(5),dp(6),dp(5),dp(7));nav.setBackgroundColor(0xff0a192b);
  String[] names={"Início","Mídia","Escudo","Dados","Ajustes"};String[] icons={"⌂","▶","◇","▥","⚙"};
  for(int k=0;k<5;k++){final int index=k;LinearLayout item=column();item.setGravity(Gravity.CENTER);item.setPadding(0,dp(7),0,dp(7));if(k==i)item.setBackground(bg(0xff12334b,0,13));item.addView(text(icons[k],23,k==i?CYAN:MUTED,true));item.addView(text(names[k],11,k==i?CYAN:WHITE,true));item.setContentDescription(names[k]);item.setOnClickListener(v->show(index));nav.addView(item,new LinearLayout.LayoutParams(0,-2,1));}
  root.addView(nav);setContentView(root);update();
 }
 private void home(){heading("Sua proteção","Mais controle. Menos distrações.");
  LinearLayout hero=card();hero.setBackground(gradient());hero.setGravity(Gravity.CENTER_HORIZONTAL);Shield big=new Shield();hero.addView(big,new LinearLayout.LayoutParams(dp(94),dp(108)));state=text("",23,WHITE,true);add(hero,state,10);detail=text("",13,MUTED,false);detail.setGravity(Gravity.CENTER);add(hero,detail,8);power=button("Ativar proteção",true,v->toggleProtection());add(hero,power,16);
  LinearLayout c=card();label(c,"Escudo essencial","Filtro DNS familiar + lista local de publicidade.");action(c,"Gerenciar proteção",false,v->show(2));
  c=card();label(c,"Central de mídia","YouTube, Spotify, YouTube Music e arquivos de áudio.");action(c,"Abrir central de mídia",false,v->show(1));
  c=card();label(c,"Visão geral","Contadores reais desde o início do processo ou último reset.");counts=text("",19,CYAN,true);add(c,counts,10);action(c,"Ver diagnóstico",false,v->show(3));
  focusCard();
 }
 private void focusCard(){LinearLayout c=card();label(c,"Modo foco","Temporizador de concentração. Não bloqueia outros aplicativos.");focusClock=text("",32,CYAN,true);add(c,focusClock,12);LinearLayout r=row();for(int m:new int[]{25,50,90}){Button b=button(m+" min",false,v->{prefs.edit().putLong("focusUntil",System.currentTimeMillis()+m*60000L).apply();update();});LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1);lp.setMargins(dp(3),0,dp(3),0);r.addView(b,lp);}add(c,r,10);focusButton=button("Encerrar sessão",false,v->{prefs.edit().remove("focusUntil").apply();update();});add(c,focusButton,8);}
 private void media(){heading("Central de mídia","Player nativo e serviços conectados.");
  LinearLayout c=card();c.setBackground(gradient());label(c,"♫  Seu som, suas escolhas","Reprodução em segundo plano para áudio local e serviços compatíveis.");
  service("YouTube","Vídeos e playlists • player integrado","youtube");
  service("Spotify","Navegador compatível ou aplicativo oficial","spotify");
  service("YouTube Music","Músicas e playlists • player integrado","music");
  c=card();label(c,"Phylax Studio","Motor nativo de áudio e vídeo: arquivos próprios, transmissões HTTPS autorizadas, fila, velocidade, retomada e janela flutuante.");action(c,"Abrir Phylax Studio",true,v->startActivity(new Intent(this,StudioActivity.class)));
  c=card();label(c,"Player Phylax","Arquivos de áudio próprios, sem anúncios, inclusive com tela desligada.");audioStatus=text("",15,CYAN,true);add(c,audioStatus,10);action(c,"Selecionar áudio do dispositivo",true,v->{Intent a=new Intent(Intent.ACTION_OPEN_DOCUMENT);a.setType("audio/*");a.addCategory(Intent.CATEGORY_OPENABLE);startActivityForResult(a,9);});
  action(c,"Pausar / continuar",false,v->audio("toggle",0));action(c,"Encerrar reprodução",false,v->audio("stop",0));
  LinearLayout timers=row();for(int m:new int[]{15,30,60}){Button b=button(m+" min",false,v->audio("timer",m));timers.addView(b,new LinearLayout.LayoutParams(0,-2,1));}add(c,text("Timer de sono do player local",13,MUTED,true),14);add(c,timers,7);action(c,"Cancelar timer",false,v->audio("timer",0));
  c=card();label(c,"Compatibilidade","A VPN filtra domínios conhecidos, mas não remove anúncios incorporados ao streaming. Segundo plano e janela flutuante dos serviços dependem de suas regras e do Android.");
 }
 private void service(String name,String desc,String key){LinearLayout c=card();label(c,name,desc);if(key.equals("spotify")){action(c,"Abrir Spotify no navegador",true,v->{Intent i=new Intent(Intent.ACTION_VIEW,Uri.parse("https://open.spotify.com/"));i.addCategory(Intent.CATEGORY_BROWSABLE);i.setPackage("com.android.chrome");try{startActivity(i);}catch(Exception e){i.setPackage(null);try{startActivity(i);}catch(Exception x){toast("Instale um navegador compatível");}}});action(c,"Aplicativo oficial",false,v->{Intent i=getPackageManager().getLaunchIntentForPackage("com.spotify.music");if(i!=null)startActivity(i);else toast("Spotify não instalado");});}else action(c,"Reproduzir no Phylax",true,v->startActivity(new Intent(this,VideoActivity.class).putExtra("service",key)));}
 private void protection(){heading("Escudo digital","Proteção familiar e de publicidade.");
  LinearLayout c=card();state=text("",21,CYAN,true);add(c,state,0);detail=text("",13,MUTED,false);add(c,detail,8);power=button("Ativar proteção",true,v->toggleProtection());add(c,power,12);
  c=card();label(c,"Conteúdo adulto","Sempre incluído enquanto o filtro DNS está ativo. Sem lista de exceções.");add(c,text("Filtro familiar • AdGuard DNS",14,CYAN,true),10);
  c=card();label(c,"Publicidade e rastreadores","Bloqueia domínios conhecidos; não analisa o conteúdo HTTPS.");add(c,text("Lista local + filtro DNS familiar",14,CYAN,true),10);
  c=card();label(c,"Bloqueios personalizados","Adicione domínios extras à proteção. Não cria exceções às regras familiares.");
  EditText input=new EditText(this);input.setSingleLine(true);input.setTextColor(WHITE);input.setHintTextColor(MUTED);input.setHint("exemplo.com");input.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_VARIATION_URI);add(c,input,12);action(c,"Adicionar domínio",true,v->{if(Blocklist.add(this,input.getText().toString()))show(2);else toast("Domínio inválido ou já cadastrado");});
  for(String domain:Blocklist.custom){LinearLayout r=row();TextView t=text(domain,14,WHITE,false);r.addView(t,new LinearLayout.LayoutParams(0,-2,1));r.addView(button("Remover",false,v->{Blocklist.remove(this,domain);show(2);}));add(c,r,8);}
  c=card();label(c,"Limites da proteção","A VPN pode ser desligada pelo Android e pode falhar com DNS próprio, IPv6 ou DNS privado. Em falhas repetidas ela pode se desligar automaticamente. Verifique o status.");
 }
 private void insights(){heading("Atividade","Estatísticas de DNS locais e diagnóstico.");
  LinearLayout c=card();counts=text("",20,CYAN,true);add(c,counts,0);add(c,text("Contadores em memória, sem histórico em nuvem. Consultas bloqueadas não equivalem necessariamente a anúncios individuais.",13,MUTED,false),10);
  c=card();label(c,"Teste de conexão","Verifica DNS e HTTPS em domínios de teste.");action(c,"Executar diagnóstico",true,v->test());action(c,"Copiar relatório",false,v->{((ClipboardManager)getSystemService(CLIPBOARD_SERVICE)).setPrimaryClip(ClipData.newPlainText("Phylax",Diagnostics.report()));toast("Relatório copiado");});action(c,"Limpar relatório e contadores",false,v->{Diagnostics.clear();update();});
  log=text(Diagnostics.report(),11,MUTED,false);log.setTypeface(Typeface.MONOSPACE);log.setTextIsSelectable(true);add(c,log,12);
 }
 private void settings(){heading("Ajustes inteligentes","Privacidade e sistema.");
  LinearLayout c=card();label(c,"Privacidade do diagnóstico","Os domínios ficam ocultos por padrão; o relatório não é enviado automaticamente.");Switch sw=new Switch(this);sw.setText("Exibir domínios no relatório");sw.setTextColor(WHITE);sw.setChecked(Diagnostics.showDomains);sw.setOnCheckedChangeListener((x,on)->Diagnostics.showDomains=on);add(c,sw,10);
  c=card();label(c,"Conexão e VPN","Configurações nativas e solução de problemas.");action(c,"Configurações de VPN",false,v->{try{startActivity(new Intent(Settings.ACTION_VPN_SETTINGS));}catch(Exception e){startActivity(new Intent(Settings.ACTION_WIRELESS_SETTINGS));}});action(c,"Configurações do aplicativo",false,v->startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,Uri.parse("package:"+getPackageName()))));action(c,"Testar conexão",false,v->{show(3);test();});
  c=card();label(c,"Sobre o Phylax","Versão 0.3.0 • projeto experimental. DNS familiar via HTTPS, com fallback UDP não criptografado. Não é uma VPN de anonimato nem substitui antivírus.");
 }
 private void update(){boolean on=FilterService.running;if(state!=null){state.setText(on?"Proteção ativa":"Proteção desligada");state.setTextColor(on?CYAN:WHITE);}if(detail!=null)detail.setText(on?"Filtro DNS familiar em execução":"Ative o filtro para proteger consultas DNS. "+FilterService.lastError);if(power!=null)power.setText(on?"Desativar proteção":"Ativar proteção");
  if(counts!=null)counts.setText(String.format(Locale.getDefault(),"%,d bloqueios locais\n%,d consultas DNS  •  %,d erros",FilterService.blocked.get(),Diagnostics.requests.get(),Diagnostics.errors.get()));
  if(focusClock!=null){long left=Math.max(0,prefs.getLong("focusUntil",0)-System.currentTimeMillis())/1000;focusClock.setText(String.format(Locale.ROOT,"%02d:%02d",left/60,left%60));focusButton.setEnabled(left>0);}
  if(log!=null){String r=Diagnostics.report();if(!r.contentEquals(log.getText()))log.setText(r);}if(audioStatus!=null)audioStatus.setText(LocalAudioService.status);
 }
 private void toast(String s){Toast.makeText(this,s,Toast.LENGTH_SHORT).show();}
 private void toggleProtection(){if(FilterService.running){FilterService.stopNow();stopService(new Intent(this,FilterService.class));}else{Intent i=VpnService.prepare(this);if(i!=null)startActivityForResult(i,7);else activate();}update();}
 private void activate(){startForegroundService(new Intent(this,FilterService.class));}
 private void audio(String command,int min){if(!LocalAudioService.active){toast("Selecione um arquivo de áudio primeiro");return;}startService(new Intent(this,LocalAudioService.class).setAction(command).putExtra("minutes",min));}
 private void test(){if(testing){toast("Teste em execução");return;}testing=true;Diagnostics.add("TESTE iniciado");Diagnostics.network(this);new Thread(()->{try{for(String host:new String[]{"example.com","www.google.com","m.youtube.com"}){long t=SystemClock.elapsedRealtime();try{java.net.InetAddress[] a=java.net.InetAddress.getAllByName(host);Diagnostics.add("DNS OK "+host+" "+a.length+" endereços "+(SystemClock.elapsedRealtime()-t)+" ms");}catch(Exception e){Diagnostics.add("DNS FALHA "+host+" "+Diagnostics.reason(e));}}
  try{java.net.HttpURLConnection c=(java.net.HttpURLConnection)new java.net.URL("https://example.com/").openConnection();c.setConnectTimeout(5000);c.setReadTimeout(5000);try{Diagnostics.add("HTTPS HTTP "+c.getResponseCode());}finally{c.disconnect();}}catch(Exception e){Diagnostics.add("HTTPS FALHA "+Diagnostics.reason(e));}
  }finally{Diagnostics.add("TESTE finalizado");runOnUiThread(()->testing=false);}},"phylax-test").start();}
 @Override protected void onActivityResult(int r,int c,Intent d){super.onActivityResult(r,c,d);if(r==7&&c==RESULT_OK)activate();else if(r==7)Diagnostics.add("VPN não autorizada");if(r==9&&c==RESULT_OK&&d!=null&&d.getData()!=null){Uri u=d.getData();Intent a=new Intent(this,LocalAudioService.class).setAction("play").setData(u).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);startForegroundService(a);}}
 @Override protected void onResume(){super.onResume();h.removeCallbacks(refresh);h.post(refresh);}
 @Override protected void onPause(){h.removeCallbacks(refresh);super.onPause();}
 private class Shield extends View{private final Paint paint=new Paint(3);Shield(){super(MainActivity.this);setLayerType(View.LAYER_TYPE_SOFTWARE,null);}
  @Override protected void onDraw(Canvas c){super.onDraw(c);float w=getWidth(),z=getHeight(),s=Math.min(w,z);c.save();c.translate(w/2,z/2);c.scale(s/100,s/100);Path p=new Path();p.moveTo(0,-43);p.cubicTo(13,-34,28,-30,39,-27);p.lineTo(36,0);p.cubicTo(33,20,18,34,0,44);p.cubicTo(-18,34,-33,20,-36,0);p.lineTo(-39,-27);p.cubicTo(-28,-30,-13,-34,0,-43);p.close();paint.setStyle(Paint.Style.FILL);paint.setColor(0xff0b2b48);c.drawPath(p,paint);paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(4);paint.setShader(new LinearGradient(-40,-40,40,40,CYAN,BLUE,Shader.TileMode.CLAMP));paint.setShadowLayer(5,0,0,CYAN);c.drawPath(p,paint);paint.clearShadowLayer();paint.setShader(null);paint.setStrokeCap(Paint.Cap.ROUND);paint.setStrokeJoin(Paint.Join.ROUND);paint.setStrokeWidth(5);paint.setColor(CYAN);Path check=new Path();check.moveTo(-15,1);check.lineTo(-4,12);check.lineTo(17,-12);c.drawPath(check,paint);c.restore();}
 }
}
