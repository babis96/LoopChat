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
  String[] states=TermuxResults.states(a);ActionRouter.Next next=ActionRouter.choose(states);
  AlertDialog.Builder builder=new AlertDialog.Builder(a).setTitle("TB Actions — επόμενη ενέργεια")
   .setMessage(TermuxResults.report(a)+"\n\n"+ActionRouter.label(next)).setNegativeButton("Κλείσιμο",null);
  if(next==ActionRouter.Next.CHECK_PENDING){
   builder.setPositiveButton("Ανανέωση",(d,i)->show(a));
   builder.setNeutralButton("Διευκρίνιση εκκρεμότητας",(d,i)->reconcile(a,states));
  }else if(next==ActionRouter.Next.REVIEW_RESULTS){
   builder.setNeutralButton("Αντιγραφή αναφοράς",(d,i)->copyReport(a));
  }else if(next!=ActionRouter.Next.INVALID){
   builder.setPositiveButton(ActionRouter.label(next),(d,i)->{
    if(!java.util.Arrays.equals(states,TermuxResults.states(a))){show(a);return;}
    if(next==ActionRouter.Next.APPROVE_TEST)confirm(a,new Action[]{Action.TEST},states);
    else if(next==ActionRouter.Next.APPROVE_REMAINING){
     java.util.ArrayList<Action> selected=new java.util.ArrayList<>();
     Action[] actions=Action.values();for(int j=0;j<actions.length;j++)if("NOT_RUN".equals(states[j]))selected.add(actions[j]);
     confirm(a,selected.toArray(new Action[0]),states);
    }else if(next==ActionRouter.Next.REVIEW_FAILURE)reviewFailure(a,states);
   });
  }
  builder.show();
 }
 private static void copyReport(Activity a){
  ClipboardManager cm=(ClipboardManager)a.getSystemService(Context.CLIPBOARD_SERVICE);
  cm.setPrimaryClip(ClipData.newPlainText("TB Actions results",TermuxResults.report(a)));
 }
 private static void reconcile(Activity a,String[] states){
  new AlertDialog.Builder(a).setTitle("Έλεγχος προηγούμενης εκτέλεσης")
   .setMessage("Έλεγξε πρώτα το Termux. Η σήμανση UNKNOWN δεν ακυρώνει τυχόν εκτέλεση και απορρίπτει καθυστερημένα αποτελέσματα.")
   .setNegativeButton("Άκυρο",null).setPositiveButton("Σήμανση UNKNOWN",(d,i)->{
    if(java.util.Arrays.equals(states,TermuxResults.states(a)))TermuxResults.abandon(a);
    show(a);
   }).show();
 }
 private static void reviewFailure(Activity a,String[] states){
  int[] indices=ActionRouter.retrySelection(states);
  if(indices.length==0){new AlertDialog.Builder(a).setTitle("Απαιτείται έλεγχος").setMessage("Δεν υπάρχει ασφαλής πρόταση επανεκτέλεσης. Έλεγξε τα τοπικά αποτελέσματα.").setPositiveButton("Κλείσιμο",null).show();return;}
  Action[] selected=new Action[indices.length];for(int i=0;i<indices.length;i++)selected[i]=Action.values()[indices[i]];
  new AlertDialog.Builder(a).setTitle("Διάγνωση και επανέλεγχος").setMessage(TermuxResults.report(a)+"\n\nΈλεγξε εγκατάσταση, άδειες και αν ολοκληρώθηκαν οι προηγούμενες εντολές. Επανέλεγχος μόνο των συγκεκριμένων διαγνωστικών ανάγνωσης. Καμία αυτόματη επανάληψη.")
   .setNegativeButton("Κλείσιμο",null).setPositiveButton("Έλεγξα — προετοιμασία επανελέγχου",(d,i)->confirm(a,selected,states)).show();
 }
 private static void results(Activity a){show(a);}
 private static void confirm(Activity a,Action[] actions,String[] expected){
  if(actions.length==0||!java.util.Arrays.equals(expected,TermuxResults.states(a))){show(a);return;}
  StringBuilder preview=new StringBuilder("Εντολές:\n");
  for(Action action:actions)preview.append(action.preview()).append("\n");
  preview.append("\nΜόνο ανάγνωση. Μία έγκριση για τις συγκεκριμένες εντολές. Τα αποτελέσματα αποθηκεύονται μόνο τοπικά, μέχρι την επόμενη εκτέλεση. Δεν αποστέλλονται αυτόματα.");
  new AlertDialog.Builder(a).setTitle("Έγκριση διαγνωστικών").setMessage(preview)
   .setNegativeButton("Άκυρο",null).setPositiveButton("Εκτέλεση στο Termux",(d,i)->{
    if(java.util.Arrays.equals(expected,TermuxResults.states(a)))run(a,actions);else show(a);
   }).show();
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
