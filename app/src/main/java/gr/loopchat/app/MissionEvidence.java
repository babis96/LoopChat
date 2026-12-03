package gr.loopchat.app;
import org.json.*;
import java.util.*;
import java.security.MessageDigest;
import java.nio.charset.StandardCharsets;

/** Explicit user-recorded evidence, never automatic semantic verification. */
final class MissionEvidence {
 static String hash(String value)throws Exception{
  byte[] bytes=MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));
  StringBuilder out=new StringBuilder();for(byte b:bytes)out.append(String.format(Locale.ROOT,"%02x",b&255));return out.toString();
 }
 static JSONObject attach(JSONObject m,String id,String kind,String reference,String excerpt)throws Exception{
  MissionModel.check(Arrays.asList("USER_REFERENCE","MODEL_REPORT","LOCAL_TEXT_IDENTITY").contains(kind),"Άγνωστη προέλευση");
  MissionModel.check(reference!=null&&!reference.trim().isEmpty()&&reference.length()<=1000,"Αναφορά 1–1000 χαρακτήρες");
  MissionModel.check(excerpt!=null&&excerpt.length()<=16000,"Κείμενο έως 16000 χαρακτήρες");
  JSONObject out=MissionModel.copy(m),p=out.getJSONObject("plan"),t=MissionPlan.task(p,id);
  JSONObject d=MissionPlan.decision(m);MissionModel.check("REVIEW".equals(d.getString("action"))&&id.equals(d.getString("task")),"Αποδεικτικά μόνο στην τρέχουσα αναφορά προς έλεγχο");
  JSONArray a=t.optJSONArray("evidence");if(a==null)a=new JSONArray();
  MissionModel.check(a.length()<10,"Μέχρι 10 τεκμήρια ανά προσπάθεια");
  JSONObject e=new JSONObject().put("id",UUID.randomUUID().toString()).put("attempt",t.getInt("attempts")).put("reference",reference.trim()).put("kind",kind).put("trust","UNVERIFIED_REFERENCE");
  if("LOCAL_TEXT_IDENTITY".equals(kind)){
   MissionModel.check(!excerpt.isEmpty(),"Απαιτείται το πραγματικό κείμενο");
   e.put("sha256",hash(excerpt)).put("bytes",excerpt.getBytes(StandardCharsets.UTF_8).length).put("trust","LOCAL_TEXT_HASH_ONLY");
  }else MissionModel.check(excerpt.isEmpty(),"Κείμενο μόνο για τοπικό hash");
  a.put(e);t.put("evidence",a);return bump(out);
 }
 static JSONObject bump(JSONObject m)throws JSONException{int r=MissionModel.integer(m,"revision");MissionModel.check(r<Integer.MAX_VALUE-1,"Όριο εκδόσεων");return m.put("revision",r+1);}
 static Set<String> closure(JSONObject p,String id)throws JSONException{
  MissionPlan.task(p,id);Set<String> affected=new LinkedHashSet<>();affected.add(id);JSONArray tasks=p.getJSONArray("tasks");
  boolean change=true;while(change){change=false;for(int i=0;i<tasks.length();i++){JSONObject t=tasks.getJSONObject(i);String k=t.getString("id");if(affected.contains(k))continue;JSONArray deps=t.getJSONArray("deps");for(int j=0;j<deps.length();j++)if(affected.contains(deps.getString(j))){affected.add(k);change=true;break;}}}
  return affected;
 }
 static void idle(JSONObject p)throws JSONException{
  JSONArray a=p.getJSONArray("tasks");for(int i=0;i<a.length();i++){String s=a.getJSONObject(i).getString("state");MissionModel.check(!Arrays.asList("RUNNING","UNKNOWN","REVIEW").contains(s),"Επίλυσε πρώτα την εκκρεμή προσπάθεια");}
 }
 static JSONObject invalidate(JSONObject m,String id,String reason)throws JSONException{
  MissionModel.check(reason!=null&&!reason.trim().isEmpty()&&reason.length()<=1000,"Αιτιολόγηση 1–1000 χαρακτήρες");
  JSONObject out=MissionModel.copy(m),p=out.getJSONObject("plan");idle(p);
  MissionModel.check("USER_ACCEPTED".equals(MissionPlan.task(p,id).getString("state")),"Ανάκληση μόνο αποδεκτής εργασίας");
  Set<String> affected=closure(p,id);
  JSONObject reviews=out.getJSONObject("reviews");JSONArray tasks=p.getJSONArray("tasks");
  for(int i=0;i<tasks.length();i++){JSONObject t=tasks.getJSONObject(i);String key=t.getString("id");if(!affected.contains(key))continue;
   reviews.remove(t.getString("criterion"));String state=t.getString("state");
   if("USER_ACCEPTED".equals(state)||"FAILED".equals(state)){
    JSONArray history=t.getJSONArray("history");
    JSONObject event=new JSONObject().put("action","INVALIDATE").put("attempt",t.getInt("attempts")).put("note",reason.trim()).put("upstream",id);
    if(t.has("evidence"))event.put("evidence",t.getJSONArray("evidence"));if(t.has("report"))event.put("report",t.getString("report"));
    history.put(event);t.remove("evidence");t.remove("report");t.remove("acceptedEvidence");t.put("state","FAILED");
   }
  }
  // Old criterion claims must not be reaccepted from the previous checkpoint.
  out.put("checkpoint",JSONObject.NULL);return bump(out);
 }
}
