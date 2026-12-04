package gr.loopchat.app;
import android.app.*;
import android.content.*;
import android.widget.*;
import org.json.*;
import java.util.*;

/** A local planning queue. Due items never start external actions automatically. */
final class ProjectQueue {
 private static android.content.SharedPreferences prefs(Context c){return c.getSharedPreferences("loopchat_queue",Context.MODE_PRIVATE);}
 static JSONArray load(Context c){try{JSONArray a=new JSONArray(prefs(c).getString("items","[]"));validate(a);return a;}catch(Exception e){throw new IllegalStateException("Μη αναγνώσιμη ουρά",e);}}
 static void validate(JSONArray a){Set<String> ids=new HashSet<>();if(a.length()>100)throw new IllegalArgumentException("Queue limit");for(int i=0;i<a.length();i++){JSONObject j=a.optJSONObject(i);if(j==null||!(j.opt("id") instanceof String)||j.optString("id").isEmpty()||!ids.add(j.optString("id"))||!(j.opt("project") instanceof String)||!ProjectLinks.validName(j.optString("project"))||!(j.opt("task") instanceof String)||j.optString("task").trim().isEmpty()||j.optString("task").length()>8000||!(j.opt("due") instanceof Number)||j.optLong("due",-1)<0||!(j.opt("done") instanceof Boolean))throw new IllegalArgumentException("Invalid queue item");if(j.has("session")&&(!(j.opt("session") instanceof String)||j.optString("session").isEmpty()||!j.optString("route").matches("/c/[A-Za-z0-9_-]+/?")))throw new IllegalArgumentException("Invalid queue binding");}}
 static String dueLabel(Context c,long now){try{return String.valueOf(dueCount(load(c),now));}catch(RuntimeException e){return "μη αναγνώσιμη";}}
 static boolean eligible(JSONObject j,long now){return j!=null&&!j.has("session")&&!j.optBoolean("done")&&!j.optString("id").isEmpty()&&ProjectLinks.validName(j.optString("project"))&&!j.optString("task").trim().isEmpty()&&j.optString("task").length()<=8000&&j.has("due")&&j.optLong("due",Long.MAX_VALUE)<=now;}
 static JSONObject nextDue(JSONArray a,long now){JSONObject best=null;for(int i=0;i<a.length();i++){JSONObject j=a.optJSONObject(i);if(eligible(j,now)&&(best==null||j.optLong("due")<best.optLong("due")))best=j;}return best;}
 static JSONObject find(JSONArray a,String id){for(int i=0;i<a.length();i++){JSONObject j=a.optJSONObject(i);if(j!=null&&id.equals(j.optString("id")))return j;}return null;}
 static void prepare(Activity a,String id){try{JSONObject j=find(load(a),id);if(!eligible(j,System.currentTimeMillis())){Toast.makeText(a,"Η εργασία δεν είναι πλέον διαθέσιμη",Toast.LENGTH_LONG).show();return;}if(a instanceof MainActivity)((MainActivity)a).prepareQueuedTask(j.optString("project"),j.optString("task"));}catch(RuntimeException e){Toast.makeText(a,"Μη αναγνώσιμη ουρά — καμία αλλαγή",Toast.LENGTH_LONG).show();}}
 static synchronized boolean save(Context c,JSONArray a){try{validate(a);load(c);return prefs(c).edit().putString("items",a.toString()).commit();}catch(RuntimeException e){return false;}}
 /** Snapshot of at most ten explicitly authorized, due tasks in distinct owned chats.
  * Store only identifiers and fingerprints, never copies of task text in the batch. */
 static JSONArray batchPlan(JSONArray queue,Map<String,List<String>> links,long now){
  validate(queue);ArrayList<JSONObject> ordered=new ArrayList<>();
  for(int i=0;i<queue.length();i++){JSONObject j=queue.optJSONObject(i);if(eligible(j,now))ordered.add(j);}
  ordered.sort(Comparator.comparingLong(j->j.optLong("due")));
  JSONArray plan=new JSONArray();Set<String> routes=new HashSet<>();Set<String> reservedProjects=new HashSet<>();
  for(int i=0;i<queue.length();i++){JSONObject j=queue.optJSONObject(i);if(j.has("session")&&!j.optBoolean("done")){routes.add(j.optString("route"));reservedProjects.add(j.optString("project"));}}
  for(JSONObject j:ordered){
   String project=j.optString("project"),route=ProjectLinks.active(links.getOrDefault(project,Collections.emptyList()));
   if(reservedProjects.contains(project)||ClassicBrowser.reopenUrl(route).isEmpty()||!project.equals(ProjectLinks.owner(links,route))||!routes.add(route))continue;
   JSONObject entry=new JSONObject();SessionJournal.put(entry,"id",j.optString("id"));SessionJournal.put(entry,"project",project);SessionJournal.put(entry,"route",route);SessionJournal.put(entry,"digest",SessionJournal.digest(j.optString("task")));SessionJournal.put(entry,"due",j.optLong("due"));plan.put(entry);
   if(plan.length()==10)break;
  }return plan;
 }
 static boolean batchMatches(JSONObject entry,JSONObject task,long now){
  return entry!=null&&eligible(task,now)&&entry.optString("id").equals(task.optString("id"))&&entry.optString("project").equals(task.optString("project"))&&entry.optLong("due",-1)==task.optLong("due")&&entry.optString("digest").equals(SessionJournal.digest(task.optString("task")));
 }
 static boolean batchTerminal(JSONObject state,JSONObject entry){
  return state!=null&&entry!=null&&"COMPLETED".equals(state.optString("phase"))&&!state.optBoolean("running")&&!state.optBoolean("pending")&&state.optInt("count")>0&&state.optInt("count")==state.optInt("confirmed")&&state.optInt("count")==state.optInt("lastConfirmedAttempt")&&entry.optString("id").equals(state.optString("queueId"))&&entry.optString("digest").equals(state.optString("queueDigest"))&&entry.optString("project").equals(state.optString("project"))&&entry.optString("route").equals(state.optString("route"));
 }
 static boolean sameTask(JSONObject a,JSONObject b){
  return a!=null&&b!=null&&a.optString("id").equals(b.optString("id"))&&a.optString("project").equals(b.optString("project"))&&a.optString("task").equals(b.optString("task"))&&a.optLong("due")==b.optLong("due");
 }
 static boolean reserve(JSONArray a,JSONObject expected,String route,String session,long now){
  validate(a);JSONObject j=find(a,expected.optString("id"));
  if(!eligible(j,now)||!sameTask(j,expected)||session.isEmpty()||!route.matches("/c/[A-Za-z0-9_-]+/?"))return false;
  for(int i=0;i<a.length();i++){JSONObject other=a.optJSONObject(i);if(other.has("session")&&!other.optBoolean("done")&&(route.equals(other.optString("route"))||j.optString("project").equals(other.optString("project"))))return false;}
  SessionJournal.put(j,"session",session);SessionJournal.put(j,"route",route);return true;
 }
 static synchronized boolean claim(Context c,JSONObject expected,String route,String session){
  JSONArray a=load(c);return reserve(a,expected,route,session,System.currentTimeMillis())&&save(c,a);
 }
 static boolean matchesBinding(JSONArray a,JSONObject state,String session,String route,String project){
  validate(a);JSONObject j=find(a,state.optString("queueId"));
  return j!=null&&!j.optBoolean("done")&&!session.isEmpty()&&session.equals(j.optString("session"))&&route.equals(j.optString("route"))&&project.equals(j.optString("project"))&&SessionJournal.digest(j.optString("task")).equals(state.optString("queueDigest"));
 }
 static boolean bound(Context c,JSONObject state,String session,String route,String project){
  try{return matchesBinding(load(c),state,session,route,project);}catch(RuntimeException e){return false;}
 }
 static boolean releaseBinding(JSONArray a,String id,String session){
  validate(a);JSONObject j=find(a,id);
  if(j==null||session.isEmpty()||!session.equals(j.optString("session"))||j.optBoolean("done"))return false;
  j.remove("session");j.remove("route");return true;
 }
 static synchronized boolean release(Context c,String id,String session){
  JSONArray a=load(c);return releaseBinding(a,id,session)&&save(c,a);
 }
 static String label(Context c,JSONObject j){
  if(j.optBoolean("done"))return "✓";
  if(!j.has("session"))return j.optLong("due")<=System.currentTimeMillis()?"●":"◷";
  JSONObject saved=new SessionJournal(c).loadForRoute(j.optString("route")),st=saved.optJSONObject("state");
  if(st==null||!saved.optString("id").equals(j.optString("session"))||!j.optString("id").equals(st.optString("queueId")))return "⚠ Σύνδεση προς έλεγχο";
  String phase=st.optString("phase");if("COMPLETED".equals(phase))return "✓ ΤΒ τέλος · έλεγχος";if("NEEDS_USER".equals(phase))return "⚠ Αναμονή παρέμβασης";if(SessionJournal.ambiguous(saved))return "⚠ Αμφίβολη αποστολή";return "↻ "+("PAUSED".equals(phase)?"Σε παύση":"Συνδεδεμένη");
 }
 static JSONObject item(String project,String task,long due){JSONObject j=new JSONObject();SessionJournal.put(j,"id",UUID.randomUUID().toString());SessionJournal.put(j,"project",project);SessionJournal.put(j,"task",task);SessionJournal.put(j,"due",due);SessionJournal.put(j,"done",false);return j;}
 static int dueCount(JSONArray a,long now){int n=0;for(int i=0;i<a.length();i++){JSONObject j=a.optJSONObject(i);if(eligible(j,now))n++;}return n;}
 static JSONArray update(JSONArray a,String id,boolean remove){validate(a);JSONArray b=new JSONArray();for(int i=0;i<a.length();i++){JSONObject j=a.optJSONObject(i);if(j==null)continue;if(id.equals(j.optString("id"))){if(remove)continue;SessionJournal.put(j,"done",true);}b.put(j);}return b;}
 static void show(Activity a){JSONArray list;try{list=load(a);}catch(RuntimeException e){new AlertDialog.Builder(a).setTitle("Ουρά έργων").setMessage("Η αποθηκευμένη ουρά δεν διαβάζεται. Δεν έγινε καμία αλλαγή.").setPositiveButton("Κλείσιμο",null).show();return;}ArrayList<String> labels=new ArrayList<>();labels.add("＋ Νέα προγραμματισμένη εργασία");long now=System.currentTimeMillis();java.text.DateFormat fmt=java.text.DateFormat.getDateTimeInstance();
  for(int i=0;i<list.length();i++){JSONObject j=list.optJSONObject(i);if(j==null){labels.add("Μη αναγνώσιμη εργασία");continue;}String tag=label(a,j);labels.add(tag+" "+j.optString("project")+" — "+j.optString("task")+"\n"+fmt.format(new Date(j.optLong("due"))));}
  new AlertDialog.Builder(a).setTitle("Ουρά έργων • "+dueCount(list,now)+" διαθέσιμες").setItems(labels.toArray(new String[0]),(d,i)->{if(i==0){add(a);return;}JSONObject j=list.optJSONObject(i-1);if(j==null)return;new AlertDialog.Builder(a).setTitle(j.optString("project")).setMessage(j.optString("task")).setItems(new String[]{"Αντιγραφή εργασίας","Σήμανση ολοκληρωμένης","Αφαίρεση από ουρά","Προετοιμασία εργασίας","Σύνδεση με δυναμικό ΤΒ","Αποδέσμευση εργασίας"},(x,k)->{if(k==0){((android.content.ClipboardManager)a.getSystemService(Context.CLIPBOARD_SERVICE)).setPrimaryClip(ClipData.newPlainText("LoopChat task",j.optString("task")));Toast.makeText(a,"Αντιγράφηκε",Toast.LENGTH_SHORT).show();}else if(k==3){prepare(a,j.optString("id"));return;}else if(k==4){if(a instanceof MainActivity)((MainActivity)a).startQueuedReview(j.optString("id"));return;}else if(k==5){if(a instanceof MainActivity)((MainActivity)a).reviewQueueRelease(j.optString("id"));return;}else try{if(a instanceof MainActivity&&!((MainActivity)a).projectsIdle()){Toast.makeText(a,"Πάτησε Παύση πριν αλλάξεις την ουρά",Toast.LENGTH_LONG).show();return;}if(!save(a,update(load(a),j.optString("id"),k==2)))Toast.makeText(a,"Αποτυχία αποθήκευσης",Toast.LENGTH_LONG).show();}catch(RuntimeException e){Toast.makeText(a,"Μη αναγνώσιμη ουρά — καμία αλλαγή",Toast.LENGTH_LONG).show();}show(a);}).setNegativeButton("Κλείσιμο",null).show();}).setNeutralButton("Επόμενη διαθέσιμη",(d,w)->{try{JSONObject j=nextDue(load(a),System.currentTimeMillis());if(j==null){Toast.makeText(a,"Δεν υπάρχει διαθέσιμη εργασία",Toast.LENGTH_SHORT).show();return;}new AlertDialog.Builder(a).setTitle("Προετοιμασία · "+j.optString("project")).setMessage(j.optString("task")+"\n\nΘα ανοίξει το συνδεδεμένο chat και θα αντιγραφεί η εργασία. Δεν θα αποσταλεί μήνυμα.").setPositiveButton("Προετοιμασία",(x,k)->prepare(a,j.optString("id"))).setNegativeButton("Άκυρο",null).show();}catch(RuntimeException e){Toast.makeText(a,"Μη αναγνώσιμη ουρά",Toast.LENGTH_LONG).show();}}).setNegativeButton("Κλείσιμο",null).show();
 }
 private static void add(Activity a){LinearLayout box=new LinearLayout(a);box.setOrientation(1);int pad=(int)(16*a.getResources().getDisplayMetrics().density);box.setPadding(pad,pad,pad,pad);
  EditText project=new EditText(a);project.setHint("Έργο");project.setText(ProjectNotes.current(a));box.addView(project);
  EditText task=new EditText(a);task.setHint("Επόμενη εργασία");task.setMinLines(2);box.addView(task);
  EditText hours=new EditText(a);hours.setHint("Ώρες μέχρι να είναι διαθέσιμη (0 = τώρα)");hours.setText("0");hours.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);box.addView(hours);
  TextView info=new TextView(a);info.setText("Η ώρα οργανώνει την τοπική ουρά. Δεν ξεκινά αυτόματα νέο chat ή αίτημα.");box.addView(info);
  AlertDialog d=new AlertDialog.Builder(a).setTitle("Προγραμματισμός εργασίας").setView(box).setPositiveButton("Αποθήκευση",null).setNegativeButton("Άκυρο",null).create();
  d.setOnShowListener(v->d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(w->{String p=project.getText().toString().trim(),t=task.getText().toString().trim();int h;try{h=Integer.parseInt(hours.getText().toString());if(h<0||h>8760)throw new NumberFormatException();}catch(Exception e){hours.setError("0–8760 ώρες");return;}if(p.isEmpty()||p.length()>100){project.setError("Όνομα 1–100 χαρακτήρες");return;}if(t.isEmpty()||t.length()>8000){task.setError("Εργασία 1–8000 χαρακτήρες");return;}JSONArray a1;try{a1=load(a);}catch(RuntimeException e){task.setError("Μη αναγνώσιμη ουρά — καμία αλλαγή");return;}if(a1.length()>=100){task.setError("Η ουρά έχει 100 εργασίες");return;}a1.put(item(p,t,System.currentTimeMillis()+h*3600000L));if(!save(a,a1)){task.setError("Αποτυχία αποθήκευσης");return;}d.dismiss();show(a);}));d.show();
 }
}
