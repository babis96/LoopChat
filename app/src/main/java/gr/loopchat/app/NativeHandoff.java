package gr.loopchat.app;
import android.app.Activity;
import android.app.AlertDialog;
import android.widget.Toast;
import java.util.Arrays;
import android.content.Intent;
import android.content.ActivityNotFoundException;

/** Foreground, user-initiated launch only. No chat inspection or automatic sending. */
final class NativeHandoff {
 static final String PACKAGE = "com.openai.chatgpt";
 private NativeHandoff() {}
 static boolean isPromptLabel(String label) {
  return Arrays.asList("LoopChat final review","LoopChat task","LoopChat mission prompt","LoopChat plan","LoopChat amendment","LoopChat replan","LoopChat intake","LoopChat decomposition","LoopChat portfolio","LoopChat batch","LoopChat Quick Work").contains(label);
 }
 static void offer(Activity activity) {
  if(activity.isFinishing()||activity.isDestroyed())return;
  new AlertDialog.Builder(activity).setTitle("Prompt έτοιμο")
   .setMessage("Η εντολή είναι στο πρόχειρο. Άνοιξε τη σωστή συνομιλία, επικόλλησε και έλεγξε πριν στείλεις. Καμία αυτόματη αποστολή ή επιβεβαίωση εκτέλεσης.")
   .setPositiveButton("Άνοιγμα ChatGPT",(d,w)->{if(!open(activity))Toast.makeText(activity,"Δεν βρέθηκε διαθέσιμο ChatGPT. Το prompt παραμένει στο πρόχειρο.",Toast.LENGTH_LONG).show();})
   .setNegativeButton("Παραμονή",null).show();
 }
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
