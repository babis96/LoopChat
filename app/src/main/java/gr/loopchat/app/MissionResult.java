package gr.loopchat.app;
import org.json.*;
import java.util.*;

/** One user-pasted result transaction, bound to mission, revision, task and attempt. */
final class MissionResult {
 static final int MAX_RAW=16000;
 static JSONObject importResult(JSONObject m,String raw)throws JSONException{
  MissionModel.boundJson(raw,MAX_RAW);
  JSONObject x=new JSONObject(raw);if(x.has("failureSuggestion"))MissionModel.keys(x,"version","mission","revision","task","attempt","status","report","references","failureSuggestion");else MissionModel.keys(x,"version","mission","revision","task","attempt","status","report","references");
  MissionModel.check(MissionModel.integer(x,"version")==1&&m.getString("id").equals(MissionModel.str(x,"mission",48))&&MissionModel.integer(x,"revision")==m.getInt("revision"),"Ξένη ή παλιά αναφορά");
  JSONObject d=MissionPlan.decision(m);String id=MissionModel.str(x,"task",48);
  MissionModel.check("WAIT_RESULT".equals(d.getString("action"))&&id.equals(d.getString("task")),"Δεν αντιστοιχεί στην ενεργή εργασία");
  JSONObject t=MissionPlan.task(m.getJSONObject("plan"),id);
  MissionModel.check(MissionModel.integer(x,"attempt")==t.getInt("attempts"),"Λάθος προσπάθεια");
  String status=MissionModel.str(x,"status",30),report=MissionModel.str(x,"report",1000);
  MissionModel.check("REPORTED".equals(status)||"UNKNOWN".equals(status),"Μη έγκυρη κατάσταση αναφοράς");
  JSONArray refs=x.getJSONArray("references");MissionModel.check(refs.length()<=10,"Μέχρι 10 αναφορές");
  MissionModel.check(!"UNKNOWN".equals(status)||refs.length()==0,"Αβέβαιη έκβαση: πρώτα συμφωνία");
  Set<String> seen=new HashSet<>();JSONArray records=new JSONArray();
  for(int i=0;i<refs.length();i++){
   Object v=refs.get(i);MissionModel.check(v instanceof String,"Απαιτείται αναφορά κειμένου");
   String ref=((String)v).trim();MissionModel.check(!ref.isEmpty()&&ref.length()<=1000&&seen.add(ref),"Κενή, μεγάλη ή διπλή αναφορά");
   records.put(new JSONObject().put("id",UUID.randomUUID().toString()).put("attempt",t.getInt("attempts")).put("reference",ref).put("kind","MODEL_REPORT").put("trust","UNVERIFIED_REFERENCE"));
  }
  JSONObject suggestion=null;if(x.has("failureSuggestion")&&!x.isNull("failureSuggestion")){
   JSONObject q=x.getJSONObject("failureSuggestion");MissionModel.keys(q,"failure","reason");String failure=MissionModel.str(q,"failure",40);MissionModel.check(Arrays.asList(MissionStrategy.FAILURES).contains(failure),"Άγνωστη προτεινόμενη αιτία");
   MissionModel.check(!"UNKNOWN_EFFECT".equals(failure)||"UNKNOWN".equals(status),"Αβέβαιη έκβαση απαιτεί UNKNOWN");
   suggestion=new JSONObject().put("failure",failure).put("reason",MissionModel.str(q,"reason",1000)).put("trust","UNVERIFIED_REPORT");
  }
  JSONObject out=MissionPlan.transition(m,id,"UNKNOWN".equals(status)?"UNKNOWN":"REPORT",report);
  if(suggestion!=null)MissionPlan.task(out.getJSONObject("plan"),id).put("failureSuggestion",suggestion);
  if("REPORTED".equals(status))MissionPlan.task(out.getJSONObject("plan"),id).put("evidence",records);
  return out;
 }
 static String instructions(JSONObject m)throws JSONException{
  JSONObject d=MissionPlan.decision(m);MissionModel.check("WAIT_RESULT".equals(d.getString("action")),"Δεν υπάρχει ενεργή εργασία");
  String id=d.getString("task");JSONObject t=MissionPlan.task(m.getJSONObject("plan"),id);
  JSONObject example=new JSONObject().put("version",1).put("mission",m.getString("id")).put("revision",m.getInt("revision")).put("task",id).put("attempt",t.getInt("attempts")).put("status","REPORTED").put("report","Συγκεκριμένη αναφορά έως 1000 χαρακτήρες").put("references",new JSONArray()).put("failureSuggestion",JSONObject.NULL);
  return "Στο τέλος δώσε το ακόλουθο JSON για χειροκίνητη εισαγωγή της εργασίας. Μην αλλάξεις αναγνωριστικά ή αριθμούς. Αν η έκβαση εξωτερικής ενέργειας είναι αβέβαιη, status UNKNOWN, references κενός πίνακας. Διαφορετικά REPORTED και πραγματικές αναφορές (έως 10 συμβολοσειρές, όχι επινοημένες). Προαιρετικά failureSuggestion: null ή αντικείμενο με failure (ένα από QA_FAILED, CAPABILITY_MISSING, EVIDENCE_MISSING, STALE_APPROACH, UNKNOWN_EFFECT, ACCESS_DENIED, USAGE_LIMIT, USER_APPROVAL_REQUIRED, RESOURCE_LIMIT) και reason. Πρόκειται για μη επαληθευμένη πρόταση προς επιβεβαίωση. Η εισαγωγή δεν σημαίνει αποδοχή.\n"+example.toString(2);
 }
}
