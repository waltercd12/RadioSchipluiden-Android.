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
 private final Handler metadataHandler=new Handler(Looper.getMainLooper());
 private final java.util.concurrent.ExecutorService metadataIo=java.util.concurrent.Executors.newSingleThreadExecutor();
 private boolean metadataClosed=false;
 private String currentTitle="Radio Schipluiden",currentArtist="Live radio",currentAlbum="";
 private android.graphics.Bitmap currentCover;
 private android.graphics.Bitmap defaultCover;
 private String coverTrack="";
 private android.graphics.Bitmap resolvedCover;
 private long lastCoverAttempt=0;
 private final Runnable metadataTick=new Runnable(){public void run(){
 if(metadataClosed)return;
 final int g=generation;
 metadataIo.execute(()->{
 try{
 org.json.JSONObject j=null;
 for(String url:new String[]{"https://c40.radioboss.fm/w/nowplayinginfo?u=298","https://radioschipluiden.nl/wp-json/rs-complete/v1/metadata","https://radioschipluiden.nl/?rest_route=/rs-complete/v1/metadata","https://radioschipluiden.nl/wp-admin/admin-ajax.php?action=rsc81_metadata"}){
  try{org.json.JSONObject x=readMetadata(url);String t=pick(x,"currenttrack_title","title","currenttrack","nowplaying");if(!t.isEmpty()&&!normalize(t).matches("radioschipluiden|liveradio|unknown|onbekend|na|null")){j=x;break;}}catch(Exception ignored){}
 }
 if(j==null)j=streamMetadata();
 String title=first(pick(j,"currenttrack_title","title","songtitle","StreamTitle"),pick(j,"currenttrack","nowplaying"));
 String artist=pick(j,"currenttrack_artist","artist","song_artist");
 String full=pick(j,"currenttrack","nowplaying");
 if(artist.isEmpty()&&full.contains(" - "))artist=full.split(" - ",2)[0].trim();
 if(title.contains(" - ")&&artist.isEmpty()){String[] parts=title.split(" - ",2);artist=parts[0].trim();title=parts[1].trim();}
 else if(!artist.isEmpty()&&title.startsWith(artist+" - "))title=title.substring(artist.length()+3).trim();
 if(!title.isEmpty()&&!normalize(title).matches("radioschipluiden|liveradio|unknown|onbekend|na|null")){
 final String t=title,a=artist;
 final String al=pick(j,"currenttrack_album","album","album_title");
 metadataHandler.post(()->{if(metadataClosed)return;if(t.equals(currentTitle)&&a.equals(currentArtist))return;currentTitle=t;currentArtist=a;currentAlbum=al;currentCover=fallbackCover();publishMetadata();});
 String key=normalize(a)+"|"+normalize(t);
 if(!key.equals(coverTrack)){coverTrack=key;resolvedCover=null;lastCoverAttempt=0;}
 long now=SystemClock.elapsedRealtime();
 if(resolvedCover==null&&(lastCoverAttempt==0||now-lastCoverAttempt>=30000)){
 lastCoverAttempt=now;
 resolvedCover=findCover(j,a,t);
 }
 final android.graphics.Bitmap art=resolvedCover;
 if(art!=null)metadataHandler.post(()->{if(metadataClosed||!t.equals(currentTitle)||!a.equals(currentArtist)||currentCover==art)return;currentCover=art;publishMetadata();});
 }
 }catch(Exception e){android.util.Log.w("RadioMetadata","Metadata unavailable",e);}
 finally{metadataHandler.post(()->{if(!metadataClosed)metadataHandler.postDelayed(this,10000);});}
 });}};
 private void publishMetadata(){String t=currentTitle,a=currentArtist,al=currentAlbum;android.graphics.Bitmap art=currentCover;
 MediaMetadata.Builder b=new MediaMetadata.Builder().putString(MediaMetadata.METADATA_KEY_MEDIA_ID,"live").putString(MediaMetadata.METADATA_KEY_TITLE,t).putString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE,t).putString(MediaMetadata.METADATA_KEY_ARTIST,a).putString(MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE,a).putString(MediaMetadata.METADATA_KEY_ALBUM,al);
 if(art!=null){b.putBitmap(MediaMetadata.METADATA_KEY_ART,art).putBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART,art).putBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON,art);}
 session.setMetadata(b.build());
 session.setQueue(java.util.Collections.singletonList(new MediaSession.QueueItem(new MediaDescription.Builder().setMediaId("live").setTitle(t).setSubtitle(a).setDescription(al).setIconBitmap(art).build(),1L)));
 state(session.getController().getPlaybackState()==null?PlaybackState.STATE_STOPPED:session.getController().getPlaybackState().getState());
 notifyChildrenChanged("stations");
 if(wanted)notification();
 }
 private static String normalize(String s){return s.toLowerCase(java.util.Locale.ROOT).replaceAll("[^\\p{L}\\p{N}]","");}
 private static org.json.JSONObject streamMetadata()throws Exception{
 String root="https://c40.radioboss.fm:8298";
 try{org.json.JSONObject x=readMetadata(root+"/status-json.xsl");org.json.JSONObject stats=x.optJSONObject("icestats");Object src=stats==null?null:stats.opt("source");if(src instanceof org.json.JSONArray)src=((org.json.JSONArray)src).opt(0);if(src instanceof org.json.JSONObject){org.json.JSONObject y=(org.json.JSONObject)src;String t=pick(y,"title","yp_currently_playing");if(!t.isEmpty())return new org.json.JSONObject().put("title",t);}}catch(Exception ignored){}
 try{org.json.JSONObject x=readMetadata(root+"/stats?sid=1&json=1");String t=pick(x,"songtitle","title");if(!t.isEmpty())return new org.json.JSONObject().put("title",t);}catch(Exception ignored){}
 try{String raw=new String(read(root+"/7.html",65536),java.nio.charset.StandardCharsets.UTF_8);String[] p=android.text.Html.fromHtml(raw,0).toString().trim().split(",",7);if(p.length==7&&!p[6].trim().isEmpty())return new org.json.JSONObject().put("title",p[6].trim());}catch(Exception ignored){}
 java.net.HttpURLConnection c=(java.net.HttpURLConnection)new java.net.URL(root+"/stream").openConnection();c.setRequestProperty("Icy-MetaData","1");c.setConnectTimeout(5000);c.setReadTimeout(5000);
 try(java.io.InputStream in=c.getInputStream()){int interval=Integer.parseInt(c.getHeaderField("icy-metaint"));if(interval<1||interval>262144)throw new java.io.IOException("Invalid ICY interval");byte[] buf=new byte[8192];for(int attempt=0;attempt<3;attempt++){int remaining=interval;while(remaining>0){int n=in.read(buf,0,Math.min(remaining,buf.length));if(n<0)throw new java.io.EOFException();remaining-=n;}int len=in.read();if(len<0)throw new java.io.EOFException();byte[] meta=new byte[len*16];new java.io.DataInputStream(in).readFully(meta);String m=new String(meta,java.nio.charset.StandardCharsets.UTF_8);java.util.regex.Matcher match=java.util.regex.Pattern.compile("StreamTitle='(.*?)';").matcher(m);if(match.find()&&!match.group(1).trim().isEmpty())return new org.json.JSONObject().put("title",match.group(1).trim());}}finally{c.disconnect();}
 throw new java.io.IOException("No stream metadata");}
 private static String pick(org.json.JSONObject j,String... keys){for(String k:keys){Object v=j.opt(k);if(v instanceof String&&!((String)v).trim().isEmpty())return ((String)v).trim();}return "";}
 private static String first(String... values){for(String v:values)if(v!=null&&!v.isEmpty())return v;return "";}
 private static byte[] read(String url,int limit)throws Exception{
 java.net.HttpURLConnection c=(java.net.HttpURLConnection)new java.net.URL(url).openConnection();c.setConnectTimeout(5000);c.setReadTimeout(5000);c.setUseCaches(false);c.setRequestProperty("Cache-Control","no-cache");c.setRequestProperty("User-Agent","RadioSchipluiden/1.5 Android");c.setRequestProperty("Accept","*/*");
 try(java.io.InputStream in=c.getInputStream();java.io.ByteArrayOutputStream out=new java.io.ByteArrayOutputStream()){byte[] buf=new byte[8192];int n;while((n=in.read(buf))!=-1){if(out.size()+n>limit)throw new java.io.IOException("Too large");out.write(buf,0,n);}return out.toByteArray();}finally{c.disconnect();}}
 private static org.json.JSONObject readMetadata(String url)throws Exception{
 Object o=new org.json.JSONTokener(new String(read(url,262144),java.nio.charset.StandardCharsets.UTF_8)).nextValue();
 if(o instanceof org.json.JSONArray)o=((org.json.JSONArray)o).opt(0);if(!(o instanceof org.json.JSONObject))throw new java.io.IOException("Invalid JSON");
 org.json.JSONObject j=(org.json.JSONObject)o;Object data=j.opt("data");if(data instanceof org.json.JSONArray)data=((org.json.JSONArray)data).opt(0);return data instanceof org.json.JSONObject?(org.json.JSONObject)data:j;}
 private synchronized android.graphics.Bitmap fallbackCover(){
 if(defaultCover!=null)return defaultCover;
 android.graphics.Bitmap b=android.graphics.Bitmap.createBitmap(384,384,android.graphics.Bitmap.Config.ARGB_8888);
 android.graphics.Canvas c=new android.graphics.Canvas(b);c.drawColor(0xff183c2b);
 android.graphics.drawable.Drawable d=getDrawable(R.drawable.original_banner);
 if(d!=null){int w=Math.max(1,d.getIntrinsicWidth()),h=Math.max(1,d.getIntrinsicHeight());float scale=Math.min(384f/w,384f/h);int dw=Math.round(w*scale),dh=Math.round(h*scale);d.setBounds((384-dw)/2,(384-dh)/2,(384+dw)/2,(384+dh)/2);d.draw(c);}
 defaultCover=b;return b;}
 private static android.graphics.Bitmap downloadCover(String url){
 try{
 if(url.startsWith("//"))url="https:"+url;
 if(!url.startsWith("https://"))return null;
 byte[] raw=read(url,4194304);
 android.graphics.BitmapFactory.Options o=new android.graphics.BitmapFactory.Options();o.inJustDecodeBounds=true;android.graphics.BitmapFactory.decodeByteArray(raw,0,raw.length,o);
 if(o.outWidth<48||o.outHeight<48)return null;
 o.inSampleSize=Math.max(1,(Math.max(o.outWidth,o.outHeight)+511)/512);o.inJustDecodeBounds=false;
 android.graphics.Bitmap b=android.graphics.BitmapFactory.decodeByteArray(raw,0,raw.length,o);
 if(b==null)return null;
 int min=255,max=0;
 for(int y=0;y<8;y++)for(int x=0;x<8;x++){int p=b.getPixel(x*(b.getWidth()-1)/7,y*(b.getHeight()-1)/7);int v=(android.graphics.Color.red(p)+android.graphics.Color.green(p)+android.graphics.Color.blue(p))/3;min=Math.min(min,v);max=Math.max(max,v);}
 if(max-min<12)return null;
 return b;
 }catch(Exception e){return null;}}
 private static android.graphics.Bitmap findCover(org.json.JSONObject j,String artist,String title){
 String provided=pick(j,"currenttrack_artwork","artwork","cover","albumart","album_art","artwork_url","cover_url","image","art","albumArtUrl","image_url","artworkUrl","coverUrl");
 if(!provided.isEmpty()){
 if(provided.startsWith("/")&&!provided.startsWith("//"))provided="https://c40.radioboss.fm"+provided;
 android.graphics.Bitmap b=downloadCover(provided);if(b!=null)return b;}
 android.graphics.Bitmap cloud=downloadCover("https://c40.radioboss.fm/w/artwork/298.jpg?ts="+System.currentTimeMillis());
 // Search the exact track as well: RadioBOSS can return its default station artwork.
 if(!artist.isEmpty()&&!title.isEmpty())try{
 String term=java.net.URLEncoder.encode(artist+" "+title,"UTF-8");
 org.json.JSONObject lookup=readMetadata("https://itunes.apple.com/search?country=NL&media=music&entity=song&limit=15&term="+term);
 org.json.JSONArray results=lookup.optJSONArray("results");
 if(results!=null)for(int i=0;i<results.length();i++){
 org.json.JSONObject r=results.optJSONObject(i);
 if(r!=null&&normalize(r.optString("artistName")).equals(normalize(artist))&&normalize(r.optString("trackName")).equals(normalize(title))){
 String url=r.optString("artworkUrl100").replace("100x100bb","400x400bb");if(url.startsWith("http://"))url="https://"+url.substring(7);
 android.graphics.Bitmap b=downloadCover(url);if(b!=null)return b;
 }}
 }catch(Exception ignored){}
 return cloud;
 }
 private MediaSession session; private MediaPlayer player; private AudioManager audio; private int generation;
 private boolean wanted=false; private int retryCount=0; private long lastProgress=0; private int lastPosition=-1;
 private final Handler playbackHandler=new Handler(Looper.getMainLooper());
 private final Runnable reconnect=()->{if(wanted)connectStream();};
 private final Runnable watchdog=new Runnable(){public void run(){if(!wanted)return;
 if(player!=null){try{int pos=player.getCurrentPosition();if(pos!=lastPosition){lastPosition=pos;lastProgress=SystemClock.elapsedRealtime();}}catch(Exception ignored){}
 if(SystemClock.elapsedRealtime()-lastProgress>45000){scheduleReconnect();return;}}
 playbackHandler.postDelayed(this,5000);
 }};
 private void releasePlayer(){generation++;if(player!=null){player.release();player=null;}}
 private void scheduleReconnect(){if(!wanted)return;releasePlayer();playbackHandler.removeCallbacks(watchdog);playbackHandler.removeCallbacks(reconnect);state(PlaybackState.STATE_BUFFERING);long delay=Math.min(30000L,2000L*(1L<<Math.min(retryCount++,4)));playbackHandler.postDelayed(reconnect,delay);}
 private void connectStream(){if(!wanted)return;releasePlayer();final int g=++generation;try{
 player=new MediaPlayer();player.setWakeMode(this,PowerManager.PARTIAL_WAKE_LOCK);
 player.setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build());
 player.setDataSource("https://c40.radioboss.fm:8298/stream");
 player.setOnPreparedListener(p->{if(g==generation&&wanted){p.start();retryCount=0;lastProgress=SystemClock.elapsedRealtime();state(PlaybackState.STATE_PLAYING);}});
 player.setOnErrorListener((p,w,e)->{if(g==generation)scheduleReconnect();return true;});
 player.setOnCompletionListener(p->{if(g==generation)scheduleReconnect();});
 lastProgress=SystemClock.elapsedRealtime();lastPosition=-1;state(PlaybackState.STATE_BUFFERING);player.prepareAsync();
 playbackHandler.removeCallbacks(watchdog);playbackHandler.postDelayed(watchdog,5000);
 }catch(Exception e){scheduleReconnect();}}

 private final AudioManager.OnAudioFocusChangeListener focus = change -> { if(change==AudioManager.AUDIOFOCUS_LOSS) stopRadio(); else if(change==AudioManager.AUDIOFOCUS_LOSS_TRANSIENT){if(player!=null&&player.isPlaying())player.pause();} else if(change==AudioManager.AUDIOFOCUS_GAIN&&wanted&&player!=null){try{player.start();}catch(Exception ignored){}} };
 @Override public void onCreate(){super.onCreate(); audio=(AudioManager)getSystemService(AUDIO_SERVICE);
 session=new MediaSession(this,"RadioSchipluiden"); session.setFlags(MediaSession.FLAG_HANDLES_MEDIA_BUTTONS|MediaSession.FLAG_HANDLES_TRANSPORT_CONTROLS);
 session.setCallback(new MediaSession.Callback(){public void onPlay(){playRadio();} public void onPlayFromMediaId(String id,Bundle e){playRadio();} public void onPlayFromSearch(String q,Bundle e){playRadio();} public void onPause(){stopRadio();} public void onStop(){stopRadio();}});
 currentCover=fallbackCover();publishMetadata();
 setSessionToken(session.getSessionToken()); session.setActive(true); state(PlaybackState.STATE_STOPPED); metadataHandler.post(metadataTick);
 if(Build.VERSION.SDK_INT>=26)((NotificationManager)getSystemService(NOTIFICATION_SERVICE)).createNotificationChannel(new NotificationChannel("radio","Radio Schipluiden",NotificationManager.IMPORTANCE_LOW));
 }
 @Override public BrowserRoot onGetRoot(String pkg,int uid,Bundle hints){return new BrowserRoot("root",null);}
 @Override public void onLoadChildren(String parent,Result<List<MediaBrowser.MediaItem>> result){List<MediaBrowser.MediaItem> items=new ArrayList<>();if("root".equals(parent))items.add(new MediaBrowser.MediaItem(new MediaDescription.Builder().setMediaId("stations").setTitle("Radio Schipluiden").build(),MediaBrowser.MediaItem.FLAG_BROWSABLE));if("stations".equals(parent))items.add(new MediaBrowser.MediaItem(new MediaDescription.Builder().setMediaId("live").setTitle(currentTitle).setSubtitle(currentArtist).setIconBitmap(currentCover).build(),MediaBrowser.MediaItem.FLAG_PLAYABLE));result.sendResult(items);}
 private void state(int s){session.setPlaybackState(new PlaybackState.Builder().setActions(PlaybackState.ACTION_PLAY|PlaybackState.ACTION_PAUSE|PlaybackState.ACTION_STOP|PlaybackState.ACTION_PLAY_PAUSE|PlaybackState.ACTION_PLAY_FROM_MEDIA_ID|PlaybackState.ACTION_PLAY_FROM_SEARCH).setActiveQueueItemId(1L).setState(s,PlaybackState.PLAYBACK_POSITION_UNKNOWN,s==PlaybackState.STATE_PLAYING?1:0).build());}
 private void notification(){Notification.Builder b=Build.VERSION.SDK_INT>=26?new Notification.Builder(this,"radio"):new Notification.Builder(this);Intent i=new Intent(this,RadioService.class).setAction("STOP");PendingIntent pi=PendingIntent.getService(this,1,i,PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);b.setSmallIcon(R.drawable.radio).setContentTitle(currentTitle).setContentText(currentArtist).setLargeIcon(currentCover).setStyle(new Notification.MediaStyle().setMediaSession(session.getSessionToken())).addAction(android.R.drawable.ic_media_pause,"Stop",pi).setOngoing(true);startForeground(298,b.build());}
 @Override public int onStartCommand(Intent i,int flags,int id){if(i!=null&&"STOP".equals(i.getAction()))stopRadio();return START_NOT_STICKY;}
 private void playRadio(){if(wanted)return;try{notification();if(audio.requestAudioFocus(focus,AudioManager.STREAM_MUSIC,AudioManager.AUDIOFOCUS_GAIN)!=AudioManager.AUDIOFOCUS_REQUEST_GRANTED){stopRadio();return;}wanted=true;retryCount=0;connectStream();}catch(Exception e){stopRadio();state(PlaybackState.STATE_ERROR);}}
 private void stopRadio(){wanted=false;playbackHandler.removeCallbacksAndMessages(null);releasePlayer();if(audio!=null)audio.abandonAudioFocus(focus);if(session!=null)state(PlaybackState.STATE_STOPPED);stopForeground(true);}
 @Override public void onDestroy(){metadataClosed=true;metadataHandler.removeCallbacksAndMessages(null);metadataIo.shutdownNow();stopRadio();session.release();super.onDestroy();}
}