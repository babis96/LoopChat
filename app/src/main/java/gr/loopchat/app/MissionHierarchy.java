package gr.loopchat.app;
import org.json.*;
import java.util.*;

/** Decompose an unattempted task without weakening existing dependencies or approval requirements. */
final class MissionHierarchy {
 static boolean eligible(JSONObject t){return "PENDING".equals(t.optString("state"))&&t.optInt("attempts",-1)==0&&t.optInt("depth",0)<3;}
 static JSONObject candidate(JSONObject m,String raw)throws JSONException{
  MissionModel.boundJson(raw,16000);JSONObject x=new JSONObject(raw);MissionModel.keys(x,"mission","revision","parent","children");
  MissionModel.check(m.getString("id").equals(MissionModel.str(x,"mission",48))&&m.getInt("revision")==MissionModel.integer(x,"revision"),"Ξένη ή παλιά πρόταση");
  JSONObject old=m.getJSONObject("plan");MissionEvidence.idle(old);String parentId=MissionModel.str(x,"parent",48);JSONObject parent=MissionPlan.task(old,parentId);
  MissionModel.check(eligible(parent),"Διάσπαση μόνο μη εκτελεσμένης εργασίας, βάθος έως 3");
  JSONArray children=x.getJSONArray("children"),tasks=old.getJSONArray("tasks"),archive=old.optJSONArray("decompositions");
  MissionModel.check(children.length()>=2&&children.length()<=8&&tasks.length()+children.length()-1<=40&&(archive==null||archive.length()<40),"Όριο υποεργασιών");
  Set<String> used=new HashSet<>(),ids=new LinkedHashSet<>();for(int i=0;i<tasks.length();i++)used.add(tasks.getJSONObject(i).getString("id"));
  if(archive!=null)for(int i=0;i<archive.length();i++)used.add(archive.getJSONObject(i).getJSONObject("parent").getString("id"));
  for(int i=0;i<children.length();i++){JSONObject c=children.getJSONObject(i);MissionModel.keys(c,"id","title","deps","maxAttempts");String id=MissionModel.str(c,"id",48);MissionModel.check(MissionModel.id(id)&&!used.contains(id)&&ids.add(id),"Διπλό ή παλιό ID");}
  JSONArray defs=new JSONArray();Map<String,JSONObject> prior=new HashMap<>();
  for(int i=0;i<tasks.length();i++){
   JSONObject t=tasks.getJSONObject(i);String id=t.getString("id");if(id.equals(parentId))continue;prior.put(id,t);JSONObject def=definition(t);JSONArray deps=t.getJSONArray("deps");Set<String> next=new LinkedHashSet<>();
   for(int j=0;j<deps.length();j++){String dep=deps.getString(j);if(parentId.equals(dep)){MissionModel.check(t.getInt("attempts")==0,"Δεν αλλάζει εξάρτηση εκτελεσμένης εργασίας");next.addAll(ids);}else next.add(dep);}
   def.put("deps",new JSONArray(next));defs.put(def);
  }
  for(int i=0;i<children.length();i++){JSONObject c=children.getJSONObject(i);String id=c.getString("id");Set<String> deps=new LinkedHashSet<>();JSONArray d=c.getJSONArray("deps");Set<String> own=new HashSet<>();
   for(int j=0;j<d.length();j++){Object v=d.get(j);MissionModel.check(v instanceof String&&ids.contains(v)&&!id.equals(v)&&own.add((String)v),"Μη έγκυρη εξάρτηση υποεργασίας");}
   JSONArray pd=parent.getJSONArray("deps");for(int j=0;j<pd.length();j++)deps.add(pd.getString(j));deps.addAll(own);
   defs.put(new JSONObject().put("id",id).put("title",MissionModel.str(c,"title",200)).put("criterion",parent.getString("criterion")).put("deps",new JSONArray(deps)).put("strategy","initial").put("maxAttempts",MissionModel.integer(c,"maxAttempts")).put("approvalRequired",parent.getBoolean("approvalRequired")));
  }
  JSONObject base=MissionModel.copy(m);base.remove("plan");
  JSONObject sorted=MissionPlan.proposal(base,new JSONObject().put("version",1).put("mission",m.getString("id")).put("revision",m.getInt("revision")).put("tasks",defs).toString());
  JSONArray ordered=sorted.getJSONArray("tasks"),merged=new JSONArray();int unfinished=0;
  for(int i=0;i<ordered.length();i++){JSONObject def=ordered.getJSONObject(i),prev=prior.get(def.getString("id")),t;
   if(prev!=null)t=MissionModel.copy(prev).put("deps",def.getJSONArray("deps"));
   else t=def.put("state","PENDING").put("attempts",0).put("strategies",new JSONArray().put("initial")).put("strategyDescription",def.getString("title")).put("strategyDescriptions",new JSONArray().put(def.getString("title"))).put("history",new JSONArray()).put("depth",parent.optInt("depth",0)+1).put("parent",parentId);
   if(!"USER_ACCEPTED".equals(t.getString("state")))unfinished++;merged.put(t);
  }
  MissionModel.check(unfinished<=old.getInt("maxAttempts")-old.getInt("spent"),"Ανεπαρκές υπόλοιπο προσπαθειών");
  JSONObject out=MissionModel.copy(m),p=out.getJSONObject("plan");p.put("tasks",merged);
  JSONArray history=p.optJSONArray("decompositions");if(history==null)history=new JSONArray();history.put(new JSONObject().put("parent",MissionModel.copy(parent)).put("children",new JSONArray(ids)).put("revision",m.getInt("revision")));p.put("decompositions",history);
  JSONObject reviews=out.getJSONObject("reviews");for(String affected:MissionEvidence.closure(old,parentId))reviews.remove(MissionPlan.task(old,affected).getString("criterion"));out.put("checkpoint",JSONObject.NULL);return MissionEvidence.bump(out);
 }
 static JSONObject definition(JSONObject t)throws JSONException{JSONObject d=new JSONObject();for(String k:new String[]{"id","title","criterion","deps","strategy","maxAttempts","approvalRequired"})d.put(k,t.get(k));return d;}
 static String prompt(JSONObject m,String id)throws JSONException{
  JSONObject p=m.getJSONObject("plan");MissionEvidence.idle(p);JSONObject t=MissionPlan.task(p,id);MissionModel.check(eligible(t),"Μη διαθέσιμη διάσπαση");
  return MissionWorkspace.bounded("Πρότεινε 2–8 ουσιαστικές υποεργασίες για την εργασία. Χωρίς εξωτερικές πράξεις. Διατήρησε τον στόχο και τις εγκρίσεις. JSON μόνο: mission, revision, parent, children (id,title,deps,maxAttempts). Οι deps περιέχουν μόνο IDs νέων υποεργασιών. Οι παλιές εξαρτήσεις κληρονομούνται αυτόματα. Μηδενικό πρόσθετο κόστος.\n"+new JSONObject().put("mission",m.getString("id")).put("revision",m.getInt("revision")).put("goal",m.getString("goal")).put("constraints",m.getString("constraints")).put("parent",definition(t)).toString(2));
 }
}
