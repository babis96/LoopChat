package gr.loopchat.app;
import android.app.Activity;
import android.content.Intent;
import android.content.ActivityNotFoundException;

/** Foreground, user-initiated launch only. No chat inspection or automatic sending. */
final class NativeHandoff {
 static final String PACKAGE = "com.openai.chatgpt";
 private NativeHandoff() {}
 static boolean available(Activity activity) {
  try { return activity.getPackageManager().getLaunchIntentForPackage(PACKAGE)!=null; }
  catch(SecurityException e){return false;}
 }
 static boolean open(Activity activity) {
  try {
   Intent intent=activity.getPackageManager().getLaunchIntentForPackage(PACKAGE);
   if(intent==null)return false;
   intent.setPackage(PACKAGE);
   activity.startActivity(intent);
   return true;
  } catch(ActivityNotFoundException|SecurityException e){return false;}
 }
}
