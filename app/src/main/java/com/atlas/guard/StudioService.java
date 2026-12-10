package com.atlas.guard;
import android.app.PendingIntent;
import android.content.*;
import android.net.Uri;
import androidx.media3.common.*;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.session.*;
import androidx.media3.common.util.UnstableApi;
import org.json.*;
import java.util.*;
import android.os.*;
@UnstableApi
public class StudioService extends MediaSessionService {
 private MediaSession session;private ExoPlayer player;private SharedPreferences prefs;
 private final Handler h=new Handler(Looper.getMainLooper());
 private final Runnable saveLoop=new Runnable(){public void run(){save();h.postDelayed(this,5000);}};
 @Override public void onCreate(){super.onCreate();prefs=getSharedPreferences("studio_state",0);Blocklist.load(this);player=new ExoPlayer.Builder(this).build();player.setAudioAttributes(new AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MOVIE).build(),true);player.setHandleAudioBecomingNoisy(true);player.setWakeMode(C.WAKE_MODE_LOCAL);
  PendingIntent open=PendingIntent.getActivity(this,41,new Intent(this,StudioActivity.class),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
  session=new MediaSession.Builder(this,player).setSessionActivity(open).setCallback(new MediaSession.Callback(){
   @Override public com.google.common.util.concurrent.ListenableFuture<java.util.List<MediaItem>> onAddMediaItems(MediaSession s,MediaSession.ControllerInfo c,java.util.List<MediaItem> items){
    java.util.ArrayList<MediaItem> resolved=new java.util.ArrayList<>();for(MediaItem m:items){Uri u=m.localConfiguration!=null?m.localConfiguration.uri:Uri.parse(m.mediaId);if(!StudioActivity.validMedia(u))continue;resolved.add(m.buildUpon().setUri(u).build());}
    return com.google.common.util.concurrent.Futures.immediateFuture(resolved);
   }
  }).build();restore();player.addListener(new Player.Listener(){@Override public void onEvents(Player p,Player.Events e){if(e.contains(Player.EVENT_MEDIA_ITEM_TRANSITION)||e.contains(Player.EVENT_TIMELINE_CHANGED)||e.contains(Player.EVENT_PLAY_WHEN_READY_CHANGED))save();}});h.postDelayed(saveLoop,5000);
 }
 private void save(){if(player==null)return;try{JSONArray a=new JSONArray();for(int i=0;i<player.getMediaItemCount();i++){MediaItem m=player.getMediaItemAt(i);if(m.localConfiguration!=null)a.put(new JSONObject().put("uri",m.localConfiguration.uri.toString()).put("title",String.valueOf(m.mediaMetadata.title)));}prefs.edit().putString("queue",a.toString()).putInt("index",player.getCurrentMediaItemIndex()).putLong("position",Math.max(0,player.getCurrentPosition())).apply();}catch(Exception e){Diagnostics.add("Studio: falha ao salvar fila");}}
 private void restore(){try{JSONArray a=new JSONArray(prefs.getString("queue","[]"));ArrayList<MediaItem> list=new ArrayList<>();for(int i=0;i<a.length();i++){JSONObject o=a.getJSONObject(i);Uri u=Uri.parse(o.getString("uri"));if(StudioActivity.validMedia(u))list.add(new MediaItem.Builder().setMediaId(u.toString()).setUri(u).setMediaMetadata(new MediaMetadata.Builder().setTitle(o.optString("title","Mídia")).build()).build());}if(!list.isEmpty()){player.setMediaItems(list,Math.min(Math.max(0,prefs.getInt("index",0)),list.size()-1),prefs.getLong("position",0));player.prepare();}}catch(Exception e){Diagnostics.add("Studio: fila anterior indisponível");}}
 @Override public MediaSession onGetSession(MediaSession.ControllerInfo c){return session;}
 @Override public void onDestroy(){h.removeCallbacks(saveLoop);save();if(session!=null)session.release();if(player!=null){player.release();player=null;}super.onDestroy();}
}
