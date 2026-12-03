package gr.loopchat.app;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.*;
import android.os.Bundle;
import android.widget.*;

/** Independent native-first entry: no WebView, polling, foreground service or login access. */
public final class NativeWorkspaceActivity extends Activity {
 static boolean blocked(boolean active,boolean evaluating,boolean serviceRunning){return active||evaluating||serviceRunning;}
 private final LocalEvidencePanel evidence=new LocalEvidencePanel(this);
 private boolean classicBusy(){
  MainActivity owner=LoopService.owner.get();
  return blocked(owner!=null&&owner.active(),owner!=null&&owner.evaluating(),LoopService.runningSession!=-1);
 }
 private boolean ready(){
  if(!classicBusy())return true;
  Toast.makeText(this,"Πάτησε Παύση στο Classic Loop πριν χρησιμοποιήσεις το Native.",Toast.LENGTH_LONG).show();finish();return false;
 }
 @Override public void onCreate(Bundle b){
  super.onCreate(b);evidence.restore(b);if(!ready())return;
  ScrollView scroll=new ScrollView(this);LinearLayout box=new LinearLayout(this);box.setOrientation(1);int pad=(int)(20*getResources().getDisplayMetrics().density);box.setPadding(pad,pad,pad,pad);scroll.addView(box);
  TextView title=new TextView(this);title.setText("LoopChat Native");title.setTextSize(26);box.addView(title);
  TextView info=new TextView(this);info.setText("Μόνο κανονικές συνομιλίες ChatGPT, χωρίς Work, API ή πρόσθετη χρέωση από το LoopChat. Εσύ επιλέγεις συνομιλία και στέλνεις την εντολή. Δεν υπάρχει αυτόματος βρόχος στο Native.");box.addView(info);
  button(box,"Άνοιγμα επίσημου ChatGPT",()->{if(!NativeHandoff.open(this))Toast.makeText(this,"Δεν βρέθηκε διαθέσιμο ChatGPT",Toast.LENGTH_LONG).show();});
  button(box,"ΤΒ — κανονική συνομιλία",()->NativeChatScreen.show(this));
  button(box,"Έργα — τοπική διαχείριση",()->MissionScreen.show(this));
  button(box,"Quick Work — τοπική μικρή εργασία",()->QuickWorkScreen.show(this));
  button(box,"TB Actions — εργαλεία Termux",()->TermuxActions.show(this));
  button(box,"Ουρά έργων",()->ProjectQueue.show(this));
  button(box,"Παλαιότερα έργα και ιστορικό",()->LegacyLocalArchive.show(this));
  button(box,"Επιλογή και σημειώσεις παλιού έργου",()->LocalProjectEditor.show(this));
  button(box,"Έλεγχος ταυτότητας αρχείων",()->evidence.show());
  button(box,"Συνολική αναφορά προόδου",()->LocalProgressPanel.show(this));
  button(box,"Πόροι συσκευής",()->LocalResourcePanel.show(this));
  Button classic=new Button(this);classic.setText("Άνοιγμα Classic Loop (WebView)");classic.setAllCaps(false);classic.setOnClickListener(v->{startActivity(new Intent(this,MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT));finish();});box.addView(classic);
  setContentView(scroll);
 }
 @Override protected void onSaveInstanceState(Bundle b){super.onSaveInstanceState(b);evidence.save(b);}
 @Override protected void onActivityResult(int request,int result,Intent data){super.onActivityResult(request,result,data);if(request==LocalEvidencePanel.REQUEST)evidence.receive(result,data);}
 @Override protected void onResume(){super.onResume();ready();}
 private void button(LinearLayout box,String title,Runnable run){Button b=new Button(this);b.setText(title);b.setAllCaps(false);b.setOnClickListener(v->{if(ready())run.run();});box.addView(b);}
}
