package gr.loopchat.app;
import android.app.Activity;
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
   .putExtra("com.termux.RUN_COMMAND_BACKGROUND",false)
   .putExtra("com.termux.RUN_COMMAND_SESSION_ACTION","0");
 }
 static boolean permitted(boolean granted,boolean active,boolean evaluating,boolean running){
  return granted&&!active&&!evaluating&&!running;
 }
 static void show(Activity a){
  Action[] actions=Action.values();String[] labels=new String[actions.length];
  for(int i=0;i<actions.length;i++)labels[i]=actions[i].label;
  new AlertDialog.Builder(a).setTitle("TB Actions — τοπικά εργαλεία").setItems(labels,(d,i)->confirm(a,actions[i])).setNegativeButton("Κλείσιμο",null).show();
 }
 private static void confirm(Activity a,Action action){
  new AlertDialog.Builder(a).setTitle(action.label).setMessage("Εντολή: "+action.preview()+"\n\nΜόνο ανάγνωση. Εκτέλεση στο Termux μετά από δική σου επιβεβαίωση. Δεν συλλέγεται ούτε αποστέλλεται αποτέλεσμα.")
   .setNegativeButton("Άκυρο",null).setPositiveButton("Εκτέλεση στο Termux",(d,i)->run(a,action)).show();
 }
 private static void run(Activity a,Action action){
  if(a.isFinishing()||a.isDestroyed())return;
  boolean granted=a.checkSelfPermission(PERMISSION)==PackageManager.PERMISSION_GRANTED;
  MainActivity owner=LoopService.owner.get();
  if(!permitted(granted,owner!=null&&owner.active(),owner!=null&&owner.evaluating(),LoopService.runningSession!=-1)){
   String msg=granted?"Παύσε πρώτα την ενεργή συνεδρία.":"Απαιτείται εγκατεστημένο Termux, άδεια Run commands στις ρυθμίσεις του LoopChat και allow-external-apps στο Termux. Η άδεια έχει ευρύ πεδίο: ενεργοποίησέ την μόνο αν εμπιστεύεσαι την εγκατάσταση. Μετά επίλεξε ξανά την εντολή.";
   new AlertDialog.Builder(a).setTitle("Δεν εκτελέστηκε").setMessage(msg).setPositiveButton("OK",null).show();return;
  }
  try{
   ComponentName result=a.startService(intent(action));
   Toast.makeText(a,result==null?"Δεν βρέθηκε υπηρεσία Termux":"Αίτημα προς Termux — έλεγξε το τερματικό ή την ειδοποίηση. Η εκτέλεση δεν έχει επιβεβαιωθεί.",Toast.LENGTH_LONG).show();
  }catch(RuntimeException e){Toast.makeText(a,"Δεν ξεκίνησε το Termux. Έλεγξε εγκατάσταση και άδειες.",Toast.LENGTH_LONG).show();}
 }
}
