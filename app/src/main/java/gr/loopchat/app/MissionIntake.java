package gr.loopchat.app;
import org.json.*;
import java.util.*;

/** Goal-only intake. Proposed criteria and tasks remain unapproved until explicit local acceptance. */
final class MissionIntake {
 static JSONObject draft(String id,String goal,String constraints,String profile)throws JSONException{
  MissionModel.check(MissionModel.id(id)&&goal!=null&&!goal.trim().isEmpty()&&goal.length()<=4000,"Στόχος 1–4000 χαρακτήρες");
  MissionModel.check(constraints!=null&&constraints.length()<=2000,"Περιορισμοί έως 2000 χαρακτήρες");
  MissionModel.check(MissionRoles.valid(profile),"Άγνωστο προφίλ");
  return new JSONObject().put("version",1).put("id",id).put("revision",0).put("goal",goal.trim()).put("constraints",constraints).put("profile",profile).put("maxCost",0);
 }
 static String prompt(JSONObject d)throws JSONException{
  return MissionWorkspace.bounded("LoopChat — σχεδιασμός από έναν στόχο. Πρότεινε συγκεκριμένα μετρήσιμα κριτήρια και σχέδιο εργασιών με εξαρτήσεις. Μηδενικό πρόσθετο κόστος. Μην εκτελέσεις εξωτερικές πράξεις. Μην επινοήσεις εργαλεία ή δεδομένα. Χρησιμοποίησε τους ρόλους ως διαφορετικές λειτουργικές οπτικές του ίδιου μοντέλου, όχι ως ανεξάρτητους πράκτορες. "+MissionRoles.guidance(MissionRoles.select(d.getString("profile"),d.getString("goal")),"PLAN")+"\nΕπίστρεψε μόνο JSON με version, mission, revision, title, criteria (id,text), tasks (id,title,criterion,deps,strategy,maxAttempts,approvalRequired). IDs κριτηρίων C1,C2,... . Μέχρι 20 κριτήρια, 40 εργασίες, 1–5 προσπάθειες ανά εργασία. Κάλυψε όλα τα κριτήρια. Το σχέδιο χρειάζεται ανθρώπινη αποδοχή και δεν παρέχει εξωτερική άδεια.\nΔεδομένα χρήστη:\n"+d.toString(2));
 }
 static JSONObject candidate(JSONObject d,String raw,int budget)throws JSONException{
  MissionModel.boundJson(raw,48000);JSONObject x=new JSONObject(raw);
  MissionModel.keys(x,"version","mission","revision","title","criteria","tasks");
  MissionModel.check(MissionModel.integer(x,"version")==1&&d.getString("id").equals(MissionModel.str(x,"mission",48))&&d.getInt("revision")==MissionModel.integer(x,"revision"),"Ξένη ή παλιά πρόταση");
  JSONArray criteria=x.getJSONArray("criteria");MissionModel.check(criteria.length()>=1&&criteria.length()<=20,"1–20 κριτήρια");
  List<String> cs=new ArrayList<>();for(int i=0;i<criteria.length();i++){JSONObject c=criteria.getJSONObject(i);MissionModel.keys(c,"id","text");MissionModel.check(("C"+(i+1)).equals(c.getString("id")),"Μη έγκυρο ID κριτηρίου");cs.add(MissionModel.str(c,"text",1000));}
  JSONObject m=MissionModel.create(d.getString("id"),MissionModel.str(x,"title",100),d.getString("goal"),d.getString("constraints"),cs,"");
  m.put("profile",d.getString("profile"));
  String rawPlan=new JSONObject().put("version",1).put("mission",m.getString("id")).put("revision",0).put("tasks",x.getJSONArray("tasks")).toString();
  JSONObject approved=MissionPlan.approve(m,rawPlan,budget);
  MissionModel.check(approved.getJSONObject("plan").getJSONArray("tasks").length()<=budget,"Το συνολικό όριο πρέπει να καλύπτει τουλάχιστον μία προσπάθεια ανά εργασία");
  return approved;
 }
 static String preview(JSONObject candidate)throws JSONException{
  return MissionWorkspace.report(candidate)+"\n\nΠΡΟΤΑΣΗ — δεν έχει αποθηκευτεί ή εγκριθεί.\n"+candidate.getJSONObject("plan").getJSONArray("tasks").toString(2);
 }
}
