package gr.loopchat.app;
import android.app.*;
import android.content.*;
import android.widget.*;
import org.json.*;
import java.util.*;

/** Read-only access to existing local records. No navigation or execution recovery. */
final class LegacyLocalArchive {
 static final int MAX_TEXT=4000,MAX_EVENTS=150,MAX_SESSIONS=20;
 private LegacyLocalArchive(){}
 static String bounded(String s){return s.length()>MAX_TEXT?s.substring(0,MAX_TEXT)+" [περικοπή]":s;}
 static String checkpoint(String name,JSONObject j){
  StringBuilder b=new StringBuilder("Τοπικό έργο — δηλώσεις χρήστη, όχι πιστοποίηση\n");
  b.append(bounded(name)).append("\n");
  for(String k:new String[]{"mode","mission","constraints","checkpoint","next"})b.append(k).append(": ").append(bounded(j.optString(k))).append("\n");
  b.append("Δηλωμένα ορόσημα: ").append(j.optInt("done")).append("/").append(j.optInt("total"));
  JSONArray history=j.optJSONArray("history");
  if(history!=null)for(int i=history.length()-1;i>=Math.max(0,history.length()-10);i--){JSONObject h=history.optJSONObject(i);if(h!=null)b.append("\n\nΠαλαιότερο checkpoint · ").append(new Date(h.optLong("time"))).append("\n").append(bounded(h.optString("checkpoint")));}
  return b.toString();
 }
 static List<JSONObject> sessions(JSONArray a){
  List<JSONObject> out=new ArrayList<>();
  if(a==null)return out;
  for(int i=a.length()-1;i>=Math.max(0,a.length()-MAX_SESSIONS);i--){
   JSONObject j=a.optJSONObject(i);
   if(j!=null&&j.optInt("schema")==1&&j.optJSONObject("state")!=null)out.add(j);
  }
  return out;
 }
 static String session(JSONObject j){
  JSONObject st=j.optJSONObject("state");if(st==null)return "Μη αναγνώσιμο ιστορικό";
  StringBuilder b=new StringBuilder("Ιστορική καταγραφή — όχι τρέχουσα κατάσταση\n");
  b.append("Έργο: ").append(bounded(st.optString("project","—"))).append("\n");
  b.append("Προσπάθειες: ").append(st.optInt("count")).append("\nΚαταγεγραμμένες επιβεβαιώσεις: ").append(st.optInt("confirmed")).append("\n");
  b.append("Αβέβαιη κατάσταση: ").append(SessionJournal.ambiguous(j)?"Ναι":"Όχι").append("\n");
  JSONArray events=j.optJSONArray("events");
  if(events!=null)for(int i=events.length()-1;i>=Math.max(0,events.length()-MAX_EVENTS);i--){
   JSONObject e=events.optJSONObject(i);if(e==null)continue;
   // Do not export arbitrary event text, conversation IDs, hashes, or execution state.
   b.append(new java.util.Date(e.optLong("time"))).append(" · ").append(e.optInt("confirmed")).append("/").append(e.optInt("count")).append("\n");
  }
  return b.toString();
 }
 static void show(Activity a){
  new AlertDialog.Builder(a).setTitle("Τοπικό αρχείο").setItems(new String[]{"Παλαιότερα checkpoints","Ιστορικό συνεδριών"},(d,i)->{if(i==0)projects(a);else history(a);}).setNegativeButton("Κλείσιμο",null).show();
 }
 private static void projects(Activity a){
  TreeSet<String> names=new TreeSet<>();
  for(String key:a.getSharedPreferences("loopchat_projects",Context.MODE_PRIVATE).getAll().keySet())if(key.startsWith("project:"))names.add(key.substring(8));
  String[] labels=names.toArray(new String[0]);if(labels.length==0){empty(a);return;}
  new AlertDialog.Builder(a).setTitle("Παλαιότερα έργα").setItems(labels,(d,i)->detail(a,checkpoint(labels[i],ProjectNotes.load(a,labels[i])))).setNegativeButton("Κλείσιμο",null).show();
 }
 private static void history(Activity a){
  List<JSONObject> items=sessions(new SessionJournal(a).archive());if(items.isEmpty()){empty(a);return;}
  String[] labels=new String[items.size()];for(int i=0;i<items.size();i++){JSONObject j=items.get(i);labels[i]=bounded(j.optJSONObject("state").optString("project","Έργο"))+" · "+new java.util.Date(j.optLong("updated"));}
  new AlertDialog.Builder(a).setTitle("Ιστορικό συνεδριών").setItems(labels,(d,i)->detail(a,session(items.get(i)))).setNegativeButton("Κλείσιμο",null).show();
 }
 private static void empty(Activity a){new AlertDialog.Builder(a).setMessage("Δεν βρέθηκαν αναγνώσιμες εγγραφές.").setPositiveButton("Κλείσιμο",null).show();}
 private static void detail(Activity a,String report){
  new AlertDialog.Builder(a).setTitle("Τοπική αναφορά").setMessage(report).setNeutralButton("Αντιγραφή",(d,i)->{
   ClipboardManager cm=(ClipboardManager)a.getSystemService(Context.CLIPBOARD_SERVICE);cm.setPrimaryClip(ClipData.newPlainText("LoopChat local report",report));
  }).setPositiveButton("Κλείσιμο",null).show();
 }
}
