package gr.loopchat.app;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.*;
import android.os.Bundle;
import android.widget.Toast;

/** Handles only a marker that the user explicitly selects and shares. No automatic chat reading or send. */
public final class NativeMarkerShare extends Activity {
 static NativeChatPrompt.Marker received(String action,String mime,CharSequence value) {
  if(!Intent.ACTION_SEND.equals(action)&&!Intent.ACTION_PROCESS_TEXT.equals(action))return NativeChatPrompt.Marker.UNKNOWN;
  if(!"text/plain".equals(mime)||value==null||value.length()>64)return NativeChatPrompt.Marker.UNKNOWN;
  return NativeChatPrompt.marker(value.toString());
 }
 /** Preserve routing identity for Android lifecycle; discard shared payload and ClipData. */
 static Intent sanitized(Intent incoming){
  if(incoming==null)return new Intent();
  Intent clean=incoming.cloneFilter();
  clean.replaceExtras((Bundle)null);
  clean.setClipData(null);
  return clean;
 }
 private boolean busy(){
  MainActivity owner=LoopService.owner.get();
  return NativeWorkspaceActivity.blocked(owner!=null&&owner.active(),owner!=null&&owner.evaluating(),LoopService.runningSession!=-1);
 }
 @Override public void onCreate(Bundle b){
  super.onCreate(b);
  if(busy()){Toast.makeText(this,"Πάτησε Παύση στο Classic Loop.",Toast.LENGTH_LONG).show();finish();return;}
  NativeChatPrompt.Marker result=NativeChatPrompt.Marker.UNKNOWN;
  try{
   Intent i=getIntent();if(i!=null){
    String key=Intent.ACTION_PROCESS_TEXT.equals(i.getAction())?Intent.EXTRA_PROCESS_TEXT:Intent.EXTRA_TEXT;
    result=received(i.getAction(),i.getType(),i.getCharSequenceExtra(key));
   }
  }catch(RuntimeException ignored){}
  // Do not retain, log or forward the incoming text; only the enum is used.
  setIntent(sanitized(getIntent()));
  AlertDialog.Builder d=new AlertDialog.Builder(this).setTitle("LoopChat — σήμα ΤΒ").setOnCancelListener(x->finish());
  if(result==NativeChatPrompt.Marker.CONTINUE){
   d.setMessage("Επιλέχθηκε TB_CONTINUE. Επιβεβαίωσε ότι η απάντηση έχει ολοκληρωθεί στη σωστή συνομιλία και δεν υπάρχει εκκρεμής προηγούμενη αποστολή. Η επόμενη εντολή θα αντιγραφεί μόνο στο πρόχειρο. Εσύ την επικολλάς και τη στέλνεις.")
    .setPositiveButton("Επιβεβαίωση και αντιγραφή",(x,w)->{if(!busy()){ClipboardManager cm=(ClipboardManager)getSystemService(Context.CLIPBOARD_SERVICE);cm.setPrimaryClip(ClipData.newPlainText("LoopChat Native TB",NativeChatPrompt.continuation("TB_CONTINUE")));Toast.makeText(this,"Αντιγράφηκε — επικόλληση από εσένα",Toast.LENGTH_SHORT).show();}finish();})
    .setNegativeButton("Άκυρο",(x,w)->finish());
  }else{
   d.setMessage(result==NativeChatPrompt.Marker.COMPLETE?"Το επιλεγμένο σήμα είναι TB_COMPLETE. Δεν προετοιμάζεται νέα εντολή.":result==NativeChatPrompt.Marker.BLOCKED?"Το επιλεγμένο σήμα είναι TB_BLOCKED. Έλεγξε το εμπόδιο.":"Επίλεξε και κοινοποίησε μόνο το τελευταίο σήμα (όχι σύνδεσμο ή ολόκληρη απάντηση). Δεν έγινε αποστολή.")
    .setPositiveButton("Κλείσιμο",(x,w)->finish());
  }
  d.show();
 }
}
