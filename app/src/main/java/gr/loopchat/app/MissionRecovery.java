package gr.loopchat.app;
import org.json.*;
import java.util.*;

/** Read-only consistency checks and exact prepared prompt, never evidence of remote delivery. */
final class MissionRecovery {
 static void require(boolean ok,String message){MissionModel.check(ok,"Ασυνέπεια έργου: "+message);}
 static String inspect(JSONObject m)throws JSONException{
  require(MissionModel.id(m.getString("id"))&&MissionModel.integer(m,"revision")>=0&&MissionModel.integer(m,"maxCost")==0,"ταυτότητα/κόστος");
  if(m.optBoolean("restoreReviewRequired"))return "REVIEW_ARCHIVE";
  JSONObject p=m.optJSONObject("plan");if(p==null){require(!m.has("plan")||m.isNull("plan"),"σχέδιο");return "PLAN_REQUIRED";}
  JSONArray a=p.getJSONArray("tasks");int spent=MissionModel.integer(p,"spent"),cap=MissionModel.integer(p,"maxAttempts"),sum=0,running=0,unknown=0,review=0;
  require(a.length()>=1&&a.length()<=40&&cap>=1&&cap<=100&&spent<=cap&&MissionModel.integer(p,"maxCost")==0,"όρια");
  Map<String,JSONObject> by=new LinkedHashMap<>();Set<String> criteria=new HashSet<>();JSONArray cs=m.getJSONArray("criteria");for(int i=0;i<cs.length();i++)criteria.add(cs.getJSONObject(i).getString("id"));
  Set<String> covered=new HashSet<>();
  for(int i=0;i<a.length();i++){
   JSONObject t=a.getJSONObject(i);String id=t.getString("id"),state=t.getString("state"),cid=t.getString("criterion");int attempts=MissionModel.integer(t,"attempts"),max=MissionModel.integer(t,"maxAttempts");
   require(MissionModel.id(id)&&!by.containsKey(id)&&criteria.contains(cid)&&t.get("approvalRequired") instanceof Boolean,"εργασία");
   require(Arrays.asList("PENDING","RUNNING","UNKNOWN","REVIEW","FAILED","USER_ACCEPTED").contains(state)&&max>=1&&max<=5&&attempts<=max&&("PENDING".equals(state)||attempts>0),"κατάσταση/προσπάθειες");
   JSONArray h=t.getJSONArray("history");int starts=0;for(int j=0;j<h.length();j++){JSONObject e=h.getJSONObject(j);if("START".equals(e.getString("action"))){starts++;require(MissionModel.integer(e,"attempt")==starts,"σειρά προσπαθειών");}}
   require(starts==attempts,"ιστορικό προσπαθειών");
   sum+=attempts;by.put(id,t);covered.add(cid);if("RUNNING".equals(state))running++;if("UNKNOWN".equals(state))unknown++;if("REVIEW".equals(state))review++;
  }
  require(sum==spent&&covered.equals(criteria),"προϋπολογισμός ή κάλυψη κριτηρίων");
  Set<String> visiting=new HashSet<>(),done=new HashSet<>();for(String id:by.keySet())visit(id,by,visiting,done);
  for(JSONObject t:by.values())if(Arrays.asList("RUNNING","REVIEW","USER_ACCEPTED","UNKNOWN").contains(t.getString("state")))require(MissionPlan.depsAccepted(p,t),"μη αποδεκτή εξάρτηση");
  if(p.has("batch")){
   JSONObject b=p.getJSONObject("batch");JSONArray items=b.getJSONArray("items");require(MissionModel.id(b.getString("id"))&&"RESPONSE_CONTENT_ONLY".equals(b.getString("scope"))&&items.length()>=2&&items.length()<=5&&running==items.length()&&unknown==0&&review==0,"ομάδα");
   Set<String> ids=new HashSet<>();for(int i=0;i<items.length();i++){JSONObject x=items.getJSONObject(i);String id=x.getString("task");JSONObject t=by.get(id);require(t!=null&&ids.add(id)&&"RUNNING".equals(t.getString("state"))&&t.getInt("attempts")==MissionModel.integer(x,"attempt")&&!t.getBoolean("approvalRequired"),"ταυτότητα ομάδας");}
   return "RESOLVE_BATCH";
  }
  require(running<=1&&(running==0||(unknown==0&&review==0)),"ανταγωνιστικές προσπάθειες");
  if(unknown>0)return "RECONCILE_FIRST";if(running>0)return "RESOLVE_TASK";if(review>0)return "REVIEW_EXISTING";return "ROUTE_WORKSPACE";
 }
 private static void visit(String id,Map<String,JSONObject> by,Set<String> visiting,Set<String> done)throws JSONException{
  require(by.containsKey(id)&&!visiting.contains(id),"κύκλος ή άγνωστη εξάρτηση");if(done.contains(id))return;visiting.add(id);
  JSONArray deps=by.get(id).getJSONArray("deps");Set<String> seen=new HashSet<>();for(int i=0;i<deps.length();i++){Object d=deps.get(i);require(d instanceof String&&seen.add((String)d),"διπλή ή μη έγκυρη εξάρτηση");visit((String)d,by,visiting,done);}
  visiting.remove(id);done.add(id);
 }
 private static String digest(String text){
  try{return MissionEvidence.hash(text);}catch(Exception e){throw new IllegalStateException("SHA-256 unavailable",e);}
 }
 static void seal(JSONObject m,String prompt)throws JSONException{
  String action=inspect(m);require("RESOLVE_TASK".equals(action)||"RESOLVE_BATCH".equals(action),"δεν υπάρχει ενεργή προσπάθεια");
  m.put("preparedPrompt",new JSONObject().put("revision",m.getInt("revision")).put("action",action).put("text",MissionWorkspace.bounded(prompt)).put("sha256",digest(prompt)).put("planSha256",digest(m.getJSONObject("plan").toString())));
 }
 static void validate(JSONObject m)throws JSONException{
  String action=inspect(m);if(!m.has("preparedPrompt"))return;
  JSONObject p=m.getJSONObject("preparedPrompt");require(action.equals(p.getString("action"))&&("RESOLVE_TASK".equals(action)||"RESOLVE_BATCH".equals(action))&&p.getInt("revision")==m.getInt("revision"),"προετοιμασμένο prompt");
  String text=MissionModel.str(p,"text",48000);require(digest(text).equals(p.getString("sha256")),"αλλοιωμένο prompt");require(digest(m.getJSONObject("plan").toString()).equals(p.getString("planSha256")),"αλλοιωμένο σχέδιο ενεργής προσπάθειας");
 }
 static String prepared(JSONObject m)throws JSONException{
  validate(m);JSONObject p=m.optJSONObject("preparedPrompt");if(p!=null)return p.getString("text");
  String action=inspect(m);require("RESOLVE_TASK".equals(action)||"RESOLVE_BATCH".equals(action),"δεν υπάρχει εκκρεμές prompt");
  return "RESOLVE_BATCH".equals(action)?MissionBatch.prompt(m):MissionPlan.workPrompt(m);
 }
 static String notice(JSONObject m)throws JSONException{
  String action=inspect(m);
  if("RESOLVE_TASK".equals(action)||"RESOLVE_BATCH".equals(action))return (m.has("preparedPrompt")?"Το ακριβές προετοιμασμένο prompt έχει αποθηκευτεί.":"Παλιά προσπάθεια: το prompt ανακατασκευάζεται, δεν υπάρχει αποθηκευμένο ακριβές αντίγραφο.")+" Δεν γνωρίζουμε αν στάλθηκε ή ολοκληρώθηκε. Έλεγξε πρώτα την υπάρχουσα συνομιλία. Καμία αυτόματη επανάληψη.";
  if("RECONCILE_FIRST".equals(action))return "Εκκρεμεί διευκρίνιση πραγματικής έκβασης. Μην επαναλαμβάνεις ενέργειες.";
  if("REVIEW_EXISTING".equals(action))return "Υπάρχουν αποθηκευμένες αναφορές προς αξιολόγηση. Δεν απαιτείται νέα προσπάθεια.";
  return "";
 }
}
