package com.atlas.guard;
import java.util.Locale;
final class Blocklist {
 private static final String[] HOSTS={"doubleclick.net","googlesyndication.com","googleadservices.com","adservice.google.com","google-analytics.com","app-measurement.com","adnxs.com","adsrvr.org","criteo.com","criteo.net","taboola.com","outbrain.com","applovin.com","unityads.unity3d.com","ironsrc.com","vungle.com","inmobi.com","pubmatic.com","rubiconproject.com","scorecardresearch.com","adcolony.com","startappservice.com","adjust.com","appsflyer.com","chartboost.com","amazon-adsystem.com","ads.yahoo.com","ads-twitter.com"};
 private static final String[] ADULT={"pornhub.com","xvideos.com","xnxx.com","xhamster.com","redtube.com","youporn.com","youjizz.com","spankbang.com"};
 static boolean match(String name){return ads(name)||adult(name);}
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
