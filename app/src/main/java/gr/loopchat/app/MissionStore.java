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
  MissionModel.boundJson(raw,MAX_BYTES);
  JSONObject j=new JSONObject(raw);MissionModel.check(MissionModel.integer(j,"version")==MissionModel.VERSION&&id.equals(j.getString("id")),"Άγνωστη έκδοση ή ασυμφωνία έργου");
  MissionModel.integer(j,"revision");MissionRecovery.validate(j);return j;
 }
 String rawSnapshot(String id){return prefs.getString(key(id),"");}
 private void write(JSONObject j)throws JSONException{
  String action=MissionRecovery.inspect(j);if(!"RESOLVE_TASK".equals(action)&&!"RESOLVE_BATCH".equals(action))j.remove("preparedPrompt");
  MissionRecovery.validate(j);
  String raw=j.toString();MissionModel.boundJson(raw,MAX_BYTES);
  MissionModel.check(prefs.edit().putString(key(j.getString("id")),raw).commit(),"Αποτυχία αποθήκευσης");
 }
 JSONObject create(String title,String goal,String constraints,List<String> criteria,String legacy)throws JSONException{synchronized(LOCK){
  MissionModel.check(ids().size()<MAX_MISSIONS,"Μέγιστο 50 έργα");
  String id=UUID.randomUUID().toString();JSONObject j=MissionModel.create(id,title,goal,constraints,criteria,legacy);write(j);return j;
 }}
 JSONObject createFromLegacy(Context c,String title,String goal,String constraints,List<String> criteria,String name,String expected)throws JSONException{synchronized(LOCK){
  MissionModel.check(ids().size()<MAX_MISSIONS,"Μέγιστο 50 έργα");
  JSONObject context=LegacyMissionContext.capture(name,expected);
  String current=c.getSharedPreferences("loopchat_projects",Context.MODE_PRIVATE).getString("project:"+name,null);
  MissionModel.check(expected.equals(current),"Το παλιό έργο άλλαξε — άνοιξέ το ξανά");
  JSONObject j=MissionModel.create(UUID.randomUUID().toString(),title,goal,constraints,criteria,name);
  j.put("legacyContext",context);write(j);return j;
 }}
 JSONObject importReport(String id,int expectedRevision,String raw)throws JSONException{synchronized(LOCK){
  JSONObject current=get(id);MissionModel.check(MissionModel.integer(current,"revision")==expectedRevision,"Το έργο άλλαξε — άνοιξέ το ξανά");
  MissionModel.check(!current.optBoolean("restoreReviewRequired"),"Απαιτείται έλεγχος του αντιγράφου");
  MissionModel.check(MissionWorkspace.criterionReviewAvailable(current),"Ολοκλήρωσε πρώτα την τρέχουσα εργασία και το σχέδιο");
  JSONObject updated=MissionModel.importReport(current,raw);write(updated);return updated;
 }}
 JSONObject review(String id,int expectedRevision,String criterion,String note,boolean accepted)throws JSONException{synchronized(LOCK){
  JSONObject current=get(id);MissionModel.check(MissionModel.integer(current,"revision")==expectedRevision,"Το έργο άλλαξε — άνοιξέ το ξανά");
  MissionModel.check(!current.optBoolean("restoreReviewRequired"),"Απαιτείται έλεγχος του αντιγράφου");
  MissionModel.check(MissionWorkspace.criterionReviewAvailable(current),"Ολοκλήρωσε πρώτα την τρέχουσα εργασία και το σχέδιο");
  JSONObject updated=MissionModel.review(current,criterion,note,accepted);write(updated);return updated;
 }}
 JSONObject approvePlan(String id,int expectedRevision,String raw,int budget)throws JSONException{synchronized(LOCK){
  JSONObject current=get(id);MissionModel.check(MissionModel.integer(current,"revision")==expectedRevision,"Το έργο άλλαξε — άνοιξέ το ξανά");
  MissionModel.check(!current.optBoolean("restoreReviewRequired"),"Απαιτείται έλεγχος του αντιγράφου");
  JSONObject updated=MissionPlan.approve(current,raw,budget);write(updated);return updated;
 }}
 JSONObject taskEvent(String id,int expectedRevision,String task,String action,String note)throws JSONException{synchronized(LOCK){
  JSONObject current=get(id);MissionModel.check(MissionModel.integer(current,"revision")==expectedRevision,"Το έργο άλλαξε — άνοιξέ το ξανά");
  MissionModel.check(!current.optBoolean("restoreReviewRequired"),"Απαιτείται έλεγχος του αντιγράφου");
  JSONObject updated=MissionPlan.transition(current,task,action,note);if("START".equals(action))MissionRecovery.seal(updated,MissionPlan.workPrompt(updated));write(updated);return updated;
 }}
 JSONObject attachEvidence(String id,int rev,String task,String kind,String reference,String excerpt)throws Exception{synchronized(LOCK){
  JSONObject current=get(id);MissionModel.check(current.getInt("revision")==rev,"Το έργο άλλαξε");
  MissionModel.check(!current.optBoolean("restoreReviewRequired"),"Απαιτείται έλεγχος του αντιγράφου");
  JSONObject updated=MissionEvidence.attach(current,task,kind,reference,excerpt);write(updated);return updated;
 }}
 JSONObject invalidate(String id,int rev,String task,String reason)throws JSONException{synchronized(LOCK){
  JSONObject current=get(id);MissionModel.check(current.getInt("revision")==rev,"Το έργο άλλαξε");
  MissionModel.check(!current.optBoolean("restoreReviewRequired"),"Απαιτείται έλεγχος του αντιγράφου");
  JSONObject updated=MissionEvidence.invalidate(current,task,reason);write(updated);return updated;
 }}
 JSONObject amendPlan(String id,int rev,String raw,int budget)throws JSONException{synchronized(LOCK){
  JSONObject current=get(id);MissionModel.check(current.getInt("revision")==rev,"Το έργο άλλαξε");
  MissionModel.check(!current.optBoolean("restoreReviewRequired"),"Απαιτείται έλεγχος του αντιγράφου");
  JSONObject updated=MissionPlan.amend(current,raw,budget);write(updated);return updated;
 }}
 JSONObject restore(String raw)throws JSONException{synchronized(LOCK){
  MissionModel.check(ids().size()<MAX_MISSIONS,"Μέγιστο 50 έργα");String id=UUID.randomUUID().toString();
  JSONObject draft=MissionBackup.restoreDraft(raw,id);MissionRecovery.validate(draft);MissionModel.boundJson(draft.toString(),MAX_BYTES);
  MissionModel.check(prefs.edit().putString(key(id),draft.toString()).putString("archive:"+id,raw).commit(),"Αποτυχία αποθήκευσης αντιγράφου");return draft;
 }}
 String archive(String id){return prefs.getString("archive:"+id,"");}
 JSONObject confirmRestore(String id,int rev,String note)throws JSONException{synchronized(LOCK){
  JSONObject current=get(id);MissionModel.check(current.getInt("revision")==rev&&!archive(id).isEmpty(),"Το έργο άλλαξε ή λείπει το αντίγραφο");
  JSONObject updated=MissionBackup.confirmReview(current,note);write(updated);return updated;
 }}
 JSONObject importTaskResult(String id,int rev,String raw)throws JSONException{synchronized(LOCK){
  JSONObject current=get(id);MissionModel.check(current.getInt("revision")==rev&&!current.optBoolean("restoreReviewRequired"),"Το έργο άλλαξε ή απαιτεί έλεγχο");
  JSONObject updated=MissionResult.importResult(current,raw);write(updated);return updated;
 }}
 JSONObject intakeDraft()throws JSONException{
  String raw=prefs.getString("intake:draft",null);return raw==null?null:new JSONObject(raw);
 }
 JSONObject startIntake(String goal,String constraints,String profile)throws JSONException{synchronized(LOCK){
  MissionModel.check(intakeDraft()==null,"Υπάρχει εκκρεμής πρόταση. Συνέχισε ή ακύρωσέ την.");
  MissionModel.check(ids().size()<MAX_MISSIONS,"Μέγιστο 50 έργα");
  JSONObject d=MissionIntake.draft(UUID.randomUUID().toString(),goal,constraints,profile);
  MissionModel.check(prefs.edit().putString("intake:draft",d.toString()).commit(),"Αποτυχία αποθήκευσης");return d;
 }}
 void cancelIntake(String id)throws JSONException{synchronized(LOCK){
  JSONObject d=intakeDraft();MissionModel.check(d!=null&&id.equals(d.getString("id")),"Η πρόταση άλλαξε");
  MissionModel.check(prefs.edit().remove("intake:draft").commit(),"Αποτυχία ακύρωσης");
 }}
 JSONObject approveIntake(String id,String raw,int budget)throws JSONException{synchronized(LOCK){
  JSONObject d=intakeDraft();MissionModel.check(d!=null&&id.equals(d.getString("id"))&&!ids().contains(id),"Η πρόταση άλλαξε");
  MissionModel.check(ids().size()<MAX_MISSIONS,"Μέγιστο 50 έργα");
  JSONObject m=MissionIntake.candidate(d,raw,budget);MissionRecovery.validate(m);String data=m.toString();MissionModel.boundJson(data,MAX_BYTES);
  MissionModel.check(prefs.edit().putString(key(id),data).remove("intake:draft").commit(),"Αποτυχία αποθήκευσης");return m;
 }}
 JSONObject diagnoseTask(String id,int rev,String task,String failure,String reason,Set<String> available)throws JSONException{synchronized(LOCK){
  JSONObject current=get(id);MissionModel.check(current.getInt("revision")==rev&&!current.optBoolean("restoreReviewRequired"),"Το έργο άλλαξε ή απαιτεί έλεγχο");
  JSONObject updated=MissionStrategy.diagnose(current,task,failure,reason,available);write(updated);return updated;
 }}
 JSONObject decompose(String id,int rev,String raw)throws JSONException{synchronized(LOCK){
  JSONObject current=get(id);MissionModel.check(current.getInt("revision")==rev&&!current.optBoolean("restoreReviewRequired"),"Το έργο άλλαξε ή απαιτεί έλεγχο");
  JSONObject updated=MissionHierarchy.candidate(current,raw);write(updated);return updated;
 }}
 List<String> portfolioIds(){List<String> ids=new ArrayList<>();for(String k:prefs.getAll().keySet())if(k.startsWith("portfolio:"))ids.add(k.substring(10));Collections.sort(ids);return ids;}
 JSONObject portfolio(String id)throws JSONException{
  MissionModel.check(MissionModel.id(id),"Μη έγκυρο ID");String raw=prefs.getString("portfolio:"+id,null);MissionModel.check(raw!=null,"Δεν υπάρχει ομάδα έργων");JSONObject g=new JSONObject(raw);MissionModel.check(id.equals(g.getString("id"))&&g.getInt("version")==1,"Μη έγκυρη ομάδα");return g;
 }
 JSONObject createPortfolio(String title,String goal,List<String> members)throws JSONException{synchronized(LOCK){
  MissionModel.check(portfolioIds().size()<20,"Μέχρι 20 ομάδες έργων");for(String member:members)get(member);
  JSONObject g=MissionPortfolio.create(UUID.randomUUID().toString(),title,goal,members);
  MissionModel.check(prefs.edit().putString("portfolio:"+g.getString("id"),g.toString()).commit(),"Αποτυχία αποθήκευσης ομάδας");return g;
 }}
 JSONObject portfolioStatus(String id)throws JSONException{synchronized(LOCK){
  JSONObject group=portfolio(id);JSONArray members=group.getJSONArray("members");Map<String,JSONObject> found=new LinkedHashMap<>();
  for(int i=0;i<members.length();i++){String k=members.getString(i);try{found.put(k,get(k));}catch(Exception ignored){}}
  return MissionPortfolio.inspect(group,found);
 }}
 JSONObject startBatch(String id,int rev,List<String> tasks)throws JSONException{synchronized(LOCK){
  JSONObject current=get(id);MissionModel.check(current.getInt("revision")==rev,"Το έργο άλλαξε");
  JSONObject updated=MissionBatch.prepare(current,tasks);MissionRecovery.seal(updated,MissionBatch.prompt(updated));write(updated);return updated;
 }}
 JSONObject importBatch(String id,int rev,String raw)throws JSONException{synchronized(LOCK){
  JSONObject current=get(id);MissionModel.check(current.getInt("revision")==rev&&!current.optBoolean("restoreReviewRequired"),"Το έργο άλλαξε ή απαιτεί έλεγχο");
  JSONObject updated=MissionBatch.importResult(current,raw);write(updated);return updated;
 }}
 JSONObject abandonBatch(String id,int rev,String reason)throws JSONException{synchronized(LOCK){
  JSONObject current=get(id);MissionModel.check(current.getInt("revision")==rev&&!current.optBoolean("restoreReviewRequired"),"Το έργο άλλαξε ή απαιτεί έλεγχο");
  JSONObject updated=MissionBatch.abandon(current,reason);write(updated);return updated;
 }}
}
