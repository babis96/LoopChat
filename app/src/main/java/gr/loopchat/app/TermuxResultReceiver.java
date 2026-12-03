package gr.loopchat.app;
import android.content.*;
import android.net.Uri;
import java.util.List;

/** Explicit non-exported destination for one-shot Termux result tokens. */
public final class TermuxResultReceiver extends BroadcastReceiver {
 @Override public void onReceive(Context c,Intent i){
  if(i==null||!"gr.loopchat.app.TERMUX_RESULT".equals(i.getAction()))return;
  Uri u=i.getData();if(u==null||!"loopchat-result".equals(u.getScheme())||!"local".equals(u.getHost()))return;
  List<String> parts=u.getPathSegments();if(parts.size()!=2)return;
  try{TermuxResults.finish(c,TermuxActions.Action.valueOf(parts.get(0)),parts.get(1),i.getBundleExtra("result"));}catch(RuntimeException ignored){}
 }
}
