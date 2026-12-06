package nl.radioschipluiden.app;
import android.content.Context;
import com.google.android.gms.cast.CastMediaControlIntent;
import com.google.android.gms.cast.framework.*;
import java.util.List;
public class CastOptions implements OptionsProvider {
 public com.google.android.gms.cast.framework.CastOptions getCastOptions(Context c){return new com.google.android.gms.cast.framework.CastOptions.Builder().setReceiverApplicationId(CastMediaControlIntent.DEFAULT_MEDIA_RECEIVER_APPLICATION_ID).build();}
 public List<SessionProvider> getAdditionalSessionProviders(Context c){return null;}
}