package gr.loopchat.clicklab;
import android.app.Activity;
import android.content.Intent;
import android.os.*;
import android.provider.Settings;
import android.view.View;
import android.widget.*;

/** Local synthetic response and actual local button listener. */
public final class LabActivity extends Activity {
 static LabActivity current;
 final ClickGate gate=new ClickGate();
 final Handler handler=new Handler(Looper.getMainLooper());
 boolean foreground=false, running=false;
 int count=0;
 TextView status,counter;
 Button start,target;
 @Override public void onCreate(Bundle b){
  super.onCreate(b);
  LinearLayout box=new LinearLayout(this);box.setOrientation(1);int pad=(int)(20*getResources().getDisplayMetrics().density);box.setPadding(pad,pad,pad,pad);
  TextView title=new TextView(this);title.setText("LoopChat Click Lab");title.setTextSize(26);box.addView(title);
  TextView intro=new TextView(this);intro.setText("Απομονωμένη δοκιμή ενός κλικ. Δεν ανοίγει ChatGPT, δεν στέλνει μηνύματα και δεν έχει πρόσβαση στο δίκτυο. Ενεργοποίησε την υπηρεσία μόνο αν συμφωνείς με τη δοκιμή.");box.addView(intro);
  Button settings=new Button(this);settings.setText("Ρυθμίσεις προσβασιμότητας");settings.setOnClickListener(v->startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)));box.addView(settings);
  start=new Button(this);start.setText("Έναρξη δοκιμής");start.setOnClickListener(v->begin());box.addView(start);
  Button stop=new Button(this);stop.setText("Παύση / απενεργοποίηση");stop.setOnClickListener(v->{end("Διακόπηκε");LabService.stopLab();});box.addView(stop);
  status=new TextView(this);status.setText("Περιμένει έναρξη");status.setPadding(0,pad,0,pad);box.addView(status);
  counter=new TextView(this);counter.setText("Κλικ: 0");counter.setTextSize(22);box.addView(counter);
  target=new Button(this);target.setId(R.id.lab_target);target.setText(ClickGate.LABEL);target.setAllCaps(false);target.setVisibility(View.GONE);
  target.setOnClickListener(v->{if(!running)return;count++;counter.setText("Κλικ: "+count);end(gate.attempted()?"PASS: λήφθηκε το δοκιμαστικό κλικ":"Χειροκίνητο κλικ — όχι πιστοποίηση αυτοματισμού");LabService.stopLab();});box.addView(target);
  ScrollView scroll=new ScrollView(this);scroll.addView(box);setContentView(scroll);
 }
 void begin(){
  if(!foreground||running)return;
  if(!LabService.connected()){status.setText("Η υπηρεσία δεν είναι ενεργή. Έλεγξε τις ρυθμίσεις προσβασιμότητας.");return;}
  count=0;counter.setText("Κλικ: 0");running=true;gate.arm(SystemClock.elapsedRealtime());start.setEnabled(false);target.setVisibility(View.GONE);status.setText("Προσομοίωση αναμονής… μην πατήσεις το δοκιμαστικό κουμπί.");
  handler.postDelayed(()->{if(running&&foreground){status.setText("Εμφανίστηκε το δοκιμαστικό κουμπί");target.setVisibility(View.VISIBLE);target.sendAccessibilityEvent(android.view.accessibility.AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED);}},2000);
  handler.postDelayed(()->{if(running){end("TIMEOUT: δεν επιβεβαιώθηκε κλικ");LabService.stopLab();}},10000);
 }
 void end(String message){running=false;gate.cancel();handler.removeCallbacksAndMessages(null);target.setVisibility(View.GONE);start.setEnabled(true);status.setText(message);}
 @Override protected void onResume(){super.onResume();foreground=true;current=this;}
 @Override protected void onPause(){foreground=false;if(current==this)current=null;if(running){end("Διακόπηκε: έφυγες από την οθόνη");LabService.stopLab();}super.onPause();}
 @Override protected void onDestroy(){handler.removeCallbacksAndMessages(null);gate.cancel();if(current==this)current=null;super.onDestroy();}
}
