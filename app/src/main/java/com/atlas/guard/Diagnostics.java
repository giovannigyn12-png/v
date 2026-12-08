package com.atlas.guard;
import java.util.ArrayDeque;
import java.util.Locale;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.concurrent.atomic.AtomicLong;
import android.net.*;
import android.content.Context;
final class Diagnostics {
 static final AtomicLong packets=new AtomicLong(), requests=new AtomicLong(), replies=new AtomicLong(), errors=new AtomicLong(), ignored=new AtomicLong(), forwarded=new AtomicLong();
 static final AtomicLong positive=new AtomicLong(),negative=new AtomicLong(),transportErrors=new AtomicLong(),dohOk=new AtomicLong(),udpOk=new AtomicLong();
 private static final ArrayDeque<String> lines=new ArrayDeque<>();
 static volatile boolean showDomains=false;
 static synchronized void add(String s){
  if(lines.size()>=120)lines.removeFirst();
  lines.addLast(new SimpleDateFormat("HH:mm:ss.SSS",Locale.ROOT).format(new Date())+" "+s);
 }
 static String name(String host){
  if(host==null)return "inválido";
  if(showDomains||host.equals("www.google.com")||host.equals("m.youtube.com")||host.equals("example.com")||host.equals("www.youtube.com"))return host;
  return "[domínio oculto]";
 }
 static String reason(Throwable t){return t.getClass().getSimpleName()+": "+String.valueOf(t.getMessage()).replaceAll("[\\r\\n]"," ");}
 static synchronized void clear(){lines.clear();packets.set(0);requests.set(0);replies.set(0);errors.set(0);ignored.set(0);forwarded.set(0);positive.set(0);negative.set(0);transportErrors.set(0);dohOk.set(0);udpOk.set(0);FilterService.blocked.set(0);}
 static synchronized String report(){
  StringBuilder b=new StringBuilder("Atlas Guard 0.1.3 | Android "+android.os.Build.VERSION.RELEASE+" (SDK "+android.os.Build.VERSION.SDK_INT+")\n");
  b.append("VPN: ").append(FilterService.running?"ATIVA":"DESLIGADA").append("\nPacotes: ").append(packets.get()).append(" | DNS: ").append(requests.get()).append("\nRespostas enviadas: ").append(replies.get()).append(" | DNS externo OK: ").append(forwarded.get()).append("\nBloqueios locais: ").append(FilterService.blocked.get()).append(" | Erros: ").append(errors.get()).append(" | Ignorados: ").append(ignored.get()).append("\n----------------------\n");
  b.append("DNS positivo: ").append(positive.get()).append(" | Negativo/vazio: ").append(negative.get()).append("\nDoH OK: ").append(dohOk.get()).append(" | UDP OK: ").append(udpOk.get()).append(" | Falhas de transporte: ").append(transportErrors.get()).append("\n");
  for(String l:lines)b.append(l).append('\n');return b.toString();
 }
 static void network(Context ctx){
  try{
   ConnectivityManager cm=ctx.getSystemService(ConnectivityManager.class);
   Network active=cm.getActiveNetwork();
   for(Network n:cm.getAllNetworks()){
    NetworkCapabilities c=cm.getNetworkCapabilities(n);LinkProperties p=cm.getLinkProperties(n);
    if(c==null)continue;
    add("REDE "+(n.equals(active)?"ativa ":"")+(c.hasTransport(NetworkCapabilities.TRANSPORT_VPN)?"VPN ":c.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)?"Wi-Fi ":c.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)?"Móvel ":"outra " )+"validada="+c.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)+" DNS="+(p==null?0:p.getDnsServers().size())+(android.os.Build.VERSION.SDK_INT>=28&&p!=null?" privado="+p.isPrivateDnsActive():""));
   }
  }catch(Exception e){add("REDE erro "+reason(e));}
 }
}
