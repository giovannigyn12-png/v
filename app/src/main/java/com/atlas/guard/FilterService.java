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
 private ParcelFileDescriptor tun;
 private Thread reader;
 private ThreadPoolExecutor pool;
 private final Object writeLock=new Object();
 @Override public int onStartCommand(Intent i,int flags,int id){
  if(running)return START_NOT_STICKY;
  NotificationManager nm=getSystemService(NotificationManager.class);
  nm.createNotificationChannel(new NotificationChannel("guard","Atlas Guard",NotificationManager.IMPORTANCE_LOW));
  PendingIntent pi=PendingIntent.getActivity(this,0,new Intent(this,MainActivity.class),PendingIntent.FLAG_IMMUTABLE);
  startForeground(1,new Notification.Builder(this,"guard").setSmallIcon(android.R.drawable.ic_lock_lock).setContentTitle("Atlas Guard").setContentText("Filtragem de DNS").setContentIntent(pi).setOngoing(true).build());
  try{
   tun=new Builder().setSession("Atlas Guard").setMtu(1500).addAddress("10.74.0.1",24).addDnsServer("10.74.0.2").addRoute("10.74.0.2",32).allowFamily(OsConstants.AF_INET6).setBlocking(true).establish();
   if(tun==null)throw new IOException("VPN not prepared");
   running=true;blocked.set(0);failures.set(0);lastError="";
   pool=new ThreadPoolExecutor(4,4,0,TimeUnit.SECONDS,new ArrayBlockingQueue<>(128),new ThreadPoolExecutor.AbortPolicy());
   final ParcelFileDescriptor fd=tun;reader=new Thread(()->readPackets(fd),"atlas-tun");reader.start();
  }catch(Exception ex){shutdown();stopSelf();}
  return START_NOT_STICKY;
 }
 private void readPackets(ParcelFileDescriptor fd){
  FileInputStream in=new FileInputStream(fd.getFileDescriptor());
  FileOutputStream out=new FileOutputStream(fd.getFileDescriptor());
  byte[] b=new byte[32768];
  try{
   while(running&&!Thread.currentThread().isInterrupted()){
    int n=in.read(b);if(n<=0)break;
    if(n<28||(b[0]&0xf0)!=0x40||(b[9]&255)!=17)continue;
    int ih=(b[0]&15)*4;
    if(ih<20||n<ih+8||u16(b,ih+2)!=53||b[16]!=10||b[17]!=74||b[18]!=0||b[19]!=2||(u16(b,6)&0x3fff)!=0)continue;
    int len=u16(b,ih+4)-8;
    if(len<12||ih+8+len>n)continue;
    byte[] packet=Arrays.copyOf(b,ih+8+len);
    try{pool.execute(()->handle(packet,ih,out));}catch(RejectedExecutionException ex){try{byte[] q=Arrays.copyOfRange(packet,ih+8,packet.length);send(packet,ih,error(q,2),out);}catch(Exception ignored){}}
   }
  }catch(Exception ignored){} finally{if(running&&tun==fd)stopSelf();}
 }
 private void handle(byte[] packet,int ih,FileOutputStream out){
  byte[] q=Arrays.copyOfRange(packet,ih+8,packet.length);
  try{
   String host=question(q);
   byte[] ans;
   if(host==null)ans=error(q,1);
   else if(Blocklist.match(host)){blocked.incrementAndGet();ans=error(q,3);}
   else{
    try {
     ans=resolve(q);failures.set(0);
    } catch(Exception ex) {
     ans=error(q,2);
     if(failures.incrementAndGet()>=3){lastError="DNS indisponível. VPN desligada para restaurar a internet; a filtragem não está ativa.";stopSelf();}
    }
   }
   if(ans.length>1472){ans=error(q,0);ans[2]|=2;}
   send(packet,ih,ans,out);
  }catch(Exception ignored){}
 }
 private byte[] resolve(byte[] q)throws IOException {
  if(android.os.SystemClock.elapsedRealtime()>=tlsUnavailableUntil){
   try{return queryHttps(q,"94.140.14.15");}
   catch(Exception ex){tlsUnavailableUntil=android.os.SystemClock.elapsedRealtime()+60000;}
  }
  try{return queryUdp(q,"94.140.14.15");}
  catch(Exception ex){return queryUdp(q,"94.140.15.16");}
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
   if(!protect(raw))throw new IOException("VPN protect failed");
   bindPhysical(raw);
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
   if(!protect(raw))throw new IOException("VPN protect failed");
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
 private void send(byte[] p,int ih,byte[] ans,FileOutputStream out)throws IOException{
  byte[] r=new byte[28+ans.length];r[0]=0x45;put(r,2,r.length);r[8]=64;r[9]=17;
  System.arraycopy(p,16,r,12,4);System.arraycopy(p,12,r,16,4);put(r,10,checksum(r,20));
  put(r,20,53);put(r,22,u16(p,ih));put(r,24,8+ans.length);System.arraycopy(ans,0,r,28,ans.length);
  synchronized(writeLock){if(running)out.write(r);}
 }
 private synchronized void shutdown(){running=false;ParcelFileDescriptor fd=tun;tun=null;if(fd!=null)try{fd.close();}catch(IOException ignored){}if(reader!=null)reader.interrupt();if(pool!=null)pool.shutdownNow();stopForeground(STOP_FOREGROUND_REMOVE);}
 @Override public void onDestroy(){shutdown();super.onDestroy();}
 @Override public void onRevoke(){shutdown();stopSelf();super.onRevoke();}
}
