package gr.loopchat.app;
import android.app.*;
import android.content.*;
import android.widget.*;

/** User-operated ordinary-chat prompt helper; never reads ChatGPT or sends a message. */
final class NativeChatScreen {
 private NativeChatScreen(){}
 static void show(Activity a){
  new AlertDialog.Builder(a).setTitle("ΤΒ — κανονική συνομιλία")
   .setItems(new String[]{"Νέος στόχος","Συνέχεια υπάρχουσας συνομιλίας"},(d,i)->{if(i==0)start(a);else continuation(a);})
   .setNegativeButton("Κλείσιμο",null).show();
 }
 private static void copy(Activity a,String prompt){
  ClipboardManager cm=(ClipboardManager)a.getSystemService(Context.CLIPBOARD_SERVICE);
  cm.setPrimaryClip(ClipData.newPlainText("LoopChat Native TB",prompt));
  NativeHandoff.offer(a);
 }
 private static void start(Activity a){
  LinearLayout b=new LinearLayout(a);b.setOrientation(1);int p=(int)(16*a.getResources().getDisplayMetrics().density);b.setPadding(p,p,p,p);
  TextView info=new TextView(a);info.setText("Μία εντολή για πολλούς κύκλους στην ίδια κανονική συνομιλία. Χωρίς Work ή API. Η αποστολή γίνεται από εσένα.");b.addView(info);
  EditText goal=new EditText(a);goal.setHint("Στόχος");goal.setMinLines(3);b.addView(goal);
  EditText limits=new EditText(a);limits.setHint("Περιορισμοί (προαιρετικά)");limits.setMinLines(2);b.addView(limits);
  ScrollView sc=new ScrollView(a);sc.addView(b);
  AlertDialog d=new AlertDialog.Builder(a).setTitle("Έναρξη ΤΒ").setView(sc).setPositiveButton("Αντιγραφή εντολής",null).setNegativeButton("Άκυρο",null).create();
  d.setOnShowListener(v->d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(w->{try{String prompt=NativeChatPrompt.start(goal.getText().toString(),limits.getText().toString());copy(a,prompt);d.dismiss();}catch(IllegalArgumentException e){goal.setError(e.getMessage());}}));d.show();
 }
 private static void continuation(Activity a){
  LinearLayout b=new LinearLayout(a);b.setOrientation(1);int p=(int)(16*a.getResources().getDisplayMetrics().density);b.setPadding(p,p,p,p);
  TextView info=new TextView(a);info.setText("Έλεγξε ότι η απάντηση ολοκληρώθηκε στη σωστή συνομιλία. Επίλεξε το πραγματικό τελευταίο σήμα. Δεν γίνεται αυτόματη αναγνώριση.");b.addView(info);
  RadioGroup choices=new RadioGroup(a);
  for(String s:new String[]{"TB_CONTINUE","TB_COMPLETE","TB_BLOCKED","Άγνωστο / γράφει ακόμη"}){RadioButton radio=new RadioButton(a);radio.setId(android.view.View.generateViewId());radio.setText(s);choices.addView(radio);}b.addView(choices);
  CheckBox confirmed=new CheckBox(a);confirmed.setText("Επιβεβαιώνω τη σωστή συνομιλία και ότι δεν εκκρεμεί προηγούμενη αποστολή");b.addView(confirmed);
  AlertDialog d=new AlertDialog.Builder(a).setTitle("Συνέχεια ΤΒ").setView(b).setPositiveButton("Αντιγραφή συνέχειας",null).setNegativeButton("Άκυρο",null).create();
  d.setOnShowListener(v->{
   Button ok=d.getButton(AlertDialog.BUTTON_POSITIVE);ok.setEnabled(false);
   Runnable update=()->{RadioButton chosen=choices.findViewById(choices.getCheckedRadioButtonId());ok.setEnabled(confirmed.isChecked()&&chosen!=null&&NativeChatPrompt.marker(chosen.getText().toString())==NativeChatPrompt.Marker.CONTINUE);};
   choices.setOnCheckedChangeListener((group,id)->update.run());confirmed.setOnCheckedChangeListener((button,checked)->update.run());
   ok.setOnClickListener(w->{RadioButton chosen=choices.findViewById(choices.getCheckedRadioButtonId());if(confirmed.isChecked()&&chosen!=null&&NativeChatPrompt.marker(chosen.getText().toString())==NativeChatPrompt.Marker.CONTINUE){copy(a,NativeChatPrompt.continuation(chosen.getText().toString()));d.dismiss();}});
  });d.show();
 }
}
