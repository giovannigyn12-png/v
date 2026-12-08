package com.atlas.guard;
import java.net.*;
import java.io.*;
import java.util.*;
import java.util.concurrent.*;
import java.nio.charset.StandardCharsets;
final class RestrictedProxy implements Closeable {
 private final ServerSocket listener;
 private final ExecutorService workers=Executors.newFixedThreadPool(24);
 private final Set<Socket> sockets=ConcurrentHashMap.newKeySet();
 private volatile boolean active=true;
 private final Thread acceptor;
 RestrictedProxy()throws IOException{
  listener=new ServerSocket();listener.bind(new InetSocketAddress(InetAddress.getByAddress(new byte[]{127,0,0,1}),0),16);
  acceptor=new Thread(()->{while(active){try{Socket c=listener.accept();if(!active||sockets.size()>=24){c.close();continue;}sockets.add(c);workers.execute(()->handle(c));}catch(Exception e){if(!active)break;}}},"atlas-private-proxy");acceptor.start();
 }
 int port(){return listener.getLocalPort();}
 private boolean allowed(){return active&&FilterService.running;}
 private void handle(Socket client){
  Socket upstream=null;
  try{
   if(!allowed())return;
   client.setSoTimeout(10000);InputStream in=new BufferedInputStream(client.getInputStream());OutputStream out=client.getOutputStream();
   String first=line(in);String[] parts=first.split(" ",3);int total=0;String l;
   while(!(l=line(in)).isEmpty()){total+=l.length();if(total>16384)throw new IOException("Headers too large");}
   if(parts.length!=3||!parts[0].equals("CONNECT")||!parts[1].endsWith(":443")){reject(out);return;}
   String host=parts[1].substring(0,parts[1].length()-4).toLowerCase(Locale.ROOT);
   if(host.length()>253||!host.matches("[a-z0-9-]+(\\.[a-z0-9-]+)+")||Blocklist.ads(host)||host.endsWith(".local")||host.matches("[0-9.]+")){reject(out);return;}
   InetAddress[] addresses=lookup(host);
   for(InetAddress addr:addresses){if(!allowed())return;Socket candidate=new Socket();sockets.add(candidate);try{candidate.connect(new InetSocketAddress(addr,443),3500);upstream=candidate;break;}catch(IOException e){closeSocket(candidate);}}
   if(upstream==null||!allowed()){reject(out);return;}
   out.write("HTTP/1.1 200 Connection Established\r\n\r\n".getBytes(StandardCharsets.US_ASCII));out.flush();
   client.setSoTimeout(15000);upstream.setSoTimeout(15000);
   final Socket target=upstream;
   Thread reverse=new Thread(()->{try{pump(target.getInputStream(),out);}catch(Exception ignored){}finally{closeSocket(client);closeSocket(target);}},"atlas-private-reply");reverse.start();
   pump(in,target.getOutputStream());
  }catch(Exception e){/* no private host or URL logged */}finally{closeSocket(client);if(upstream!=null)closeSocket(upstream);}
 }
 private void pump(InputStream in,OutputStream out)throws IOException{
  byte[] buf=new byte[16384];while(allowed()){int n=in.read(buf);if(n<0)break;out.write(buf,0,n);out.flush();}
 }
 private static void reject(OutputStream out)throws IOException{out.write("HTTP/1.1 403 Forbidden\r\nContent-Length: 0\r\nConnection: close\r\n\r\n".getBytes(StandardCharsets.US_ASCII));out.flush();}
 private static String line(InputStream in)throws IOException{ByteArrayOutputStream b=new ByteArrayOutputStream();for(int i=0;i<8192;i++){int c=in.read();if(c<0)throw new EOFException();if(c==10)return b.toString("US-ASCII").trim();if(c!=13)b.write(c);}throw new IOException("Line too long");}
 private InetAddress[] lookup(String host)throws IOException{
  IOException last=null;for(String server:new String[]{"94.140.14.14","94.140.15.15"}){try{return lookupAt(host,server);}catch(IOException e){last=e;}}throw last;
 }
 private InetAddress[] lookupAt(String host,String server)throws IOException{
  ByteArrayOutputStream bytes=new ByteArrayOutputStream();DataOutputStream q=new DataOutputStream(bytes);
  int id=new java.security.SecureRandom().nextInt(65536);q.writeShort(id);q.writeShort(0x0100);q.writeShort(1);q.writeShort(0);q.writeShort(0);q.writeShort(0);
  for(String label:host.split("\\.")){if(label.isEmpty()||label.length()>63)throw new IOException("Invalid label");q.writeByte(label.length());q.write(label.getBytes(StandardCharsets.US_ASCII));}q.writeByte(0);q.writeShort(1);q.writeShort(1);byte[] query=bytes.toByteArray();
  byte[] a;
  try(DatagramSocket sock=new DatagramSocket()){
   sock.connect(InetAddress.getByName(server),53);sock.setSoTimeout(1800);sock.send(new DatagramPacket(query,query.length));byte[] buf=new byte[4096];DatagramPacket p=new DatagramPacket(buf,buf.length);sock.receive(p);a=Arrays.copyOf(buf,p.getLength());
  }
  if(a.length<query.length||u16(a,0)!=id||(a[2]&128)==0||(a[3]&15)!=0||(a[2]&2)!=0||u16(a,4)!=1)throw new IOException("DNS failed");
  for(int i=12;i<query.length;i++){if(a[i]!=query[i])throw new IOException("DNS question mismatch");}
  int pos=query.length,count=u16(a,6);ArrayList<InetAddress> addresses=new ArrayList<>();
  for(int i=0;i<count;i++){
   pos=skipName(a,pos);if(pos+10>a.length)throw new IOException("DNS RR invalid");int type=u16(a,pos),cl=u16(a,pos+2),len=u16(a,pos+8);pos+=10;if(pos+len>a.length)throw new IOException("DNS RR length");
   if(type==1&&cl==1&&len==4){byte[] ip=Arrays.copyOfRange(a,pos,pos+4);if(publicIp(ip))addresses.add(InetAddress.getByAddress(ip));}pos+=len;
  }
  if(addresses.isEmpty())throw new IOException("DNS no public IPv4");
  return addresses.toArray(new InetAddress[0]);
 }
 private static int u16(byte[] a,int p){return ((a[p]&255)<<8)|(a[p+1]&255);}
 private static int skipName(byte[] a,int p)throws IOException{for(int i=0;i<128&&p<a.length;i++){int n=a[p++]&255;if(n==0)return p;if((n&192)==192){if(p>=a.length)throw new IOException("DNS pointer");return p+1;}if(n>63||p+n>a.length)throw new IOException("DNS name");p+=n;}throw new IOException("DNS name");}
 private static boolean publicIp(byte[] b){int a=b[0]&255,c=b[1]&255;return a>0&&a<224&&a!=10&&a!=127&&!(a==169&&c==254)&&!(a==172&&c>=16&&c<=31)&&!(a==192&&(c==168||c==0||c==2))&&!(a==100&&c>=64&&c<=127)&&!(a==198&&(c==18||c==19||c==51))&&!(a==203&&c==0);}
 private void closeSocket(Socket s){sockets.remove(s);try{s.close();}catch(IOException ignored){}}
 public void close(){active=false;try{listener.close();}catch(IOException ignored){}for(Socket s:sockets)closeSocket(s);workers.shutdownNow();}
}
