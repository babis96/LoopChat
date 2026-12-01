package gr.loopchat.app;
import android.app.*;
import android.content.*;
import android.widget.*;
import android.view.Gravity;
import org.json.*;

/** User-authored project checkpoints. No automatic extraction of conversation content. */
final class ProjectNotes {
 private static android.content.SharedPreferences prefs(Context c){return c.getSharedPreferences("loopchat_projects",Context.MODE_PRIVATE);}
 private static String key(String name){return "project:"+name;}
 static JSONObject load(Context c,String name){try{return new JSONObject(prefs(c).getString(key(name),"{}"));}catch(Exception e){return new JSONObject();}}
 static String current(Context c){return prefs(c).getString("current","LoopChat");}
 static String export(Context c){String name=current(c);JSONObject j=load(c,name);return "PROJECT: "+name+"\nMODE: "+j.optString("mode","Implementation")+"\nMISSION: "+j.optString("mission")+"\nCHECKPOINT: "+j.optString("checkpoint")+"\nNEXT TASK: "+j.optString("next")+"\nCONSTRAINTS: "+j.optString("constraints");}
 private static EditText field(Activity a,LinearLayout box,String hint,String value,int lines){EditText e=new EditText(a);e.setHint(hint);e.setText(value);e.setGravity(Gravity.TOP);e.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE);e.setMinLines(lines);box.addView(e);return e;}
 static void show(Activity a,boolean active,Runnable copy){
  String name=current(a);JSONObject old=load(a,name);
  ScrollView sc=new ScrollView(a);LinearLayout box=new LinearLayout(a);box.setOrientation(1);int pad=(int)(16*a.getResources().getDisplayMetrics().density);box.setPadding(pad,pad,pad,pad);sc.addView(box);
  EditText n=field(a,box,"Όνομα έργου",name,1);
  Spinner mode=new Spinner(a);String[] modes={"Implementation","Design","Deep research","Debugging","Verification","Optimization"};mode.setAdapter(new ArrayAdapter<String>(a,android.R.layout.simple_spinner_dropdown_item,modes));for(int i=0;i<modes.length;i++)if(modes[i].equals(old.optString("mode")))mode.setSelection(i);box.addView(mode);
  EditText mission=field(a,box,"Στόχος",old.optString("mission"),2), constraints=field(a,box,"Περιορισμοί",old.optString("constraints"),2),checkpoint=field(a,box,"Τελευταίο πιστοποιημένο αποτέλεσμα",old.optString("checkpoint"),3),next=field(a,box,"Επόμενη εργασία",old.optString("next"),3);
  AlertDialog d=new AlertDialog.Builder(a).setTitle("Έργο / Checkpoint").setView(sc).setNegativeButton("Κλείσιμο",null).setNeutralButton("Αντιγραφή",null).setPositiveButton("Αποθήκευση",null).create();
  d.setOnShowListener(v->{d.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(w->copy.run());d.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(!active);d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(w->{String id=n.getText().toString().trim();if(id.isEmpty()||id.length()>100){n.setError("Όνομα 1–100 χαρακτήρες");return;}JSONObject j=new JSONObject();SessionJournal.put(j,"mode",String.valueOf(mode.getSelectedItem()));SessionJournal.put(j,"mission",mission.getText().toString());SessionJournal.put(j,"constraints",constraints.getText().toString());SessionJournal.put(j,"checkpoint",checkpoint.getText().toString());SessionJournal.put(j,"next",next.getText().toString());if(!prefs(a).edit().putString(key(id),j.toString()).putString("current",id).commit()){Toast.makeText(a,"Αποτυχία αποθήκευσης",Toast.LENGTH_LONG).show();return;}d.dismiss();});});d.show();
 }
}
