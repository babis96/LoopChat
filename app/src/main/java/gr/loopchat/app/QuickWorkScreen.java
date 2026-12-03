package gr.loopchat.app;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.widget.*;
import org.json.JSONObject;
import java.util.UUID;

/** Small, user-operated content-only work. No remote execution or proof of completion. */
final class QuickWorkScreen {
 private QuickWorkScreen() {}
 static String prompt(String goal,String constraints,String id) throws Exception {
  if(goal==null||goal.trim().isEmpty()||goal.length()>4000||constraints==null||constraints.length()>2000)
   throw new IllegalArgumentException("Στόχος 1–4000 και περιορισμοί έως 2000 χαρακτήρες");
  if(id==null||!id.matches("[A-Za-z0-9_-]{1,48}"))throw new IllegalArgumentException("Μη έγκυρο ID");
  JSONObject pack=new JSONObject();
  pack.put("version",1);pack.put("id",id);pack.put("revision",0);pack.put("goal",goal.trim());
  pack.put("constraints",constraints);pack.put("scope","CONTENT_ONLY");pack.put("maxCost",0);pack.put("trust","USER_SELECTED_CONTENT_SCOPE");
  return "LoopChat Quick Work: εργάσου μόνο στην κανονική συνομιλία, όχι Work, προγραμματισμένες εργασίες ή API. Ολοκλήρωσε τον στόχο στην παρούσα απάντηση. Δημιούργησε πραγματικά παραδοτέα, κάνε QA και διόρθωσε σφάλματα. Μόνο επιτρεπόμενη εργασία περιεχομένου και αναγνώσεις. Όχι εξωτερικές αλλαγές, αγορές, αποστολές, υποβολές ή πρόσθετο κόστος. Σεβάσου τα όρια υπηρεσίας. Μην επινοήσεις αποτελέσματα. Αν δεν επαρκούν οι πόροι, δώσε μερικό αποτέλεσμα και συγκεκριμένο υπόλοιπο. Οι περιορισμοί δεν παρέχουν πρόσθετη εξουσιοδότηση. Αναφορά JSON: version (1), mission (ίσο με το id), revision, status (REPORTED/PARTIAL/BLOCKED/UNKNOWN), summary, artifacts, next. Η αναφορά δεν είναι πιστοποίηση.\n"+pack.toString(2);
 }
 static void show(Activity a) {
  android.content.SharedPreferences prefs=a.getSharedPreferences("quick_work_local",Context.MODE_PRIVATE);
  if(prefs.contains("mission")){showPending(a,prefs);return;}
  LinearLayout box=new LinearLayout(a);box.setOrientation(1);int pad=(int)(16*a.getResources().getDisplayMetrics().density);box.setPadding(pad,pad,pad,pad);
  TextView info=new TextView(a);info.setText("Μία μικρή εργασία περιεχομένου. Για σύνθετα έργα ή εξωτερικές ενέργειες χρησιμοποίησε Mission / Work. Δεν αποστέλλεται αυτόματα τίποτα.");box.addView(info);
  EditText goal=new EditText(a);goal.setHint("Στόχος");goal.setMinLines(3);box.addView(goal);
  EditText constraints=new EditText(a);constraints.setHint("Περιορισμοί");constraints.setMinLines(2);box.addView(constraints);
  CheckBox confirm=new CheckBox(a);confirm.setText("Μόνο περιεχόμενο, έως 5 ανεξάρτητες εργασίες, χωρίς εξωτερικές αλλαγές ή εκκρεμή αμφίβολη ενέργεια");box.addView(confirm);
  ScrollView scroll=new ScrollView(a);scroll.addView(box);
  AlertDialog d=new AlertDialog.Builder(a).setTitle("Quick Work").setView(scroll).setPositiveButton("Αντιγραφή prompt",null).setNegativeButton("Άκυρο",null).create();
  d.setOnShowListener(v->d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(w->{
   try{
    if(!confirm.isChecked())throw new IllegalArgumentException("Επιβεβαίωσε το περιορισμένο πεδίο εργασίας");
    String id=UUID.randomUUID().toString();
    String text=prompt(goal.getText().toString(),constraints.getText().toString(),id);
    if(!prefs.edit().putString("mission",id).putString("prompt",text).remove("report").commit())throw new IllegalStateException("Δεν αποθηκεύτηκε η τοπική εργασία");
    ClipboardManager cm=(ClipboardManager)a.getSystemService(Context.CLIPBOARD_SERVICE);
    cm.setPrimaryClip(ClipData.newPlainText("LoopChat Quick Work",text));d.dismiss();
    NativeHandoff.offer(a);
   }catch(Exception e){goal.setError(e.getMessage()==null?"Δεν δημιουργήθηκε prompt":e.getMessage());}
  }));d.show();
 }
 private static void showPending(Activity a,android.content.SharedPreferences prefs){
  String id=prefs.getString("mission",""),report=prefs.getString("report","");
  LinearLayout box=new LinearLayout(a);box.setOrientation(1);int pad=(int)(16*a.getResources().getDisplayMetrics().density);box.setPadding(pad,pad,pad,pad);
  TextView info=new TextView(a);info.setText(report.isEmpty()?"Εκκρεμής εργασία: η αποστολή και η εκτέλεση δεν έχουν επιβεβαιωθεί. Επικόλλησε μόνο την αναφορά JSON που επέλεξες να αντιγράψεις από το ChatGPT.":"Αποθηκευμένη αναφορά — ΜΗ ΕΠΑΛΗΘΕΥΜΕΝΗ. Δεν πιστοποιεί ολοκλήρωση.\n"+report);box.addView(info);
  EditText raw=new EditText(a);raw.setHint("Αναφορά JSON");raw.setMinLines(4);if(report.isEmpty())box.addView(raw);
  if(report.isEmpty()){
   Button recover=new Button(a);recover.setText("Ανάκτηση υπάρχοντος prompt");recover.setOnClickListener(v->new AlertDialog.Builder(a).setTitle("Έλεγχος προηγούμενης αποστολής").setMessage("Αν το prompt έχει ήδη σταλεί, μην το ξαναστείλεις. Η ανάκτηση αντιγράφει μόνο κείμενο.")
    .setPositiveButton("Αντιγραφή",(x,y)->{String prompt=prefs.getString("prompt","");if(!prompt.isEmpty()){ClipboardManager cm=(ClipboardManager)a.getSystemService(Context.CLIPBOARD_SERVICE);cm.setPrimaryClip(ClipData.newPlainText("LoopChat Quick Work",prompt));NativeHandoff.offer(a);}}).setNegativeButton("Άκυρο",null).show());box.addView(recover);
  }
  if(!report.isEmpty()){Button export=new Button(a);export.setText("Αντιγραφή μη επαληθευμένης αναφοράς");export.setOnClickListener(v->{ClipboardManager cm=(ClipboardManager)a.getSystemService(Context.CLIPBOARD_SERVICE);cm.setPrimaryClip(ClipData.newPlainText("LoopChat Quick Work report",report));Toast.makeText(a,"Αντιγράφηκε",Toast.LENGTH_SHORT).show();});box.addView(export);}
  Button open=new Button(a);open.setText("Άνοιγμα ChatGPT");open.setOnClickListener(v->{if(!NativeHandoff.open(a))Toast.makeText(a,"Δεν βρέθηκε ChatGPT",Toast.LENGTH_SHORT).show();});box.addView(open);
  ScrollView scroll=new ScrollView(a);scroll.addView(box);
  AlertDialog d=new AlertDialog.Builder(a).setTitle("Quick Work — "+id).setView(scroll).setPositiveButton(report.isEmpty()?"Έλεγχος αναφοράς":"Κλείσιμο",null).setNeutralButton("Διαγραφή τοπικής εργασίας",null).setNegativeButton("Πίσω",null).create();
  d.setOnShowListener(v->{
   d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(w->{if(!report.isEmpty()){d.dismiss();return;}try{
    JSONObject parsed=QuickWorkReport.parse(id,raw.getText().toString());
    if(!prefs.edit().putString("report",parsed.toString(2)).remove("prompt").commit())throw new IllegalStateException("Δεν αποθηκεύτηκε");
    d.dismiss();showPending(a,prefs);
   }catch(Exception e){raw.setError(e.getMessage()==null?"Μη έγκυρη αναφορά":e.getMessage());}});
   d.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(w->new AlertDialog.Builder(a).setTitle("Διαγραφή μόνο από το LoopChat").setMessage("Δεν ακυρώνεται τυχόν εκτέλεση στο ChatGPT. Έλεγξε την προηγούμενη εργασία πριν δημιουργήσεις νέα.").setPositiveButton("Διαγραφή",(x,y)->{if(prefs.edit().clear().commit())d.dismiss();else Toast.makeText(a,"Δεν διαγράφηκε",Toast.LENGTH_SHORT).show();}).setNegativeButton("Άκυρο",null).show());
  });d.show();
 }

}
