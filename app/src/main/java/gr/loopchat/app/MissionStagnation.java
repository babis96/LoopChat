package gr.loopchat.app;
import org.json.*;
import java.util.*;

/** Conservative lexical signals. Similarity is not semantic equivalence or proof of failure. */
final class MissionStagnation {
 static Set<String> tokens(String s){
  Set<String> out=new HashSet<>();String normalized=s.toLowerCase(Locale.ROOT);
  for(String word:normalized.split("[^\\p{L}\\p{N}]+"))if(word.length()>=3)out.add(word);
  return out;
 }
 static boolean similar(String a,String b){
  Set<String> x=tokens(a),y=tokens(b);if(x.size()<8||y.size()<8)return false;
  Set<String> union=new HashSet<>(x);union.addAll(y);Set<String> common=new HashSet<>(x);common.retainAll(y);
  return common.size()*100>=85*union.size();
 }
 static JSONObject inspect(JSONObject m)throws JSONException{
  JSONObject p=m.optJSONObject("plan");int closeReports=0,repeatRefs=0,recentFailures=0;JSONArray flagged=new JSONArray();
  if(p!=null){JSONArray tasks=p.getJSONArray("tasks");
   for(int i=0;i<tasks.length();i++){
    JSONObject t=tasks.getJSONObject(i);JSONArray h=t.getJSONArray("history");String priorReport=null;Set<String> prevRefs=null;int consecutive=0;boolean flag=false;
    for(int k=0;k<h.length();k++){
     JSONObject e=h.getJSONObject(k);String a=e.optString("action");
     if("REPORT".equals(a)||"APPLIED".equals(a)){
      String current=e.optString("note");if(priorReport!=null&&similar(priorReport,current)){closeReports++;flag=true;}priorReport=current;
     }
     if("ACCEPT".equals(a)||"REJECT".equals(a)){
      JSONArray evidence=e.optJSONArray("evidence");Set<String> refs=new HashSet<>();
      if(evidence!=null)for(int j=0;j<evidence.length();j++){JSONObject ref=evidence.getJSONObject(j);String value=ref.optString("reference").trim();if(!value.isEmpty())refs.add(value);}
      if(prevRefs!=null&&!refs.isEmpty()&&refs.equals(prevRefs)){repeatRefs++;flag=true;}prevRefs=refs;
     }
     if("REJECT".equals(a)||"NOT_APPLIED".equals(a))consecutive++;
     if("ACCEPT".equals(a))consecutive=0;
    }
    recentFailures+=consecutive;if(consecutive>=2)flag=true;
    if(flag)flagged.put(t.getString("id"));
   }
  }
  return new JSONObject().put("similarReports",closeReports).put("repeatedReferenceSets",repeatRefs).put("unresolvedFailureStreaks",recentFailures).put("flaggedTasks",flagged).put("advisoryOnly",true).put("warning",flagged.length()>0);
 }
}
