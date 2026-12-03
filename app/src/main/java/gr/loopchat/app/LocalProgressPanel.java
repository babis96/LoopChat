package gr.loopchat.app;
import android.app.*;
import android.content.*;
import android.widget.Toast;
import org.json.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;

/** Advisory local summary, no dispatch or alteration of stored records. */
final class LocalProgressPanel {
 private static final AtomicBoolean BUSY=new AtomicBoolean();
 static final class Counts {
  int readable,unreadable,accepted,criteria,tasksAccepted,tasks;
  int complete;
  void add(JSONObject row)throws JSONException{
   int a=row.getInt("criteriaAccepted"),c=row.getInt("criteriaTotal"),ta=row.getInt("tasksAccepted"),t=row.getInt("tasksTotal");
   if(a<0||c<a||ta<0||t<ta||c>10000||t>10000)throw new IllegalArgumentException("Invalid counts");
   String action=row.getString("action");
   readable++;accepted+=a;criteria+=c;tasksAccepted+=ta;tasks+=t;
   if("SUMMARY".equals(action))complete++;
  }
 }
 static JSONArray strictArray(String raw){
  try{if(raw==null||raw.length()>1024000)return null;String wrapped="{\"records\":"+raw+"}";MissionModel.boundJson(wrapped,1024020);return new JSONObject(wrapped).getJSONArray("records");}catch(Exception e){return null;}
 }
 static int[] queueCounts(JSONArray q,long now){
  int[] n=new int[4];if(q==null)return null;
  for(int i=0;i<q.length();i++){JSONObject j=q.optJSONObject(i);if(j==null||!(j.opt("done") instanceof Boolean)||!(j.opt("due") instanceof Number)){n[3]++;continue;}if(j.optBoolean("done"))n[0]++;else if(j.optLong("due")<=now)n[1]++;else n[2]++;}
  return n;
 }
 static String summary(Counts c,int[] q,JSONObject project,EvidenceStore.Summary evidence,String[] states,String name){
  StringBuilder b=new StringBuilder("Τοπική αναφορά — όχι ανεξάρτητη πιστοποίηση\n");
  b.append("\nΝέα έργα: ").append(c.readable).append(" αναγνώσιμα, ").append(c.unreadable).append(" μη αναγνώσιμα / μη ελεγμένα");
  b.append("\nΈργα σε τελική αναφορά: ").append(c.complete);
  b.append("\nΚριτήρια αποδεκτά από χρήστη: ").append(c.accepted).append("/").append(c.criteria);
  b.append("\nΕργασίες αποδεκτές από χρήστη: ").append(c.tasksAccepted).append("/").append(c.tasks);
  b.append("\n\nΟυρά: ");if(q==null)b.append("Μη αναγνώσιμη");else b.append(q[0]).append(" ολοκληρωμένες, ").append(q[1]).append(" διαθέσιμες, ").append(q[2]).append(" μελλοντικές, ").append(q[3]).append(" μη αναγνώσιμες");
  b.append("\n\nΠαλαιό επιλεγμένο έργο: ").append(LegacyLocalArchive.bounded(name));
  int done=project.optInt("done",-1),total=project.optInt("total",-1);
  b.append("\nΔηλωμένα ορόσημα: ").append(done>=0&&total>=done?done+"/"+total:"Άγνωστα");
  b.append("\nΣυμφωνία SHA-256: ");if(evidence==null)b.append("Μη αναγνώσιμο ιστορικό");else b.append(evidence.matched).append("/").append(evidence.unique).append(" · αποκλίσεις: ").append(evidence.failed);
  b.append("\n\nΤοπικά διαγνωστικά: ");
  int success=0;for(String state:states)if("SUCCESS".equals(state))success++;
  b.append(success).append("/").append(states.length).append(" επιτυχή");
  b.append("\nΕπόμενη πρόταση: ").append(ActionRouter.label(ActionRouter.choose(states)));
  b.append("\n\nΟι μετρήσεις έργων, ουράς, hash και διαγνωστικών έχουν διαφορετική σημασία και δεν αθροίζονται σε ποσοστό συνολικής ολοκλήρωσης.");
  return b.toString();
 }
 static String collect(Context app){
  MissionStore store=new MissionStore(app);Counts c=new Counts();List<String> ids=store.ids();
  int limit=Math.min(ids.size(),MissionStore.MAX_MISSIONS);
  for(int i=0;i<limit;i++)try{c.add(MissionWorkspace.route(store.get(ids.get(i))));}catch(Exception e){c.unreadable++;}
  c.unreadable+=ids.size()-limit;
  String name=ProjectNotes.current(app);
  JSONArray q=strictArray(app.getSharedPreferences("loopchat_queue",Context.MODE_PRIVATE).getString("items","[]"));
  JSONArray hashes=strictArray(app.getSharedPreferences("loopchat_evidence",Context.MODE_PRIVATE).getString("records","[]"));
  return summary(c,queueCounts(q,System.currentTimeMillis()),ProjectNotes.load(app,name),hashes==null?null:EvidenceStore.summarize(hashes,name),TermuxResults.states(app),name);
 }
 static void show(Activity a){
  if(!BUSY.compareAndSet(false,true)){Toast.makeText(a,"Η αναφορά υπολογίζεται ήδη",Toast.LENGTH_SHORT).show();return;}
  Context app=a.getApplicationContext();
  Toast.makeText(a,"Υπολογισμός τοπικής αναφοράς",Toast.LENGTH_SHORT).show();
  new Thread(()->{
   String s;try{s=collect(app);}catch(Exception e){s="Δεν ήταν δυνατό να αναγνωστούν όλα τα τοπικά δεδομένα.";}finally{BUSY.set(false);}
   final String report=s;
   a.runOnUiThread(()->{if(a.isFinishing()||a.isDestroyed())return;new AlertDialog.Builder(a).setTitle("Συνολική αναφορά προόδου").setMessage(report).setNeutralButton("Αντιγραφή",(x,y)->((ClipboardManager)a.getSystemService(Context.CLIPBOARD_SERVICE)).setPrimaryClip(ClipData.newPlainText("LoopChat progress",report))).setPositiveButton("Κλείσιμο",null).show();});
  },"local-progress").start();
 }
}
