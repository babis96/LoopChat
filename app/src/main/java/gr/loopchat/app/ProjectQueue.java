package gr.loopchat.app;
import android.app.*;
import android.content.*;
import android.widget.*;
import org.json.*;
import java.util.*;

/** A local planning queue. Due items never start external actions automatically. */
final class ProjectQueue {
 private static android.content.SharedPreferences prefs(Context c){return c.getSharedPreferences("loopchat_queue",Context.MODE_PRIVATE);}
 static JSONArray load(Context c){try{return new JSONArray(prefs(c).getString("items","[]"));}catch(Exception e){return new JSONArray();}}
 static boolean save(Context c,JSONArray a){return prefs(c).edit().putString("items",a.toString()).commit();}
 static JSONObject item(String project,String task,long due){JSONObject j=new JSONObject();SessionJournal.put(j,"id",UUID.randomUUID().toString());SessionJournal.put(j,"project",project);SessionJournal.put(j,"task",task);SessionJournal.put(j,"due",due);SessionJournal.put(j,"done",false);return j;}
 static int dueCount(JSONArray a,long now){int n=0;for(int i=0;i<a.length();i++){JSONObject j=a.optJSONObject(i);if(j!=null&&!j.optBoolean("done")&&j.optLong("due")<=now)n++;}return n;}
 static JSONArray update(JSONArray a,String id,boolean remove){JSONArray b=new JSONArray();for(int i=0;i<a.length();i++){JSONObject j=a.optJSONObject(i);if(j==null)continue;if(id.equals(j.optString("id"))){if(remove)continue;SessionJournal.put(j,"done",true);}b.put(j);}return b;}
 static void show(Activity a){JSONArray list=load(a);ArrayList<String> labels=new ArrayList<>();labels.add("＋ Νέα προγραμματισμένη εργασία");long now=System.currentTimeMillis();java.text.DateFormat fmt=java.text.DateFormat.getDateTimeInstance();
  for(int i=0;i<list.length();i++){JSONObject j=list.optJSONObject(i);if(j==null){labels.add("Μη αναγνώσιμη εργασία");continue;}String tag=j.optBoolean("done")?"✓":j.optLong("due")<=now?"●":"◷";labels.add(tag+" "+j.optString("project")+" — "+j.optString("task")+"\n"+fmt.format(new Date(j.optLong("due"))));}
  new AlertDialog.Builder(a).setTitle("Ουρά έργων • "+dueCount(list,now)+" διαθέσιμες").setItems(labels.toArray(new String[0]),(d,i)->{if(i==0){add(a);return;}JSONObject j=list.optJSONObject(i-1);if(j==null)return;new AlertDialog.Builder(a).setTitle(j.optString("project")).setMessage(j.optString("task")).setItems(new String[]{"Αντιγραφή εργασίας","Σήμανση ολοκληρωμένης","Αφαίρεση από ουρά"},(x,k)->{if(k==0){((android.content.ClipboardManager)a.getSystemService(Context.CLIPBOARD_SERVICE)).setPrimaryClip(ClipData.newPlainText("LoopChat task",j.optString("task")));Toast.makeText(a,"Αντιγράφηκε",Toast.LENGTH_SHORT).show();}else if(!save(a,update(load(a),j.optString("id"),k==2)))Toast.makeText(a,"Αποτυχία αποθήκευσης",Toast.LENGTH_LONG).show();show(a);}).setNegativeButton("Κλείσιμο",null).show();}).setNegativeButton("Κλείσιμο",null).show();
 }
 private static void add(Activity a){LinearLayout box=new LinearLayout(a);box.setOrientation(1);int pad=(int)(16*a.getResources().getDisplayMetrics().density);box.setPadding(pad,pad,pad,pad);
  EditText project=new EditText(a);project.setHint("Έργο");project.setText(ProjectNotes.current(a));box.addView(project);
  EditText task=new EditText(a);task.setHint("Επόμενη εργασία");task.setMinLines(2);box.addView(task);
  EditText hours=new EditText(a);hours.setHint("Ώρες μέχρι να είναι διαθέσιμη (0 = τώρα)");hours.setText("0");hours.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);box.addView(hours);
  TextView info=new TextView(a);info.setText("Η ώρα οργανώνει την τοπική ουρά. Δεν ξεκινά αυτόματα νέο chat ή αίτημα.");box.addView(info);
  AlertDialog d=new AlertDialog.Builder(a).setTitle("Προγραμματισμός εργασίας").setView(box).setPositiveButton("Αποθήκευση",null).setNegativeButton("Άκυρο",null).create();
  d.setOnShowListener(v->d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(w->{String p=project.getText().toString().trim(),t=task.getText().toString().trim();int h;try{h=Integer.parseInt(hours.getText().toString());if(h<0||h>8760)throw new NumberFormatException();}catch(Exception e){hours.setError("0–8760 ώρες");return;}if(p.isEmpty()||p.length()>100){project.setError("Όνομα 1–100 χαρακτήρες");return;}if(t.isEmpty()||t.length()>8000){task.setError("Εργασία 1–8000 χαρακτήρες");return;}JSONArray a1=load(a);if(a1.length()>=100){task.setError("Η ουρά έχει 100 εργασίες");return;}a1.put(item(p,t,System.currentTimeMillis()+h*3600000L));if(!save(a,a1)){task.setError("Αποτυχία αποθήκευσης");return;}d.dismiss();show(a);}));d.show();
 }
}
