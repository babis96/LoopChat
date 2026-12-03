package gr.loopchat.app;
import android.app.*;
import android.content.*;
import android.os.Bundle;
import android.net.Uri;
import android.widget.*;
import java.io.InputStream;
import java.util.concurrent.atomic.AtomicBoolean;
import org.json.JSONObject;

/** Explicitly selected local file verification, no network or external command. */
final class LocalEvidencePanel {
 static final int REQUEST=192;
 private static final AtomicBoolean BUSY=new AtomicBoolean();
 private final Activity a;
 private String project="",label="",expected="";
 LocalEvidencePanel(Activity a){this.a=a;}
 static boolean valid(String p,String l,String x){return p!=null&&!p.trim().isEmpty()&&p.length()<=100&&l!=null&&!l.trim().isEmpty()&&l.length()<=200&&EvidenceStore.validExpected(x);}
 void save(Bundle b){b.putString("ev.project",project);b.putString("ev.label",label);b.putString("ev.expected",expected);}
 void restore(Bundle b){if(b!=null){String p=b.getString("ev.project",""),l=b.getString("ev.label",""),x=b.getString("ev.expected","");if(valid(p,l,x)){project=p;label=l;expected=x;}}}
 private void toast(String text){if(!a.isFinishing()&&!a.isDestroyed())Toast.makeText(a,text,Toast.LENGTH_LONG).show();}
 void show(){
  LinearLayout box=new LinearLayout(a);box.setOrientation(1);int pad=(int)(16*a.getResources().getDisplayMetrics().density);box.setPadding(pad,pad,pad,pad);
  EditText p=new EditText(a),l=new EditText(a),x=new EditText(a);p.setHint("Έργο");p.setText(ProjectNotes.current(a));l.setHint("Όνομα παραδοτέου");x.setHint("Αναμενόμενο SHA-256");x.setSingleLine(true);box.addView(p);box.addView(l);box.addView(x);
  TextView info=new TextView(a);info.setText("Επιλέγεις εσύ το αρχείο. Έως "+LocalResourcePanel.fileLimitMiB(a)+" MiB, τοπικός υπολογισμός. Το hash πρέπει να προέρχεται από ανεξάρτητη αξιόπιστη πηγή. Συμφωνία hash δεν αποδεικνύει ορθότητα.");box.addView(info);
  AlertDialog dialog=new AlertDialog.Builder(a).setTitle("Ταυτότητα αρχείου").setView(box).setPositiveButton("Επιλογή αρχείου",null).setNeutralButton("Ιστορικό",null).setNegativeButton("Κλείσιμο",null).create();
  dialog.setOnShowListener(v->{
   dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(z->{String name=p.getText().toString().trim();if(name.isEmpty()||name.length()>100){p.setError("1–100 χαρακτήρες");return;}report(name);});
   dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(z->{
    String name=p.getText().toString().trim(),item=l.getText().toString().trim(),hash=x.getText().toString().trim();
    if(!valid(name,item,hash)){x.setError("Έγκυρο έργο, όνομα και 64 δεκαεξαδικοί χαρακτήρες");return;}
    if(BUSY.get()||!project.isEmpty()){toast("Εκκρεμεί άλλος έλεγχος");return;}
    project=name;label=item;expected=hash;
    try{a.startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("*/*").addCategory(Intent.CATEGORY_OPENABLE),REQUEST);dialog.dismiss();}
    catch(RuntimeException e){clear();toast("Δεν άνοιξε ο επιλογέας αρχείου");}
   });
  });dialog.show();
 }
 private void clear(){project="";label="";expected="";}
 void receive(int result,Intent data){
  String p=project,l=label,x=expected;clear();
  Uri uri=data==null?null:data.getData();
  if(result!=Activity.RESULT_OK)return;
  if(uri==null||!"content".equals(uri.getScheme())||!valid(p,l,x)||!BUSY.compareAndSet(false,true)){toast("Δεν ξεκίνησε ο έλεγχος. Επίλεξε ξανά.");return;}
  Context app=a.getApplicationContext();final long limit=LocalResourcePanel.fileLimitBytes(app);toast("Τοπικός έλεγχος SHA-256…");
  new Thread(()->{
   String message;
   try(InputStream in=app.getContentResolver().openInputStream(uri)){
    JSONObject record=EvidenceStore.record(p,l,x,EvidenceStore.hash(in,limit));
    if(!EvidenceStore.add(app,record))throw new IllegalStateException("Storage");
    message=record.optBoolean("match")?"SHA-256 συμφωνεί — αποθηκεύτηκε":"SHA-256 διαφέρει — αποθηκεύτηκε";
   }catch(Exception e){message="Αποτυχία ελέγχου (πρόσβαση, μέγεθος ή αποθήκευση)";}
   finally{BUSY.set(false);}
   final String text=message;a.runOnUiThread(()->toast(text));
  },"local-evidence").start();
 }
 private void report(String p){
  String report=EvidenceStore.report(a,p);
  new AlertDialog.Builder(a).setTitle("Ιστορικό ταυτότητας αρχείων").setMessage(report).setNeutralButton("Αντιγραφή",(d,i)->{
   ClipboardManager c=(ClipboardManager)a.getSystemService(Context.CLIPBOARD_SERVICE);c.setPrimaryClip(ClipData.newPlainText("LoopChat file evidence",report));
  }).setPositiveButton("Κλείσιμο",null).show();
 }
}
