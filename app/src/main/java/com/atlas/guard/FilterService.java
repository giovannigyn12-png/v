package com.atlas.guard;
import android.app.*;
import android.content.Intent;
import android.net.VpnService;
import android.os.ParcelFileDescriptor;
import android.system.OsConstants;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Locale;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicLong;
import javax.net.ssl.*;
public class FilterService extends VpnService {
 static volatile boolean running=false;
 static volatile String lastError="";
 private final java.util.concurrent.atomic.AtomicInteger failures=new java.util.concurrent.atomic.AtomicInteger();
 private volatile long tlsUnavailableUntil=0;
 static final AtomicLong blocked=new AtomicLong();
 private volatile ParcelFileDescriptor tun;
 private static volatile FilterService instance;
 static void stopNow(){FilterService a=instance;if(a!=null){Diagnostics.add("STOP solicitado pelo botão");a.shutdown();a.stopSelf();}else Diagnostics.add("STOP: serviço não está ativo");}
 private Thread reader;
 private ThreadPoolExecutor pool;
 private final Object writeLock=new Object();
 @Override public int onStartCommand(Intent i,int flags,int id){
  if(running)return START_NOT_STICKY;
  instance=this;Diagnostics.add("START: iniciando VPN");Diagnostics.network(this);
  NotificationManager nm=getSystemService(NotificationManager.class);
  nm.createNotificationChannel(new NotificationChannel("guard","Atlas Guard",NotificationManager.IMPORTANCE_LOW));
  PendingIntent pi=PendingIntent.getActivity(this,0,new Intent(this,MainActivity.class),PendingIntent.FLAG_IMMUTABLE);
  startForeground(1,new Notification.Builder(this,"guard").setSmallIcon(android.R.drawable.ic_lock_lock).setContentTitle("Atlas Guard").setContentText("Filtragem de DNS").setContentIntent(pi).setOngoing(true).build());
  try{
   tun=new Builder().setSession("Atlas Guard").setMtu(1500).addAddress("10.74.0.1",24).addDnsServer("10.74.0.2").addRoute("10.74.0.2",32).allowFamily(OsConstants.AF_INET6).setBlocking(false).establish();
   if(tun==null)throw new IOException("VPN not prepared");
   running=true;failures.set(0);lastError="";Diagnostics.add("TUN aberta: DNS virtual 10.74.0.2; IPv4 UDP; modo não bloqueante");
   pool=new ThreadPoolExecutor(4,4,0,TimeUnit.SECONDS,new ArrayBlockingQueue<>(128),new ThreadPoolExecutor.AbortPolicy());
   final ParcelFileDescriptor fd=tun;reader=new Thread(()->readPackets(fd),"atlas-tun");reader.start();
  }catch(Exception ex){lastError="Falha ao iniciar VPN";Diagnostics.errors.incrementAndGet();Diagnostics.add("START ERRO "+Diagnostics.reason(ex));shutdown();stopSelf();}
  return START_NOT_STICKY;
 }
 private void readPackets(ParcelFileDescriptor fd){
  byte[] b=new byte[32768];
  java.io.FileDescriptor raw=fd.getFileDescriptor();
  try{
   while(running&&tun==fd&&!Thread.currentThread().isInterrupted()){
    int n;
    try{n=android.system.Os.read(raw,b,0,b.length);}
    catch(android.system.ErrnoException ex){if(ex.errno==OsConstants.EAGAIN){Thread.sleep(15);continue;}throw ex;}
    if(n<=0){Thread.sleep(15);continue;}
    long count=Diagnostics.packets.incrementAndGet();
    if(n<20||(b[0]&0xf0)!=0x40){drop("pacote não IPv4 ou curto");continue;}
    int ih=(b[0]&15)*4;
    if(ih<20||n<ih+8){drop("cabeçalho inválido");continue;}
    if((b[9]&255)!=17){drop("protocolo="+(b[9]&255)+" (TCP=6, UDP=17) não implementado");continue;}
    if(u16(b,ih+2)!=53||b[16]!=10||b[17]!=74||b[18]!=0||b[19]!=2||(u16(b,6)&0x3fff)!=0){drop("UDP fora do DNS virtual ou fragmentado");continue;}
    int len=u16(b,ih+4)-8;
    if(len<12||ih+8+len>n){drop("comprimento DNS inválido");continue;}
    byte[] packet=Arrays.copyOf(b,ih+8+len);
    long id=Diagnostics.requests.incrementAndGet();
    Diagnostics.add("#"+id+" RX DNS "+Diagnostics.name(question(Arrays.copyOfRange(packet,ih+8,packet.length)))+" tipo="+(endQuestion(Arrays.copyOfRange(packet,ih+8,packet.length))<0?"?":String.valueOf(u16(packet,ih+8+endQuestion(Arrays.copyOfRange(packet,ih+8,packet.length))-4)))+" bytes="+len);
    try{pool.execute(()->handle(packet,ih,fd,id));}catch(RejectedExecutionException ex){Diagnostics.errors.incrementAndGet();Diagnostics.add("#"+id+" fila cheia");try{byte[] q=Arrays.copyOfRange(packet,ih+8,packet.length);send(packet,ih,error(q,2),fd,id);}catch(Exception e){Diagnostics.add("#"+id+" TX ERRO "+Diagnostics.reason(e));}}
   }
  }catch(InterruptedException ex){Thread.currentThread().interrupt();}
  catch(Exception ex){if(running&&tun==fd){Diagnostics.errors.incrementAndGet();Diagnostics.add("TUN leitura ERRO "+Diagnostics.reason(ex));}}
  finally{if(running&&tun==fd){Diagnostics.add("TUN leitura encerrada");stopSelf();}}
 }
 private void drop(String detail){long n=Diagnostics.ignored.incrementAndGet();if(n<=15||n%25==0)Diagnostics.add("IGNORADO "+detail);}
 private void handle(byte[] packet,int ih,ParcelFileDescriptor fd,long id){
  if(!running||tun!=fd)return;
  byte[] q=Arrays.copyOfRange(packet,ih+8,packet.length);
  long start=android.os.SystemClock.elapsedRealtime();
  boolean autoStop=false;
  try{
   String host=question(q);
   byte[] ans;
   if(host==null){Diagnostics.errors.incrementAndGet();Diagnostics.add("#"+id+" DNS inválido");ans=error(q,1);}
   else if(Blocklist.match(host)){blocked.incrementAndGet();Diagnostics.add("#"+id+" BLOQUEIO local");ans=error(q,3);}
   else{
    try{ans=resolve(q,id);failures.set(0);Diagnostics.forwarded.incrementAndGet();if((ans[3]&15)==0&&u16(ans,6)>0)Diagnostics.positive.incrementAndGet();else Diagnostics.negative.incrementAndGet();Diagnostics.add("#"+id+" DNS externo "+((ans[3]&15)==0&&u16(ans,6)>0?"POSITIVO":"NEGATIVO/VAZIO")+" rcode="+(ans[3]&15)+" respostas="+u16(ans,6));}
    catch(Exception ex){Diagnostics.errors.incrementAndGet();Diagnostics.add("#"+id+" FALHA final "+Diagnostics.reason(ex));ans=error(q,2);autoStop=failures.incrementAndGet()>=3;}
   }
   if(ans.length>1472){Diagnostics.add("#"+id+" resposta grande, TC=1 (TCP não suportado)");ans=error(q,0);ans[2]|=2;}
   send(packet,ih,ans,fd,id);
   Diagnostics.add("#"+id+" concluído em "+(android.os.SystemClock.elapsedRealtime()-start)+" ms");
   if(autoStop&&running&&tun==fd){lastError="DNS indisponível: proteção desligada automaticamente.";Diagnostics.add("STOP automático após falhas");new android.os.Handler(getMainLooper()).post(()->{if(tun==fd){shutdown();stopSelf();}});}
  }catch(Exception ex){Diagnostics.errors.incrementAndGet();Diagnostics.add("#"+id+" TX/PROCESSO ERRO "+Diagnostics.reason(ex));}
 }
 private byte[] resolve(byte[] q,long id)throws IOException {
  if(android.os.SystemClock.elapsedRealtime()>=tlsUnavailableUntil){
   try{Diagnostics.add("#"+id+" DoH 94.140.14.15:443");byte[] a=queryHttps(q,"94.140.14.15");Diagnostics.dohOk.incrementAndGet();return a;}
   catch(Exception ex){Diagnostics.transportErrors.incrementAndGet();Diagnostics.add("#"+id+" DoH ERRO "+Diagnostics.reason(ex));tlsUnavailableUntil=android.os.SystemClock.elapsedRealtime()+60000;}
  }
  try{Diagnostics.add("#"+id+" UDP 94.140.14.15:53");byte[] a=queryUdp(q,"94.140.14.15");Diagnostics.udpOk.incrementAndGet();return a;}
  catch(Exception ex){Diagnostics.transportErrors.incrementAndGet();Diagnostics.add("#"+id+" UDP1 ERRO "+Diagnostics.reason(ex));Diagnostics.add("#"+id+" UDP 94.140.15.16:53");byte[] a=queryUdp(q,"94.140.15.16");Diagnostics.udpOk.incrementAndGet();return a;}
 }
 private void bindPhysical(Socket sock)throws IOException {
  android.net.ConnectivityManager cm=getSystemService(android.net.ConnectivityManager.class);
  android.net.Network best=null;
  for(android.net.Network net:cm.getAllNetworks()){
   android.net.NetworkCapabilities c=cm.getNetworkCapabilities(net);
   if(c!=null&&c.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_INTERNET)&&c.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_NOT_VPN)){
    if(best==null)best=net;
    if(c.hasTransport(android.net.NetworkCapabilities.TRANSPORT_WIFI)){best=net;break;}
   }
  }
  if(best!=null)best.bindSocket(sock);
 }
 private static String line(InputStream in)throws IOException{
  ByteArrayOutputStream b=new ByteArrayOutputStream();
  for(int i=0;i<8192;i++){int c=in.read();if(c<0)throw new EOFException();if(c==10)return b.toString("US-ASCII").trim();if(c!=13)b.write(c);}
  throw new IOException("HTTP line too long");
 }
 private byte[] queryHttps(byte[] q,String ip)throws IOException {
  try(Socket raw=new Socket()){
   raw.bind(new InetSocketAddress(0));
   if(!protect(raw))throw new IOException("VPN protect failed after socket bind");
   raw.connect(new InetSocketAddress(ip,443),1200);raw.setSoTimeout(1800);
   String name="family.adguard-dns.com";
   SSLSocketFactory factory=(SSLSocketFactory)SSLSocketFactory.getDefault();
   try(SSLSocket tls=(SSLSocket)factory.createSocket(raw,name,443,true)){
    SSLParameters p=tls.getSSLParameters();p.setEndpointIdentificationAlgorithm("HTTPS");p.setServerNames(java.util.Collections.singletonList(new SNIHostName(name)));tls.setSSLParameters(p);tls.setSoTimeout(1800);tls.startHandshake();
    OutputStream out=tls.getOutputStream();
    String headers="POST /dns-query HTTP/1.1\r\nHost: "+name+"\r\nContent-Type: application/dns-message\r\nAccept: application/dns-message\r\nContent-Length: "+q.length+"\r\nConnection: close\r\n\r\n";
    out.write(headers.getBytes(StandardCharsets.US_ASCII));out.write(q);out.flush();
    DataInputStream in=new DataInputStream(new BufferedInputStream(tls.getInputStream()));
    if(!line(in).matches("HTTP/1\\.[01] 200.*"))throw new IOException("DoH status");
    int length=-1;boolean chunked=false;String l;
    while(!(l=line(in)).isEmpty()){String lower=l.toLowerCase(Locale.ROOT);if(lower.startsWith("content-length:"))length=Integer.parseInt(l.substring(15).trim());if(lower.startsWith("transfer-encoding:")&&lower.contains("chunked"))chunked=true;}
    byte[] a;
    if(chunked){ByteArrayOutputStream data=new ByteArrayOutputStream();while(true){int n=Integer.parseInt(line(in).split(";",2)[0].trim(),16);if(n==0)break;if(n<0||n>65535-data.size())throw new IOException("DoH size");byte[] part=new byte[n];in.readFully(part);data.write(part);line(in);}a=data.toByteArray();}
    else if(length>=12&&length<=65535){a=new byte[length];in.readFully(a);}
    else throw new IOException("DoH size");
    return valid(q,a);
   }
  }
 }
 private byte[] queryUdp(byte[] q,String ip)throws IOException{
  try(DatagramSocket sock=new DatagramSocket()){
   if(!protect(sock))throw new IOException("VPN protect failed");
   sock.connect(InetAddress.getByName(ip),53);sock.setSoTimeout(1300);
   sock.send(new DatagramPacket(q,q.length));byte[] buf=new byte[4096];DatagramPacket reply=new DatagramPacket(buf,buf.length);sock.receive(reply);
   return valid(q,Arrays.copyOf(buf,reply.getLength()));
  }
 }
 private byte[] valid(byte[] q,byte[] a)throws IOException{
  if(a.length<12||a[0]!=q[0]||a[1]!=q[1]||(a[2]&128)==0||(a[3]&15)==2||(a[3]&15)==5)throw new IOException("DNS response invalid");
  return a;
 }
 private byte[] queryTls(byte[] q,String ip)throws IOException{
  try(Socket raw=new Socket()){
   raw.bind(new InetSocketAddress(0));
   if(!protect(raw))throw new IOException("VPN protect failed after socket bind");
   raw.connect(new InetSocketAddress(ip,853),2000);raw.setSoTimeout(2500);
   String name="family.adguard-dns.com";
   SSLSocketFactory factory=(SSLSocketFactory)SSLSocketFactory.getDefault();
   try(SSLSocket tls=(SSLSocket)factory.createSocket(raw,name,853,true)){
    SSLParameters p=tls.getSSLParameters();p.setEndpointIdentificationAlgorithm("HTTPS");p.setServerNames(java.util.Collections.singletonList(new SNIHostName(name)));tls.setSSLParameters(p);tls.setSoTimeout(2500);tls.startHandshake();
    DataOutputStream d=new DataOutputStream(tls.getOutputStream());d.writeShort(q.length);d.write(q);d.flush();
    DataInputStream in=new DataInputStream(tls.getInputStream());int n=in.readUnsignedShort();if(n<12)throw new IOException("Invalid DNS");byte[] a=new byte[n];in.readFully(a);
    if(a[0]!=q[0]||a[1]!=q[1]||(a[2]&128)==0)throw new IOException("Invalid DNS response");return a;
   }
  }
 }
 static int u16(byte[] a,int p){return ((a[p]&255)<<8)|(a[p+1]&255);}
 static void put(byte[] a,int p,int x){a[p]=(byte)(x>>8);a[p+1]=(byte)x;}
 static int endQuestion(byte[] q){
  if(q.length<12||u16(q,4)!=1||(q[2]&0xf8)!=0)return -1;
  int p=12;
  while(p<q.length){int n=q[p++]&255;if(n==0)return p+4<=q.length?p+4:-1;if(n>63||p+n>q.length||p+n>267)return -1;p+=n;}
  return -1;
 }
 static String question(byte[] q){
  if(endQuestion(q)<0)return null;StringBuilder s=new StringBuilder();int p=12;
  while((q[p]&255)!=0){int n=q[p++]&255;if(s.length()>0)s.append('.');s.append(new String(q,p,n,StandardCharsets.US_ASCII));p+=n;}
  return s.toString().toLowerCase(Locale.ROOT);
 }
 static byte[] error(byte[] q,int r){
  int e=endQuestion(q);byte[] a=Arrays.copyOf(q,e<0?12:e);
  a[2]=(byte)(0x80|(q[2]&1));a[3]=(byte)(0x80|r);put(a,4,e<0?0:1);put(a,6,0);put(a,8,0);put(a,10,0);return a;
 }
 static int checksum(byte[] a,int n){long sum=0;for(int p=0;p<n;p+=2)sum+=u16(a,p);while((sum>>16)!=0)sum=(sum&65535)+(sum>>16);return (int)(~sum)&65535;}
 private void send(byte[] p,int ih,byte[] ans,ParcelFileDescriptor fd,long id)throws Exception{
  byte[] r=new byte[28+ans.length];r[0]=0x45;put(r,2,r.length);r[8]=64;r[9]=17;
  System.arraycopy(p,16,r,12,4);System.arraycopy(p,12,r,16,4);put(r,10,checksum(r,20));
  put(r,20,53);put(r,22,u16(p,ih));put(r,24,8+ans.length);System.arraycopy(ans,0,r,28,ans.length);
  synchronized(writeLock){if(!running||tun!=fd)return;int sent=android.system.Os.write(fd.getFileDescriptor(),r,0,r.length);if(sent!=r.length)throw new IOException("TX parcial "+sent);Diagnostics.replies.incrementAndGet();Diagnostics.add("#"+id+" TX OK bytes="+sent+" rcode="+(ans[3]&15));}
 }
 private synchronized void shutdown(){running=false;ParcelFileDescriptor fd=tun;tun=null;if(reader!=null)reader.interrupt();if(pool!=null)pool.shutdownNow();synchronized(writeLock){if(fd!=null)try{fd.close();Diagnostics.add("STOP TUN fechada");}catch(IOException ex){Diagnostics.add("STOP ERRO "+Diagnostics.reason(ex));}}stopForeground(STOP_FOREGROUND_REMOVE);if(instance==this)instance=null;Diagnostics.add("STOP proteção desligada");}
 @Override public void onDestroy(){shutdown();super.onDestroy();}
 @Override public void onRevoke(){shutdown();stopSelf();super.onRevoke();}
}
