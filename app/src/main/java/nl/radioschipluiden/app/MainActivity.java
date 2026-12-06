package nl.radioschipluiden.app;
import android.os.Bundle;
import android.content.ComponentName;
import android.media.browse.MediaBrowser;
import android.media.session.MediaController;
import android.media.MediaMetadata;
import android.media.session.PlaybackState;
import android.widget.*;
import android.graphics.Color;
import android.view.Gravity;
import androidx.appcompat.app.AppCompatActivity;
import androidx.mediarouter.app.MediaRouteButton;
import com.google.android.gms.cast.framework.*;
import com.google.android.gms.cast.*;
public class MainActivity extends AppCompatActivity {
 MediaBrowser browser; MediaController controller; TextView title,artist; ImageView cover; Button play; CastContext cast;
 final MediaController.Callback callback=new MediaController.Callback(){public void onMetadataChanged(MediaMetadata m){show(m);} public void onPlaybackStateChanged(PlaybackState s){play.setText(s!=null&&(s.getState()==3||s.getState()==6)?"Pauzeren":"Luister live");}};
 final SessionManagerListener<CastSession> listener=new SessionManagerListener<CastSession>(){
 public void onSessionStarting(CastSession s){} public void onSessionStarted(CastSession s,String id){load(s);} public void onSessionStartFailed(CastSession s,int e){} public void onSessionEnding(CastSession s){} public void onSessionEnded(CastSession s,int e){} public void onSessionResuming(CastSession s,String id){} public void onSessionResumed(CastSession s,boolean b){} public void onSessionResumeFailed(CastSession s,int e){} public void onSessionSuspended(CastSession s,int e){} };
 void load(CastSession s){if(s.getRemoteMediaClient()==null)return; com.google.android.gms.cast.MediaMetadata m=new com.google.android.gms.cast.MediaMetadata(com.google.android.gms.cast.MediaMetadata.MEDIA_TYPE_MUSIC_TRACK);m.putString(com.google.android.gms.cast.MediaMetadata.KEY_TITLE,title.getText().toString());m.putString(com.google.android.gms.cast.MediaMetadata.KEY_ARTIST,artist.getText().toString());s.getRemoteMediaClient().load(new MediaLoadRequestData.Builder().setMediaInfo(new MediaInfo.Builder("https://c40.radioboss.fm:8298/stream").setContentType("audio/mpeg").setStreamType(MediaInfo.STREAM_TYPE_LIVE).setMetadata(m).build()).setAutoplay(true).build());if(controller!=null)controller.getTransportControls().pause();}
 void show(MediaMetadata m){if(m==null)return;title.setText(m.getString(MediaMetadata.METADATA_KEY_TITLE));artist.setText(m.getString(MediaMetadata.METADATA_KEY_ARTIST));if(m.getBitmap(MediaMetadata.METADATA_KEY_ART)!=null)cover.setImageBitmap(m.getBitmap(MediaMetadata.METADATA_KEY_ART));}
 TextView label(String t,int size){TextView v=new TextView(this);v.setText(t);v.setTextSize(size);v.setTextColor(0xffffe2a2);v.setGravity(Gravity.CENTER);return v;}
 public void onCreate(Bundle b){super.onCreate(b);ScrollView scroll=new ScrollView(this);LinearLayout l=new LinearLayout(this);l.setOrientation(1);l.setGravity(Gravity.CENTER_HORIZONTAL);l.setPadding(24,36,24,36);l.setBackgroundColor(0xff351016);scroll.addView(l);setContentView(scroll);ImageView banner=new ImageView(this);banner.setImageResource(R.drawable.original_banner);banner.setAdjustViewBounds(true);l.addView(banner,new LinearLayout.LayoutParams(-1,-2));l.addView(label("❄ Radio Schipluiden ❄",26));l.addView(label("LIVE ON AIR",16));cover=new ImageView(this);cover.setImageResource(R.drawable.original_banner);l.addView(cover,new LinearLayout.LayoutParams(480,480));title=label("Radio Schipluiden",24);artist=label("Live radio",18);l.addView(title);l.addView(artist);play=new Button(this);play.setText("Luister live");l.addView(play);MediaRouteButton route=new MediaRouteButton(this);l.addView(route,new LinearLayout.LayoutParams(100,100));try{cast=CastContext.getSharedInstance(this);CastButtonFactory.setUpMediaRouteButton(this,route);cast.getSessionManager().addSessionManagerListener(listener,CastSession.class);}catch(Exception e){l.addView(label("Cast niet beschikbaar",14));}
 play.setOnClickListener(v->{CastSession s=cast==null?null:cast.getSessionManager().getCurrentCastSession();if(s!=null&&s.isConnected()){if(s.getRemoteMediaClient().isPlaying())s.getRemoteMediaClient().pause();else load(s);return;}if(controller==null)return;PlaybackState state=controller.getPlaybackState();if(state!=null&&(state.getState()==3||state.getState()==6))controller.getTransportControls().pause();else controller.getTransportControls().play();});
 browser=new MediaBrowser(this,new ComponentName(this,RadioService.class),new MediaBrowser.ConnectionCallback(){public void onConnected(){controller=new MediaController(MainActivity.this,browser.getSessionToken());controller.registerCallback(callback);show(controller.getMetadata());callback.onPlaybackStateChanged(controller.getPlaybackState());}},null);browser.connect();}
 protected void onDestroy(){if(cast!=null)cast.getSessionManager().removeSessionManagerListener(listener,CastSession.class);if(controller!=null)controller.unregisterCallback(callback);if(browser!=null)browser.disconnect();super.onDestroy();}
}