package gr.loopchat.app;
import android.app.*;
import android.content.*;
import android.widget.*;
import org.json.*;
import java.util.*;

/** Edits content of existing legacy projects only. No changes to execution permissions. */
final class LocalProjectEditor {
 private static final String NS="loopchat_projects";
 private static final String[] FIELDS={"mission","constraints","checkpoint","next"};
 private static SharedPreferences prefs(Context c){return c.getSharedPreferences(NS,Context.MODE_PRIVATE);}
 static boolean validName(String s){return s!=null&&!s.trim().isEmpty()&&s.length()<=100;}
 static JSONObject candidate(String raw,String[] values,int done,int total,long now)throws JSONException{
  if(raw==null||raw.length()>256000||values==null||values.length!=4||done<0||total<done)throw new IllegalArgumentException("Invalid input");
  MissionModel.boundJson(raw,256000);
  JSONObject j=new JSONObject(raw);
  for(String value:values)if(value==null||value.length()>16000)throw new IllegalArgumentException("Text limit");
  String previous=j.optString("checkpoint");
  JSONArray old=j.optJSONArray("history"),history=new JSONArray();
  if(j.has("history")&&old==null)throw new IllegalArgumentException("Invalid history");
  if(old!=null)for(int i=Math.max(0,old.length()-10);i<old.length();i++){JSONObject h=old.optJSONObject(i);if(h==null)throw new IllegalArgumentException("Invalid checkpoint");history.put(h);}
  if(!previous.isEmpty()&&!previous.equals(values[2]))history.put(new JSONObject().put("time",now).put("checkpoint",previous));
  JSONArray bounded=new JSONArray();for(int i=Math.max(0,history.length()-10);i<history.length();i++)bounded.put(history.get(i));
  for(int i=0;i<FIELDS.length;i++)j.put(FIELDS[i],values[i]);
  j.put("done",done).put("total",total).put("history",bounded);
  MissionModel.boundJson(j.toString(),256000);return j;
 }
 static synchronized boolean save(Context c,String name,String expected,String[] values,int done,int total)throws JSONException{
  if(!validName(name)||expected==null)return false;
  SharedPreferences p=prefs(c);String key="project:"+name;
  if(!expected.equals(p.getString(key,null)))return false;
  JSONObject updated=candidate(expected,values,done,total,System.currentTimeMillis());
  return p.edit().putString(key,updated.toString()).commit();
 }
 static synchronized boolean select(Context c,String name,String expected){
  if(!validName(name)||expected==null)return false;
  SharedPreferences p=prefs(c);if(!expected.equals(p.getString("project:"+name,null)))return false;
  try{MissionModel.boundJson(expected,256000);new JSONObject(expected);}catch(Exception e){return false;}
  return p.edit().putString("current",name).commit();
 }
 static void show(Activity a){
  TreeSet<String> names=new TreeSet<>();
  for(String k:prefs(a).getAll().keySet())if(k.startsWith("project:")&&validName(k.substring(8)))names.add(k.substring(8));
  if(names.isEmpty()){new AlertDialog.Builder(a).setMessage("Δεν υπάρχουν παλαιότερα έργα. Για νέο έργο χρησιμοποίησε τη βιβλιοθήκη αποστολών.").setPositiveButton("Κλείσιμο",null).show();return;}
  String[] items=names.toArray(new String[0]);new AlertDialog.Builder(a).setTitle("Παλαιά τοπικά έργα").setItems(items,(d,i)->edit(a,items[i])).setNegativeButton("Κλείσιμο",null).show();
 }
 private static void edit(Activity a,String name){
  String raw=prefs(a).getString("project:"+name,null);JSONObject j;
  try{if(raw==null)throw new IllegalArgumentException();MissionModel.boundJson(raw,256000);j=new JSONObject(raw);}catch(Exception e){Toast.makeText(a,"Μη αναγνώσιμο έργο — δεν άλλαξε",Toast.LENGTH_LONG).show();return;}
  LinearLayout box=new LinearLayout(a);box.setOrientation(1);int pad=(int)(16*a.getResources().getDisplayMetrics().density);box.setPadding(pad,pad,pad,pad);
  String[] labels={"Στόχος","Περιορισμοί","Checkpoint","Επόμενη εργασία"};EditText[] fields=new EditText[4];
  for(int i=0;i<4;i++){TextView label=new TextView(a);label.setText(labels[i]);box.addView(label);fields[i]=new EditText(a);fields[i].setText(j.optString(FIELDS[i]));fields[i].setMinLines(2);box.addView(fields[i]);}
  EditText done=new EditText(a),total=new EditText(a);done.setHint("Δηλωμένα ολοκληρωμένα ορόσημα");total.setHint("Σύνολο οροσήμων");done.setInputType(2);total.setInputType(2);done.setText(String.valueOf(j.optInt("done")));total.setText(String.valueOf(j.optInt("total")));box.addView(done);box.addView(total);
  TextView info=new TextView(a);info.setText("Αλλαγές μόνο στις σημειώσεις. Οι υπάρχουσες άδειες παραμένουν αμετάβλητες. Τα ορόσημα είναι δηλώσεις χρήστη.");box.addView(info);
  ScrollView scroll=new ScrollView(a);scroll.addView(box);
  AlertDialog dialog=new AlertDialog.Builder(a).setTitle(name).setView(scroll).setPositiveButton("Αποθήκευση",null).setNeutralButton("Επιλογή έργου",null).setNegativeButton("Κλείσιμο",null).create();
  dialog.setOnShowListener(v->{
   dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(z->{if(select(a,name,raw)){dialog.dismiss();Toast.makeText(a,"Επιλέχθηκε το αποθηκευμένο έργο (χωρίς τις μη αποθηκευμένες αλλαγές)",Toast.LENGTH_LONG).show();}else Toast.makeText(a,"Το έργο άλλαξε — άνοιξέ το ξανά",Toast.LENGTH_LONG).show();});
   dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(z->{try{String[] values=new String[4];for(int i=0;i<4;i++)values[i]=fields[i].getText().toString();if(!save(a,name,raw,values,Integer.parseInt(done.getText().toString()),Integer.parseInt(total.getText().toString())))throw new IllegalStateException();dialog.dismiss();}catch(Exception e){Toast.makeText(a,"Μη έγκυρα στοιχεία ή αλλαγή έργου — δεν αποθηκεύτηκε",Toast.LENGTH_LONG).show();}});
  });dialog.show();
 }
}
