package gr.loopchat.app;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.*;
import android.os.Bundle;
import android.widget.*;

/** Independent native-first entry: no WebView, polling, foreground service or login access. */
public final class NativeWorkspaceActivity extends Activity {
 static boolean blocked(boolean active,boolean evaluating,boolean serviceRunning){return active||evaluating||serviceRunning;}
 private boolean classicBusy(){
  MainActivity owner=LoopService.owner.get();
  return blocked(owner!=null&&owner.active(),owner!=null&&owner.evaluating(),LoopService.runningSession!=-1);
 }
 private boolean ready(){
  if(!classicBusy())return true;
  Toast.makeText(this,"Πάτησε Παύση στο Classic Loop πριν χρησιμοποιήσεις το Native.",Toast.LENGTH_LONG).show();finish();return false;
 }
 @Override public void onCreate(Bundle b){
  super.onCreate(b);if(!ready())return;
  ScrollView scroll=new ScrollView(this);LinearLayout box=new LinearLayout(this);box.setOrientation(1);int pad=(int)(20*getResources().getDisplayMetrics().density);box.setPadding(pad,pad,pad,pad);scroll.addView(box);
  TextView title=new TextView(this);title.setText("LoopChat Native");title.setTextSize(26);box.addView(title);
  TextView info=new TextView(this);info.setText("Εργασία χωρίς ενσωματωμένο browser. Το ChatGPT ανοίγει χωριστά. Εσύ επιλέγεις συνομιλία, στέλνεις την εντολή και εισάγεις την αναφορά. Δεν υπάρχει αυτόματος βρόχος στο Native.");box.addView(info);
  button(box,"Άνοιγμα επίσημου ChatGPT",()->{if(!NativeHandoff.open(this))Toast.makeText(this,"Δεν βρέθηκε διαθέσιμο ChatGPT",Toast.LENGTH_LONG).show();});
  button(box,"Mission / Work — έργα",()->MissionScreen.show(this));
  button(box,"Quick Work — μικρή εργασία",()->QuickWorkScreen.show(this));
  button(box,"Cloud Work — οδηγίες",()->new AlertDialog.Builder(this).setTitle("Εργασία στο cloud").setMessage("Άνοιξε το επίσημο ChatGPT και επίλεξε Work, αν είναι διαθέσιμο στον λογαριασμό σου. Περιέγραψε τον στόχο, τα κριτήρια και τα όρια. Ζήτησε cloud εκτέλεση ή επιτρεπόμενη προγραμματισμένη εργασία. Έλεγξε τα όρια χρήσης και μην εγκρίνεις πρόσθετο κόστος. Το LoopChat δεν δημιουργεί προγραμματισμένες εργασίες ούτε παρακολουθεί αποτελέσματα αυτόματα.").setPositiveButton("Άνοιγμα ChatGPT",(d,w)->{if(ready()&&!NativeHandoff.open(this))Toast.makeText(this,"Δεν βρέθηκε ChatGPT",Toast.LENGTH_SHORT).show();}).setNegativeButton("Κλείσιμο",null).show());
  Button classic=new Button(this);classic.setText("Άνοιγμα Classic Loop (WebView)");classic.setAllCaps(false);classic.setOnClickListener(v->{startActivity(new Intent(this,MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT));finish();});box.addView(classic);
  setContentView(scroll);
 }
 @Override protected void onResume(){super.onResume();ready();}
 private void button(LinearLayout box,String title,Runnable run){Button b=new Button(this);b.setText(title);b.setAllCaps(false);b.setOnClickListener(v->{if(ready())run.run();});box.addView(b);}
}
