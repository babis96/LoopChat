package gr.loopchat.app;
import android.app.Activity;
import android.app.PendingIntent;
import android.os.Build;
import android.net.Uri;
import java.util.UUID;
import android.app.AlertDialog;
import android.content.*;
import android.content.pm.PackageManager;
import android.widget.Toast;

/** Fixed read-only diagnostics. No imported commands, shell, external triggers, or output upload. */
final class TermuxActions {
 static final String PERMISSION="com.termux.permission.RUN_COMMAND";
 enum Action {
  TEST("Δοκιμή σύνδεσης","echo","TB_ACTION_OK"),
  ARCH("Αρχιτεκτονική συσκευής","uname","-m"),
  DISK("Διαθέσιμος χώρος Termux","df","-h",".");
  final String label,bin;
  private final String[] args;
  Action(String label,String bin,String... args){this.label=label;this.bin=bin;this.args=args.clone();}
  String[] arguments(){return args.clone();}
  String preview(){return bin+" "+String.join(" ",args);}
 }
 static Intent intent(Action action){
  if(action==null)throw new IllegalArgumentException("Unknown action");
  return new Intent("com.termux.RUN_COMMAND")
   .setClassName("com.termux","com.termux.app.RunCommandService")
   .putExtra("com.termux.RUN_COMMAND_PATH","$PREFIX/bin/"+action.bin)
   .putExtra("com.termux.RUN_COMMAND_ARGUMENTS",action.arguments())
   .putExtra("com.termux.RUN_COMMAND_WORKDIR","~/")
   .putExtra("com.termux.RUN_COMMAND_BACKGROUND",true);
 }
 static boolean permitted(boolean granted,boolean active,boolean evaluating,boolean running){
  return granted&&!active&&!evaluating&&!running;
 }
 static Intent callback(Context c,Action action,String id){
  return new Intent(c,TermuxResultReceiver.class).setAction("gr.loopchat.app.TERMUX_RESULT")
    .setData(Uri.parse("loopchat-result://local/"+action.name()+"/"+id));
 }
 static void show(Activity a){
  Action[] actions=Action.values();String[] labels=new String[actions.length+2];
  labels[0]="Εκτέλεση όλων των διαγνωστικών";
  for(int i=0;i<actions.length;i++)labels[i+1]=actions[i].label;
  labels[labels.length-1]="Τελευταία αποτελέσματα";
  new AlertDialog.Builder(a).setTitle("TB Actions — τοπικά εργαλεία").setItems(labels,(d,i)->{
   if(i==labels.length-1){results(a);return;}
   confirm(a,i==0?actions:new Action[]{actions[i-1]});
  }).setNegativeButton("Κλείσιμο",null).show();
 }
 private static void results(Activity a){
  new AlertDialog.Builder(a).setTitle("Αποτελέσματα Termux").setMessage(TermuxResults.report(a))
   .setPositiveButton("Ανανέωση",(d,i)->results(a)).setNeutralButton("Αντιγραφή",(d,i)->{
    ClipboardManager cm=(ClipboardManager)a.getSystemService(Context.CLIPBOARD_SERVICE);
    cm.setPrimaryClip(ClipData.newPlainText("TB Actions results",TermuxResults.report(a)));
   }).setNegativeButton("Κλείσιμο",null).show();
 }
 private static void confirm(Activity a,Action[] actions){
  StringBuilder preview=new StringBuilder("Εντολές:\n");
  for(Action action:actions)preview.append(action.preview()).append("\n");
  preview.append("\nΜόνο ανάγνωση. Μία έγκριση για τις συγκεκριμένες εντολές. Τα αποτελέσματα αποθηκεύονται μόνο τοπικά, μέχρι την επόμενη εκτέλεση. Δεν αποστέλλονται αυτόματα.");
  if(TermuxResults.pending(a))preview.append("\n\nΥπάρχει αβέβαιη προηγούμενη εκτέλεση. Μη συνεχίσεις αν δεν την έχεις ελέγξει. Νέα εκτέλεση απορρίπτεται όσο εκκρεμεί.");
  new AlertDialog.Builder(a).setTitle("Έγκριση διαγνωστικών").setMessage(preview)
   .setNegativeButton("Άκυρο",null).setPositiveButton("Εκτέλεση στο Termux",(d,i)->run(a,actions)).show();
 }
 private static void run(Activity a,Action[] actions){
  if(a.isFinishing()||a.isDestroyed())return;
  boolean granted=a.checkSelfPermission(PERMISSION)==PackageManager.PERMISSION_GRANTED;
  MainActivity owner=LoopService.owner.get();
  if(!permitted(granted,owner!=null&&owner.active(),owner!=null&&owner.evaluating(),LoopService.runningSession!=-1)){
   String msg=granted?"Παύσε πρώτα την ενεργή συνεδρία.":"Απαιτείται εγκατεστημένο Termux, άδεια Run commands στις ρυθμίσεις του LoopChat και allow-external-apps στο Termux. Η άδεια έχει ευρύ πεδίο: ενεργοποίησέ την μόνο αν εμπιστεύεσαι την εγκατάσταση. Μετά επίλεξε ξανά την εντολή.";
   new AlertDialog.Builder(a).setTitle("Δεν εκτελέστηκε").setMessage(msg).setPositiveButton("OK",null).show();return;
  }
  String id=UUID.randomUUID().toString();
  if(!TermuxResults.begin(a,actions,id)){
   new AlertDialog.Builder(a).setTitle("Δεν ξεκίνησε νέα εργασία").setMessage("Εκκρεμεί προηγούμενη εκτέλεση ή απέτυχε η αποθήκευση. Έλεγξε πρώτα το Termux. Μην επαναλαμβάνεις αβέβαιες εργασίες.")
    .setNeutralButton("Σήμανση ως αβέβαιη",(d,i)->new AlertDialog.Builder(a).setTitle("Έχεις ελέγξει τις εκκρεμείς εντολές;").setMessage("Δεν ακυρώνει εντολές στο Termux. Τα καθυστερημένα αποτελέσματα δεν θα γίνουν δεκτά.")
      .setNegativeButton("Άκυρο",null).setPositiveButton("Σήμανση UNKNOWN",(x,y)->{TermuxResults.abandon(a);results(a);}).show())
    .setPositiveButton("Αποτελέσματα",(d,i)->results(a)).show();return;
  }
  for(Action action:actions){
   PendingIntent pending=null;
   try{
    pending=PendingIntent.getBroadcast(a,0,callback(a,action,id),PendingIntent.FLAG_ONE_SHOT|(Build.VERSION.SDK_INT>=31?PendingIntent.FLAG_MUTABLE:0));
    if(a.startService(intent(action).putExtra("com.termux.RUN_COMMAND_PENDING_INTENT",pending))==null)throw new IllegalStateException("Service not found");
   }catch(RuntimeException e){
    if(pending!=null)pending.cancel();
    TermuxResults.finish(a,action,id,null);
   }
  }
  results(a);
 }
}
