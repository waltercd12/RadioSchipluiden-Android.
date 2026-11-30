package nl.radioschipluiden.app;
import android.app.*;
import android.content.*;
import android.os.*;
import android.media.*;
import android.media.browse.MediaBrowser;
import android.media.session.*;
import android.service.media.MediaBrowserService;
import java.util.*;
public class RadioService extends MediaBrowserService {
 private MediaSession session; private MediaPlayer player; private AudioManager audio; private int generation;
 private final AudioManager.OnAudioFocusChangeListener focus = change -> { if(change<0) stopRadio(); };
 @Override public void onCreate(){super.onCreate(); audio=(AudioManager)getSystemService(AUDIO_SERVICE);
 session=new MediaSession(this,"RadioSchipluiden"); session.setFlags(MediaSession.FLAG_HANDLES_MEDIA_BUTTONS|MediaSession.FLAG_HANDLES_TRANSPORT_CONTROLS);
 session.setCallback(new MediaSession.Callback(){public void onPlay(){playRadio();} public void onPlayFromMediaId(String id,Bundle e){playRadio();} public void onPlayFromSearch(String q,Bundle e){playRadio();} public void onPause(){stopRadio();} public void onStop(){stopRadio();}});
 session.setMetadata(new MediaMetadata.Builder().putString(MediaMetadata.METADATA_KEY_TITLE,"Radio Schipluiden").putString(MediaMetadata.METADATA_KEY_ARTIST,"Live radio").build());
 setSessionToken(session.getSessionToken()); session.setActive(true); state(PlaybackState.STATE_STOPPED);
 if(Build.VERSION.SDK_INT>=26)((NotificationManager)getSystemService(NOTIFICATION_SERVICE)).createNotificationChannel(new NotificationChannel("radio","Radio Schipluiden",NotificationManager.IMPORTANCE_LOW));
 }
 @Override public BrowserRoot onGetRoot(String pkg,int uid,Bundle hints){return new BrowserRoot("root",null);}
 @Override public void onLoadChildren(String parent,Result<List<MediaBrowser.MediaItem>> result){List<MediaBrowser.MediaItem> items=new ArrayList<>();if("root".equals(parent))items.add(new MediaBrowser.MediaItem(new MediaDescription.Builder().setMediaId("stations").setTitle("Radio Schipluiden").build(),MediaBrowser.MediaItem.FLAG_BROWSABLE));if("stations".equals(parent))items.add(new MediaBrowser.MediaItem(new MediaDescription.Builder().setMediaId("live").setTitle("Radio Schipluiden").setSubtitle("Live radio").build(),MediaBrowser.MediaItem.FLAG_PLAYABLE));result.sendResult(items);}
 private void state(int s){session.setPlaybackState(new PlaybackState.Builder().setActions(PlaybackState.ACTION_PLAY|PlaybackState.ACTION_PAUSE|PlaybackState.ACTION_STOP|PlaybackState.ACTION_PLAY_PAUSE|PlaybackState.ACTION_PLAY_FROM_MEDIA_ID|PlaybackState.ACTION_PLAY_FROM_SEARCH).setState(s,PlaybackState.PLAYBACK_POSITION_UNKNOWN,s==PlaybackState.STATE_PLAYING?1:0).build());}
 private void notification(){Notification.Builder b=Build.VERSION.SDK_INT>=26?new Notification.Builder(this,"radio"):new Notification.Builder(this);Intent i=new Intent(this,RadioService.class).setAction("STOP");PendingIntent pi=PendingIntent.getService(this,1,i,PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);b.setSmallIcon(R.drawable.radio).setContentTitle("Radio Schipluiden").setContentText("Live radio").setStyle(new Notification.MediaStyle().setMediaSession(session.getSessionToken())).addAction(android.R.drawable.ic_media_pause,"Stop",pi).setOngoing(true);startForeground(298,b.build());}
 @Override public int onStartCommand(Intent i,int flags,int id){if(i!=null&&"STOP".equals(i.getAction()))stopRadio();return START_NOT_STICKY;}
 private void playRadio(){stopRadio();try{notification(); if(audio.requestAudioFocus(focus,AudioManager.STREAM_MUSIC,AudioManager.AUDIOFOCUS_GAIN)!=AudioManager.AUDIOFOCUS_REQUEST_GRANTED){stopRadio();return;} final int g=++generation;player=new MediaPlayer();player.setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build());player.setDataSource("https://c40.radioboss.fm:8298/stream");player.setOnPreparedListener(p->{if(g==generation){p.start();state(PlaybackState.STATE_PLAYING);}});player.setOnErrorListener((p,w,e)->{stopRadio();state(PlaybackState.STATE_ERROR);return true;});state(PlaybackState.STATE_BUFFERING);player.prepareAsync();}catch(Exception e){stopRadio();state(PlaybackState.STATE_ERROR);}}
 private void stopRadio(){generation++;if(player!=null){player.release();player=null;}if(audio!=null)audio.abandonAudioFocus(focus);if(session!=null)state(PlaybackState.STATE_STOPPED);stopForeground(true);}
 @Override public void onDestroy(){stopRadio();session.release();super.onDestroy();}
}