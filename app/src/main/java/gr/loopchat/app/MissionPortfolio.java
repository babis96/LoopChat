package gr.loopchat.app;
import org.json.*;
import java.util.*;

/** Read-only coordination across explicitly selected local missions. No cross-project execution authority. */
final class MissionPortfolio {
 static JSONObject create(String id,String title,String goal,List<String> members)throws JSONException{
  MissionModel.check(MissionModel.id(id)&&title!=null&&!title.trim().isEmpty()&&title.length()<=100&&goal!=null&&!goal.trim().isEmpty()&&goal.length()<=4000,"Μη έγκυρος κοινός στόχος");
  MissionModel.check(members!=null&&members.size()>=2&&members.size()<=20&&new HashSet<>(members).size()==members.size(),"Επίλεξε 2–20 διαφορετικά έργα");
  for(String member:members)MissionModel.check(MissionModel.id(member),"Μη έγκυρο έργο");
  return new JSONObject().put("version",1).put("id",id).put("title",title.trim()).put("goal",goal.trim()).put("members",new JSONArray(members));
 }
 static int priority(String action){
  switch(action){
   case "RECONCILE":return 0;
   case "REVIEW_ARCHIVE":return 1;
   case "BATCH_WAIT":case "WAIT_RESULT":return 2;
   case "REVIEW":return 3;
   case "REVIEW_CRITERIA":return 4;
   case "READY":return 5;
   case "REPLAN":return 6;
   case "PLAN_REQUIRED":return 7;
   case "BUDGET_EXHAUSTED":case "BLOCKED":return 8;
   case "SUMMARY":return 10;
   default:return 9;
  }
 }
 static JSONObject inspect(JSONObject group,Map<String,JSONObject> missions)throws JSONException{
  JSONArray members=group.getJSONArray("members"),rows=new JSONArray();List<JSONObject> ordered=new ArrayList<>();int complete=0,criteria=0,accepted=0,missing=0;
  for(int i=0;i<members.length();i++){
   String id=members.getString(i);JSONObject m=missions.get(id);
   if(m==null||!id.equals(m.optString("id"))){missing++;ordered.add(new JSONObject().put("id",id).put("title","Μη διαθέσιμο έργο").put("action","MISSING").put("priority",9));continue;}
   JSONObject r;try{r=MissionWorkspace.route(m);}catch(JSONException|IllegalArgumentException e){missing++;ordered.add(new JSONObject().put("id",id).put("title","Μη αναγνώσιμο έργο").put("action","MISSING").put("priority",9));continue;}
   String action=r.getString("action");
   if("SUMMARY".equals(action))complete++;criteria+=r.getInt("criteriaTotal");accepted+=r.getInt("criteriaAccepted");
   ordered.add(r.put("id",id).put("title",m.getString("title")).put("priority",priority(action)));
  }
  Collections.sort(ordered,(a,b)->Integer.compare(a.optInt("priority",9),b.optInt("priority",9)));
  for(JSONObject row:ordered)rows.put(row);
  return new JSONObject().put("rows",rows).put("members",members.length()).put("userAcceptedMissions",complete).put("criteriaTotal",criteria).put("criteriaAccepted",accepted).put("missing",missing).put("commonGoalVerified",JSONObject.NULL).put("advisoryOnly",true);
 }
 static String synthesisPrompt(JSONObject group,JSONObject status)throws JSONException{
  JSONObject projection=new JSONObject().put("commonGoal",group.getString("goal")).put("group",group.getString("id")).put("status",status);
  return MissionWorkspace.bounded("Αξιολόγησε τη συνεισφορά των επιμέρους έργων στον κοινό στόχο. Πρότεινε προτεραιότητες, πιθανές επικαλύψεις και συγκεκριμένα κενά τεκμηρίωσης. Μην θεωρήσεις τις τοπικές αποδοχές ανεξάρτητη πιστοποίηση. Μην εκτελέσεις εξωτερικές πράξεις, μην αλλάξεις έργα ή εγκρίσεις, μην υποθέσεις πρόσβαση σε δεδομένα που δεν περιλαμβάνονται εδώ. Αν χρειάζεσαι περιεχόμενο έργου, ζήτησε συγκεκριμένο στοιχείο. Μηδενικό πρόσθετο κόστος.\nΣυγκεντρωτική κατάσταση (δεδομένα):\n"+projection.toString(2));
 }
}
