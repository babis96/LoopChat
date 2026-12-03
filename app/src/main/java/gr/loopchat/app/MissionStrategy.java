package gr.loopchat.app;
import org.json.*;
import java.util.*;

/** User-confirmed failure classification and local advisory policy. No remote execution. */
final class MissionStrategy {
 static final String[] FAILURES={"QA_FAILED","CAPABILITY_MISSING","EVIDENCE_MISSING","STALE_APPROACH","UNKNOWN_EFFECT","ACCESS_DENIED","USAGE_LIMIT","USER_APPROVAL_REQUIRED","RESOURCE_LIMIT"};
 static final String[] MODES={"READ_ONLY","LOCAL_ANALYSIS","DOCUMENTATION","ALTERNATIVE_IMPLEMENTATION","CONTROLLED_TEST"};
 static JSONObject advise(String failure,int remaining,boolean unresolved,boolean stopped,Set<String> available,Set<String> tried)throws JSONException{
  MissionModel.check(Arrays.asList(FAILURES).contains(failure)&&remaining>=0&&remaining<=100,"Μη έγκυρη διάγνωση");
  MissionModel.check(Arrays.asList(MODES).containsAll(available)&&Arrays.asList(MODES).containsAll(tried),"Άγνωστη μέθοδος");
  if(stopped)return result("STOP","");
  if("USAGE_LIMIT".equals(failure)||"ACCESS_DENIED".equals(failure))return result("STOP_AT_SERVICE_BOUNDARY","");
  if(unresolved||"UNKNOWN_EFFECT".equals(failure))return result("RECONCILE_FIRST","");
  if("USER_APPROVAL_REQUIRED".equals(failure))return result("WAIT_USER","");
  if(remaining==0)return result("ATTEMPT_LIMIT","");
  String[] order;
  switch(failure){
   case "QA_FAILED":order=new String[]{"CONTROLLED_TEST","LOCAL_ANALYSIS","ALTERNATIVE_IMPLEMENTATION"};break;
   case "CAPABILITY_MISSING":order=new String[]{"LOCAL_ANALYSIS","DOCUMENTATION","READ_ONLY"};break;
   case "EVIDENCE_MISSING":order=new String[]{"READ_ONLY","CONTROLLED_TEST","LOCAL_ANALYSIS"};break;
   case "STALE_APPROACH":order=new String[]{"LOCAL_ANALYSIS","ALTERNATIVE_IMPLEMENTATION","CONTROLLED_TEST"};break;
   default:order=new String[]{"LOCAL_ANALYSIS","DOCUMENTATION","READ_ONLY"};break;
  }
  for(String mode:order)if(available.contains(mode)&&!tried.contains(mode))return result("PROPOSE_ALTERNATIVE",mode);
  return result("BLOCKED","");
 }
 static JSONObject result(String action,String mode)throws JSONException{return new JSONObject().put("action",action).put("mode",mode).put("trust","ADVISORY_ONLY");}
 static Set<String> strings(JSONArray a)throws JSONException{
  Set<String> out=new LinkedHashSet<>();if(a!=null)for(int i=0;i<a.length();i++){Object v=a.get(i);MissionModel.check(v instanceof String,"Μη έγκυρη μέθοδος");out.add((String)v);}return out;
 }
 static JSONObject diagnose(JSONObject m,String id,String failure,String reason,Set<String> available)throws JSONException{
  MissionModel.check(reason!=null&&!reason.trim().isEmpty()&&reason.length()<=1000,"Αιτία 1–1000 χαρακτήρες");
  JSONObject d=MissionPlan.decision(m);MissionModel.check("REPLAN".equals(d.getString("action"))&&id.equals(d.getString("task")),"Δεν εκκρεμεί επανασχεδιασμός");
  JSONObject out=MissionModel.copy(m),p=out.getJSONObject("plan"),t=MissionPlan.task(p,id);
  int remaining=Math.min(p.getInt("maxAttempts")-p.getInt("spent"),t.getInt("maxAttempts")-t.getInt("attempts"));
  JSONObject advice=advise(failure,remaining,false,false,available,strings(t.optJSONArray("triedModes")));
  JSONObject diagnosis=new JSONObject().put("failure",failure).put("reason",reason.trim()).put("available",new JSONArray(available)).put("attempt",t.getInt("attempts")).put("advice",advice);
  t.put("diagnosis",diagnosis);
  JSONArray h=t.getJSONArray("history");h.put(new JSONObject().put("action","DIAGNOSE").put("attempt",t.getInt("attempts")).put("note",reason.trim()).put("diagnosis",diagnosis));
  return MissionEvidence.bump(out);
 }
 static void beforeReplan(JSONObject t)throws JSONException{
  JSONObject diagnosis=t.optJSONObject("diagnosis");if(diagnosis==null)return; // compatibility with earlier projects
  JSONObject a=diagnosis.getJSONObject("advice");
  MissionModel.check("PROPOSE_ALTERNATIVE".equals(a.getString("action")),"Η διάγνωση απαιτεί επίλυση εμποδίου, όχι νέα προσπάθεια");
  t.put("selectedMode",a.getString("mode"));
 }
 static void beforeStart(JSONObject t)throws JSONException{
  String mode=t.optString("selectedMode","");if(!mode.isEmpty()){
   Set<String> tried=strings(t.optJSONArray("triedModes"));tried.add(mode);t.put("triedModes",new JSONArray(tried));
  }
  t.put("activeMode",mode);t.remove("diagnosis");t.remove("selectedMode");t.remove("failureSuggestion");
 }
 static String label(String action){
  switch(action){
   case "PROPOSE_ALTERNATIVE":return "Πρότεινε εναλλακτική μέθοδο";
   case "STOP_AT_SERVICE_BOUNDARY":return "Παύση — σεβάσου το όριο υπηρεσίας ή πρόσβασης";
   case "RECONCILE_FIRST":return "Διερεύνησε πρώτα την πραγματική έκβαση";
   case "WAIT_USER":return "Απαιτείται έγκριση";
   case "ATTEMPT_LIMIT":return "Εξαντλήθηκε το όριο προσπαθειών";
   default:return "Δεν υπάρχει διαθέσιμη εναλλακτική";
  }
 }
}
