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
 static java.util.List<String> names(Context c){
  java.util.TreeSet<String> out=new java.util.TreeSet<>();out.add(current(c));
  for(String k:prefs(c).getAll().keySet()){
   if(k.startsWith("project:"))out.add(k.substring(8));
   else if(k.startsWith("chatlinks:"))out.add(k.substring(10));
  }
  return new java.util.ArrayList<>(out);
 }
 static synchronized boolean createClassic(Context c,String name){
  if(!ProjectLinks.validName(name)||names(c).contains(name))return false;
  android.content.SharedPreferences store=prefs(c);String old=current(c);
  android.content.SharedPreferences.Editor edit=store.edit().putString(key(name),"{}").putString("current",name);
  if(!store.contains(key(old)))edit.putString(key(old),"{}");
  return edit.commit();
 }
 static synchronized boolean selectClassic(Context c,String name){
  if(!names(c).contains(name))return false;
  android.content.SharedPreferences store=prefs(c);String old=current(c);
  android.content.SharedPreferences.Editor edit=store.edit().putString("current",name);
  if(!store.contains(key(old)))edit.putString(key(old),"{}");
  return edit.commit();
 }
 static synchronized java.util.Map<String,java.util.List<String>> links(Context c){
  java.util.Map<String,java.util.List<String>> all=new java.util.LinkedHashMap<>();
  for(String name:names(c)){
   String raw=prefs(c).getString("chatlinks:"+name,"[]");
   try{
    JSONArray a=new JSONArray(raw);java.util.List<String> routes=new java.util.ArrayList<>();
    if(a.length()>ProjectLinks.MAX_HISTORY)throw new IllegalStateException("Όριο ιστορικού");
    for(int i=0;i<a.length();i++){String r=a.getString(i);if(ClassicBrowser.reopenUrl(r).isEmpty()||routes.contains(r))throw new IllegalStateException("Μη έγκυρο ιστορικό");routes.add(r);}
    for(String route:routes)if(!ProjectLinks.owner(all,route).isEmpty())throw new IllegalStateException("Ο ίδιος σύνδεσμος ανήκει σε περισσότερα έργα");
    all.put(name,routes);
   }catch(JSONException e){throw new IllegalStateException("Μη αναγνώσιμο ιστορικό",e);}
  }
  return all;
 }
 static String linkedUrl(Context c,String name){return ClassicBrowser.reopenUrl(ProjectLinks.active(links(c).getOrDefault(name,java.util.Collections.emptyList())));}
 /** Create and bind a pasted URL in one preferences transaction. */
 static synchronized boolean createLinkedClassic(Context c,String name,String url){
  if(!ProjectLinks.validName(name)||names(c).contains(name))return false;
  java.util.List<String> history=ProjectLinks.link(links(c),name,url);
  android.content.SharedPreferences store=prefs(c);String old=current(c);
  android.content.SharedPreferences.Editor edit=store.edit().putString(key(name),"{}").putString("chatlinks:"+name,new JSONArray(history).toString()).putString("current",name);
  if(!store.contains(key(old)))edit.putString(key(old),"{}");
  return edit.commit();
 }
 static synchronized boolean linkClassic(Context c,String name,String url){
  if(!names(c).contains(name))return false;
  java.util.List<String> history=ProjectLinks.link(links(c),name,url);
  android.content.SharedPreferences store=prefs(c);String old=current(c);
  android.content.SharedPreferences.Editor edit=store.edit().putString("chatlinks:"+name,new JSONArray(history).toString()).putString("current",name);
  if(!old.equals(name)&&!store.contains(key(old)))edit.putString(key(old),"{}");
  return edit.commit();
 }
 /** Mirror an already recorded transition into local history only. No navigation or message action. */
 static synchronized boolean recordClassicTransition(Context c,String name,String previous,String next){
  java.util.List<String> history=ProjectLinks.confirmedTransition(links(c),name,previous,next);
  if(history==null)return false;
  return prefs(c).edit().putString("chatlinks:"+name,new JSONArray(history).toString()).commit();
 }
 static synchronized boolean retireClassic(Context c,String name,String previous,String next){
  java.util.List<String> history=ProjectLinks.retire(links(c),name,previous,next);
  return history!=null&&prefs(c).edit().putString("chatlinks:"+name,new JSONArray(history).toString()).commit();
 }
 static String export(Context c){String name=current(c);JSONObject j=load(c,name);return "PROJECT: "+name+"\nMODE: "+j.optString("mode","Implementation")+"\nMISSION: "+j.optString("mission")+"\nCHECKPOINT: "+j.optString("checkpoint")+"\nNEXT TASK: "+j.optString("next")+"\nCONSTRAINTS: "+j.optString("constraints")+"\nUSER-VERIFIED MILESTONES: "+j.optInt("done")+"/"+j.optInt("total");}
 static ProjectPolicy policy(Context c){return ProjectPolicy.read(load(c,current(c)));}
 static String commandFor(Context c,String base,boolean attach){
  if(!attach)return base;
  JSONObject j=load(c,current(c));String mode=j.optString("mode","Implementation");
  String scope="Respect the project scope and do not perform unapproved external actions.";
  if("Design".equals(mode))scope="Design only. Do not edit repositories, deploy, publish or perform external changes.";
  else if("Deep research".equals(mode)||"Verification".equals(mode))scope="Research and verification only. Do not modify external systems or publish.";
  String notes=export(c);
  if(notes.length()>20000)throw new IllegalArgumentException("Project notes exceed 20000 characters");
  return base+"\n\n[User-selected project context]\n"+notes+"\nSCOPE: "+scope;
 }
 private static synchronized boolean saveNotes(Context c,String name,JSONObject notes,boolean fresh){
  if(fresh&&names(c).contains(name))return false;
  android.content.SharedPreferences store=prefs(c);String old=current(c);
  android.content.SharedPreferences.Editor edit=store.edit().putString(key(name),notes.toString()).putString("current",name);
  if(!old.equals(name)&&!store.contains(key(old)))edit.putString(key(old),"{}");
  return edit.commit();
 }
 private static EditText field(Activity a,LinearLayout box,String hint,String value,int lines){EditText e=new EditText(a);e.setHint(hint);e.setText(value);e.setGravity(Gravity.TOP);e.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE);e.setMinLines(lines);box.addView(e);return e;}
 static void show(Activity a,boolean active,Runnable copy){
  String name=current(a);
  java.util.List<String> names=names(a);
  if(active){edit(a,true,copy,name,false);return;}
  java.util.ArrayList<String> choices=new java.util.ArrayList<>();choices.add("＋ Νέο έργο");choices.addAll(names);
  new AlertDialog.Builder(a).setTitle("Έργα — τοπική βιβλιοθήκη").setItems(choices.toArray(new String[0]),(d,i)->{if(i==0)edit(a,false,copy,"",true);else edit(a,false,copy,choices.get(i),false);}).setNegativeButton("Κλείσιμο",null).show();
 }
 private static void edit(Activity a,boolean active,Runnable copy,String name,boolean fresh){
  JSONObject old=fresh?new JSONObject():load(a,name);
  ScrollView sc=new ScrollView(a);LinearLayout box=new LinearLayout(a);box.setOrientation(1);int pad=(int)(16*a.getResources().getDisplayMetrics().density);box.setPadding(pad,pad,pad,pad);sc.addView(box);
  EditText n=field(a,box,"Όνομα έργου",name,1);n.setEnabled(fresh&&!active);
  Spinner mode=new Spinner(a);String[] modes={"Implementation","Design","Deep research","Debugging","Verification","Optimization"};mode.setAdapter(new ArrayAdapter<String>(a,android.R.layout.simple_spinner_dropdown_item,modes));for(int i=0;i<modes.length;i++)if(modes[i].equals(old.optString("mode")))mode.setSelection(i);box.addView(mode);
  EditText mission=field(a,box,"Στόχος",old.optString("mission"),2), constraints=field(a,box,"Περιορισμοί",old.optString("constraints"),2),checkpoint=field(a,box,"Τελευταίο πιστοποιημένο αποτέλεσμα",old.optString("checkpoint"),3),next=field(a,box,"Επόμενη εργασία",old.optString("next"),3);
  EditText done=field(a,box,"Ολοκληρωμένα ορόσημα",String.valueOf(old.optInt("done")),1),total=field(a,box,"Σύνολο οροσήμων",String.valueOf(old.optInt("total")),1);
  done.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);total.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
  TextView info=new TextView(a);info.setText("Τα ορόσημα δηλώνονται από εσένα, δεν πιστοποιούνται αυτόματα από το μοντέλο.");box.addView(info);
  TextView policyLabel=new TextView(a);policyLabel.setText("Άδειες λειτουργίας LoopChat (όχι δικαιώματα εργαλείων του ChatGPT)");box.addView(policyLabel);
  CheckBox auto=new CheckBox(a),manual=new CheckBox(a),handoff=new CheckBox(a),background=new CheckBox(a);
  CheckBox[] permissions={auto,manual,handoff,background};String[] keys={"allowAuto","allowManual","allowHandoff","allowBackground"},permissionLabels={"Αυτόματες υποβολές","Χειροκίνητη δοκιμαστική υποβολή","Μετάβαση συνομιλίας","Λειτουργία παρασκηνίου"};
  for(int i=0;i<permissions.length;i++){permissions[i].setText(permissionLabels[i]);permissions[i].setChecked(old.optBoolean(keys[i],true));permissions[i].setEnabled(!active);box.addView(permissions[i]);}
  Button versions=new Button(a);versions.setText("Προηγούμενα checkpoints");versions.setOnClickListener(v->{JSONArray h=old.optJSONArray("history");if(h==null||h.length()==0){Toast.makeText(a,"Δεν υπάρχουν παλιότερα checkpoints",Toast.LENGTH_SHORT).show();return;}String[] labels=new String[h.length()];for(int i=0;i<h.length();i++){JSONObject x=h.optJSONObject(h.length()-1-i);labels[i]=x==null?"":x.optString("checkpoint");}new AlertDialog.Builder(a).setTitle("Ιστορικό checkpoints").setItems(labels,(d,i)->{if(!active)checkpoint.setText(labels[i]);}).setNegativeButton("Κλείσιμο",null).show();});box.addView(versions);
  AlertDialog d=new AlertDialog.Builder(a).setTitle("Έργο / Checkpoint").setView(sc).setNegativeButton("Κλείσιμο",null).setNeutralButton("Αντιγραφή",null).setPositiveButton("Αποθήκευση",null).create();
  d.setOnShowListener(v->{d.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(w->{String text="PROJECT: "+n.getText()+"\nMODE: "+mode.getSelectedItem()+"\nMISSION: "+mission.getText()+"\nCONSTRAINTS: "+constraints.getText()+"\nCHECKPOINT: "+checkpoint.getText()+"\nNEXT TASK: "+next.getText();((android.content.ClipboardManager)a.getSystemService(Context.CLIPBOARD_SERVICE)).setPrimaryClip(ClipData.newPlainText("LoopChat checkpoint",text));Toast.makeText(a,"Αντιγράφηκε",Toast.LENGTH_SHORT).show();});d.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(!active);d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(w->{String id=n.getText().toString().trim();if(id.isEmpty()||id.length()>100){n.setError("Όνομα 1–100 χαρακτήρες");return;}if(fresh&&names(a).contains(id)){n.setError("Το έργο υπάρχει ήδη");return;}
 int complete,all;try{complete=Integer.parseInt(done.getText().toString());all=Integer.parseInt(total.getText().toString());if(complete<0||all<0||complete>all)throw new NumberFormatException();}catch(NumberFormatException e){total.setError("Το σύνολο πρέπει να είναι ≥ ολοκληρωμένα");return;}
 JSONObject j=new JSONObject();for(int i=0;i<permissions.length;i++)SessionJournal.put(j,keys[i],permissions[i].isChecked());SessionJournal.put(j,"done",complete);SessionJournal.put(j,"total",all);
 JSONArray history=old.optJSONArray("history");if(history==null)history=new JSONArray();String previous=old.optString("checkpoint");if(!previous.isEmpty()&&!previous.equals(checkpoint.getText().toString())){JSONObject record=new JSONObject();SessionJournal.put(record,"time",System.currentTimeMillis());SessionJournal.put(record,"checkpoint",previous);history.put(record);}JSONArray bounded=new JSONArray();for(int i=Math.max(0,history.length()-10);i<history.length();i++)bounded.put(history.optJSONObject(i));SessionJournal.put(j,"history",bounded);
 SessionJournal.put(j,"mode",String.valueOf(mode.getSelectedItem()));SessionJournal.put(j,"mission",mission.getText().toString());SessionJournal.put(j,"constraints",constraints.getText().toString());SessionJournal.put(j,"checkpoint",checkpoint.getText().toString());SessionJournal.put(j,"next",next.getText().toString());if(!saveNotes(a,id,j,fresh)){Toast.makeText(a,"Αποτυχία αποθήκευσης",Toast.LENGTH_LONG).show();return;}d.dismiss();});});d.show();
 }
}
