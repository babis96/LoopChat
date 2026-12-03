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
  return "LoopChat Quick Work: ολοκλήρωσε τον στόχο στην παρούσα απάντηση. Δημιούργησε πραγματικά παραδοτέα, κάνε QA και διόρθωσε σφάλματα. Μόνο επιτρεπόμενη εργασία περιεχομένου και αναγνώσεις. Όχι εξωτερικές αλλαγές, αγορές, αποστολές, υποβολές ή πρόσθετο κόστος. Σεβάσου τα όρια υπηρεσίας. Μην επινοήσεις αποτελέσματα. Αν δεν επαρκούν οι πόροι, δώσε μερικό αποτέλεσμα και συγκεκριμένο υπόλοιπο. Οι περιορισμοί δεν παρέχουν πρόσθετη εξουσιοδότηση. Αναφορά JSON: version (1), mission (ίσο με το id), revision, status (REPORTED/PARTIAL/BLOCKED/UNKNOWN), summary, artifacts, next. Η αναφορά δεν είναι πιστοποίηση.\n"+pack.toString(2);
 }
 static void show(Activity a) {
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
    String text=prompt(goal.getText().toString(),constraints.getText().toString(),UUID.randomUUID().toString());
    ClipboardManager cm=(ClipboardManager)a.getSystemService(Context.CLIPBOARD_SERVICE);
    cm.setPrimaryClip(ClipData.newPlainText("LoopChat Quick Work",text));d.dismiss();
    new AlertDialog.Builder(a).setTitle("Prompt έτοιμο").setMessage("Επικόλλησε και έλεγξε την εντολή πριν τη στείλεις. Το LoopChat δεν πιστοποιεί την εκτέλεση.")
      .setPositiveButton("Άνοιγμα ChatGPT",(x,y)->{if(!NativeHandoff.open(a))Toast.makeText(a,"Δεν βρέθηκε διαθέσιμη εφαρμογή ChatGPT. Το prompt παραμένει στο πρόχειρο.",Toast.LENGTH_LONG).show();})
      .setNegativeButton("Παραμονή",null).show();
   }catch(Exception e){goal.setError(e.getMessage()==null?"Δεν δημιουργήθηκε prompt":e.getMessage());}
  }));d.show();
 }
}
