package com.atlas.guard;
import java.util.Locale;
final class Blocklist {
 private static final String[] HOSTS={"doubleclick.net","googlesyndication.com","googleadservices.com","adservice.google.com","google-analytics.com","app-measurement.com","adnxs.com","adsrvr.org","criteo.com","criteo.net","taboola.com","outbrain.com","applovin.com","unityads.unity3d.com","ironsrc.com","vungle.com","inmobi.com","pubmatic.com","rubiconproject.com","scorecardresearch.com","adcolony.com","startappservice.com","adjust.com","appsflyer.com","chartboost.com","amazon-adsystem.com","ads.yahoo.com","ads-twitter.com"};
 private static final String[] ADULT={"pornhub.com","xvideos.com","xnxx.com","xhamster.com","redtube.com","youporn.com","youjizz.com","spankbang.com"};
 static volatile String[] custom=new String[0];
 static void load(android.content.Context c){custom=c.getSharedPreferences("phylax",0).getStringSet("customDomains",java.util.Collections.emptySet()).toArray(new String[0]);java.util.Arrays.sort(custom);}
 static synchronized boolean add(android.content.Context c,String name){String n=name.trim().toLowerCase(Locale.ROOT);if(!n.matches("[a-z0-9](?:[a-z0-9.-]*[a-z0-9])?\\.[a-z]{2,63}")||n.contains("..")||n.length()>253)return false;java.util.Set<String> set=new java.util.HashSet<>(java.util.Arrays.asList(custom));if(!set.add(n))return false;c.getSharedPreferences("phylax",0).edit().putStringSet("customDomains",set).apply();load(c);return true;}
 static synchronized void remove(android.content.Context c,String n){java.util.Set<String> set=new java.util.HashSet<>(java.util.Arrays.asList(custom));set.remove(n);c.getSharedPreferences("phylax",0).edit().putStringSet("customDomains",set).apply();load(c);}
 static boolean match(String name){return ads(name)||adult(name)||contains(name,custom);}
 static boolean ads(String name){return contains(name,HOSTS);}
 static boolean adult(String name){return contains(name,ADULT);}
 private static boolean contains(String name,String[] hosts) {
  if(name==null)return false;
  String n=name.toLowerCase(Locale.ROOT);
  if(n.endsWith("."))n=n.substring(0,n.length()-1);
  for(String h:hosts)if(n.equals(h)||n.endsWith("."+h))return true;
  return false;
 }
}
