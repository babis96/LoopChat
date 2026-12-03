package gr.loopchat.app;
import android.content.Context;
import android.content.SharedPreferences;
import org.json.*;
import java.util.*;

/** Separate private store; never rewrites the legacy project library or session journal. */
final class MissionStore {
 static final int MAX_MISSIONS=50, MAX_BYTES=256000;
 private final SharedPreferences prefs;
 private static final Object LOCK=new Object();
 MissionStore(Context c){this(c,"loopchat_missions_v1");}
 MissionStore(Context c,String preferenceName){prefs=c.getSharedPreferences(preferenceName,Context.MODE_PRIVATE);}
 private static String key(String id){MissionModel.check(MissionModel.id(id),"Μη έγκυρο ID");return "mission:"+id;}
 List<String> ids(){List<String> ids=new ArrayList<>();for(String k:prefs.getAll().keySet())if(k.startsWith("mission:"))ids.add(k.substring(8));Collections.sort(ids);return ids;}
 JSONObject get(String id)throws JSONException{
  String raw=prefs.getString(key(id),null);MissionModel.check(raw!=null&&raw.length()<=MAX_BYTES,"Μη αναγνώσιμο έργο");
  JSONObject j=new JSONObject(raw);MissionModel.check(MissionModel.integer(j,"version")==MissionModel.VERSION&&id.equals(j.getString("id")),"Άγνωστη έκδοση ή ασυμφωνία έργου");
  MissionModel.integer(j,"revision");return j;
 }
 private void write(JSONObject j)throws JSONException{
  String raw=j.toString();MissionModel.check(raw.length()<=MAX_BYTES,"Το έργο υπερβαίνει το όριο αποθήκευσης");
  MissionModel.check(prefs.edit().putString(key(j.getString("id")),raw).commit(),"Αποτυχία αποθήκευσης");
 }
 JSONObject create(String title,String goal,String constraints,List<String> criteria,String legacy)throws JSONException{synchronized(LOCK){
  MissionModel.check(ids().size()<MAX_MISSIONS,"Μέγιστο 50 έργα");
  String id=UUID.randomUUID().toString();JSONObject j=MissionModel.create(id,title,goal,constraints,criteria,legacy);write(j);return j;
 }}
 JSONObject importReport(String id,int expectedRevision,String raw)throws JSONException{synchronized(LOCK){
  JSONObject current=get(id);MissionModel.check(MissionModel.integer(current,"revision")==expectedRevision,"Το έργο άλλαξε — άνοιξέ το ξανά");
  JSONObject updated=MissionModel.importReport(current,raw);write(updated);return updated;
 }}
 JSONObject review(String id,int expectedRevision,String criterion,String note,boolean accepted)throws JSONException{synchronized(LOCK){
  JSONObject current=get(id);MissionModel.check(MissionModel.integer(current,"revision")==expectedRevision,"Το έργο άλλαξε — άνοιξέ το ξανά");
  JSONObject updated=MissionModel.review(current,criterion,note,accepted);write(updated);return updated;
 }}
 JSONObject approvePlan(String id,int expectedRevision,String raw,int budget)throws JSONException{synchronized(LOCK){
  JSONObject current=get(id);MissionModel.check(MissionModel.integer(current,"revision")==expectedRevision,"Το έργο άλλαξε — άνοιξέ το ξανά");
  JSONObject updated=MissionPlan.approve(current,raw,budget);write(updated);return updated;
 }}
 JSONObject taskEvent(String id,int expectedRevision,String task,String action,String note)throws JSONException{synchronized(LOCK){
  JSONObject current=get(id);MissionModel.check(MissionModel.integer(current,"revision")==expectedRevision,"Το έργο άλλαξε — άνοιξέ το ξανά");
  JSONObject updated=MissionPlan.transition(current,task,action,note);write(updated);return updated;
 }}
 JSONObject attachEvidence(String id,int rev,String task,String kind,String reference,String excerpt)throws Exception{synchronized(LOCK){
  JSONObject current=get(id);MissionModel.check(current.getInt("revision")==rev,"Το έργο άλλαξε");
  JSONObject updated=MissionEvidence.attach(current,task,kind,reference,excerpt);write(updated);return updated;
 }}
 JSONObject invalidate(String id,int rev,String task,String reason)throws JSONException{synchronized(LOCK){
  JSONObject current=get(id);MissionModel.check(current.getInt("revision")==rev,"Το έργο άλλαξε");
  JSONObject updated=MissionEvidence.invalidate(current,task,reason);write(updated);return updated;
 }}
 JSONObject amendPlan(String id,int rev,String raw,int budget)throws JSONException{synchronized(LOCK){
  JSONObject current=get(id);MissionModel.check(current.getInt("revision")==rev,"Το έργο άλλαξε");
  JSONObject updated=MissionPlan.amend(current,raw,budget);write(updated);return updated;
 }}
}
