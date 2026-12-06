package gr.loopchat.app;
import android.content.Context;
import android.content.SharedPreferences;
import org.json.*;
import java.util.UUID;

/** Local, bounded journal. Never stores reply text, credentials or cookies. */
final class SessionJournal {
 private final SharedPreferences prefs;
 private static final String KEY="session_v1";
 private static final int MAX_EVENTS=150, MAX_SESSIONS=20;
 private static final String ARCHIVE="sessions_v1";
 SessionJournal(Context context){prefs=context.getSharedPreferences("loopchat_journal",Context.MODE_PRIVATE);}
 static void put(JSONObject o,String k,Object v){try{o.put(k,v);}catch(JSONException e){throw new IllegalStateException(e);}}
 JSONObject load(){try{return new JSONObject(prefs.getString(KEY,"{}"));}catch(Exception e){return new JSONObject();}}
 JSONArray archive(){try{return new JSONArray(prefs.getString(ARCHIVE,"[]"));}catch(Exception e){return new JSONArray();}}
 JSONObject loadForRoute(String route){JSONArray a=archive();for(int i=a.length()-1;i>=0;i--){JSONObject j=a.optJSONObject(i);if(j!=null&&route.equals(j.optString("route")))return j;}JSONObject last=load();return route.equals(last.optString("route"))?last:new JSONObject();}
 boolean save(String id,String route,JSONObject state,int rollovers,int phase,String event,boolean active){
  try{
   JSONObject previous=load();
   if(!id.equals(previous.optString("id"))){JSONArray a=archive();for(int i=a.length()-1;i>=0;i--){JSONObject x=a.optJSONObject(i);if(x!=null&&id.equals(x.optString("id"))){previous=x;break;}}}
   JSONArray events=previous.optJSONArray("events");
   if(events==null||!id.equals(previous.optString("id")))events=new JSONArray();
   JSONObject last=events.optJSONObject(events.length()-1);
   if(last==null||!event.equals(last.optString("event"))||last.optInt("count")!=state.optInt("count")||last.optInt("confirmed")!=state.optInt("confirmed")||last.optInt("phase")!=phase){
    JSONObject e=new JSONObject();put(e,"time",System.currentTimeMillis());put(e,"event",event);put(e,"count",state.optInt("count"));put(e,"confirmed",state.optInt("confirmed"));put(e,"phase",phase);events.put(e);
   }
   JSONArray bounded=new JSONArray();for(int i=Math.max(0,events.length()-MAX_EVENTS);i<events.length();i++)bounded.put(events.get(i));
   JSONObject snapshot=new JSONObject();put(snapshot,"schema",1);put(snapshot,"id",id);put(snapshot,"route",route);put(snapshot,"state",new JSONObject(state.toString()));put(snapshot,"rollovers",rollovers);put(snapshot,"phase",phase);put(snapshot,"active",active);put(snapshot,"events",bounded);put(snapshot,"updated",System.currentTimeMillis());
   JSONArray all=archive(),next=new JSONArray();for(int i=0;i<all.length();i++){JSONObject x=all.optJSONObject(i);if(x!=null&&!id.equals(x.optString("id")))next.put(x);}next.put(snapshot);
   JSONArray limited=new JSONArray();for(int i=Math.max(0,next.length()-MAX_SESSIONS);i<next.length();i++)limited.put(next.get(i));
   return prefs.edit().putString(KEY,snapshot.toString()).putString(ARCHIVE,limited.toString()).commit();
  }catch(Exception e){return false;}
 }
 static String digest(String text){try{byte[] bytes=java.security.MessageDigest.getInstance("SHA-256").digest(text.getBytes(java.nio.charset.StandardCharsets.UTF_8));StringBuilder out=new StringBuilder();for(byte b:bytes)out.append(String.format(java.util.Locale.ROOT,"%02x",b&255));return out.toString();}catch(Exception e){throw new IllegalStateException(e);}}
 static String newId(){return UUID.randomUUID().toString();}
 static boolean recoverable(JSONObject snapshot,String route){
  return snapshot.optInt("schema")==1&&route!=null&&route.equals(snapshot.optString("route"))&&snapshot.optJSONObject("state")!=null&&snapshot.optInt("phase")==0&&!snapshot.optString("id").isEmpty();
 }
 /** Only restore navigation from a matching Android instance-state token, never execution. */
 static String reopenRoute(JSONObject snapshot,String savedId,String savedRoute){
  if(snapshot==null||savedId==null||savedId.isEmpty()||savedRoute==null||!savedRoute.matches("/c/[A-Za-z0-9_-]+/?")||!savedId.equals(snapshot.optString("id"))||!recoverable(snapshot,savedRoute))return "";
  String phase=snapshot.optJSONObject("state").optString("phase");
  if("COMPLETED".equals(phase)||"STOPPED".equals(phase)||"NEEDS_USER".equals(phase))return "";
  return savedRoute;
 }
 /** New candidate routes are kept separate from proven receipts, even across a process crash. */
 static String handoffNavigation(JSONObject snapshot,String project){
  if(snapshot==null||snapshot.optInt("schema")!=1||snapshot.optInt("phase")<2)return "";
  JSONObject s=snapshot.optJSONObject("state");
  if(s==null||!project.equals(s.optString("project"))||!s.optBoolean("configDynamic")||s.has("queueId"))return "";
  String route=s.optString("handoffTarget");
  if(route.isEmpty()&&s.optBoolean("handoffClickRequested"))route=s.optString("handoffCandidate");
  return !ClassicBrowser.reopenUrl(route).isEmpty()&&!route.equals(snapshot.optString("route"))?route:"";
 }
 JSONObject latestForProject(String project){
  JSONArray a=archive();for(int i=a.length()-1;i>=0;i--){JSONObject x=a.optJSONObject(i),s=x==null?null:x.optJSONObject("state");if(s!=null&&project.equals(s.optString("project")))return x;}
  JSONObject x=load(),s=x.optJSONObject("state");return s!=null&&project.equals(s.optString("project"))?x:new JSONObject();
 }
 static boolean handoffReviewable(JSONObject snapshot,String route){
  if(snapshot==null||route==null||!route.matches("/c/[A-Za-z0-9_-]+/?"))return false;
  JSONObject st=snapshot.optJSONObject("state");
  return snapshot.optInt("schema")==1&&snapshot.optInt("phase")>=2&&st!=null&&!snapshot.optString("id").isEmpty()&&(route.equals(handoffNavigation(snapshot,st.optString("project")))||(!st.optBoolean("configDynamic")&&route.equals(st.optString("handoffTarget"))))&&!route.equals(snapshot.optString("route"));
 }
 static JSONObject reconciledHandoffState(JSONObject snapshot,String route){
  if(!handoffReviewable(snapshot,route))throw new IllegalArgumentException("Unverified handoff target");
  JSONObject old=snapshot.optJSONObject("state"),st=new JSONObject();
  for(String k:new String[]{"project","commandDigest","policyFingerprint","configMax","configStrict","configRollover","observedCompleted"})if(old.has(k))put(st,k,old.opt(k));
  boolean interrupted="capacity-reconcile".equals(old.optString("handoffMode"))||"recovery-reconcile".equals(old.optString("handoffMode"));
  RuntimeHealth.carry(old,st);put(st,"retiredUnconfirmed",old.optInt("retiredUnconfirmed")+(interrupted?Math.max(0,old.optInt("count")-old.optInt("confirmed")):0));put(st,"count",(interrupted?old.optInt("confirmed"):old.optInt("count"))+1);put(st,"confirmed",old.optInt("confirmed"));put(st,"lastConfirmedAttempt",old.optInt("lastConfirmedAttempt"));
  put(st,"running",false);put(st,"route",route);put(st,"phase","PAUSED");put(st,"pending",true);put(st,"sentTurn","");put(st,"sentUser","");put(st,"sentMatches",0);put(st,"sentAt",0);put(st,"operationStage","HANDOFF_REVIEWED");
  if(old.optBoolean("configDynamic")){
   String digest=old.optString("handoffPromptDigest");
   if(!digest.matches("[0-9a-f]{64}")||(!interrupted&&old.optInt("confirmed")!=old.optInt("count")))throw new IllegalArgumentException("Unverified dynamic handoff");
   put(st,"configDynamic",true);put(st,"confirmed",st.optInt("count"));put(st,"lastConfirmedAttempt",st.optInt("count"));put(st,"pending",false);put(st,"waitingNew",true);put(st,"sentDynamic",true);put(st,"sentPromptDigest",digest);put(st,"receiptEvidence","user_reviewed_handoff");put(st,"operationStage","ACK_REVIEWED");put(st,"handoffCommittedSource",snapshot.optString("route"));
  }
  return st;
 }
 /** Explicit, read-only reconciliation of a dynamic click after a restart. No replay. */
 static boolean dynamicReviewable(JSONObject snapshot,String route){
  if(snapshot==null||route==null||!route.matches("/c/[A-Za-z0-9_-]+/?")||!recoverable(snapshot,route))return false;
  JSONObject s=snapshot.optJSONObject("state");
  int count=s.optInt("count"),confirmed=s.optInt("confirmed");
  String phase=s.optString("phase"),stage=s.optString("operationStage");
  // A persisted active flag can survive Android process death. The caller must be idle.
  return !"COMPLETED".equals(phase)&&!"STOPPED".equals(phase)&&
   s.optBoolean("configDynamic")&&s.optBoolean("sentDynamic")&&count>0&&confirmed==count-1&&
   s.optInt("lastConfirmedAttempt")==confirmed&&(s.optBoolean("pending")||s.optBoolean("waitingNew"))&&
   ("CLICK_OBSERVED".equals(stage)||"CLICK_REQUESTED".equals(stage))&&
   !s.optString("sentTurn").isEmpty()&&!s.optString("sentRevision").isEmpty()&&
   s.optString("sentPromptDigest").matches("[a-f0-9]{64}");
 }
 static boolean dynamicReviewObservation(JSONObject snapshot,String route,JSONObject p){
  if(!dynamicReviewable(snapshot,route)||p==null)return false;
  JSONObject s=snapshot.optJSONObject("state");
  String turn=p.optString("turn"),rev=p.optString("revision"),marker=p.optString("marker");
  return route.equals(p.optString("route"))&&p.optBoolean("ok")&&p.optBoolean("documentReady")&&
   !p.optString("documentStamp").isEmpty()&&p.optBoolean("complete")&&p.optBoolean("editor")&&
   !p.optBoolean("hidden")&&!p.optBoolean("busy")&&!p.optBoolean("draft")&&!p.optBoolean("error")&&
   !p.optBoolean("alertUnconfirmed")&&!p.optBoolean("conversationFull")&&
   !turn.isEmpty()&&!turn.startsWith("mounted:")&&!turn.equals(s.optString("sentTurn"))&&
   !rev.isEmpty()&&!rev.equals(s.optString("sentRevision"))&&
   ("TB_COMPLETE".equals(marker)||("TB_CONTINUE".equals(marker)&&p.optBoolean("validNextPrompt")));
 }
 static boolean sameDynamicReview(JSONObject a,JSONObject b){
  if(a==null||b==null)return false;
  for(String k:new String[]{"route","documentStamp","turn","revision","marker"})if(a.optString(k).isEmpty()||!a.optString(k).equals(b.optString(k)))return false;
  return true;
 }
 static JSONObject reconciledDynamicState(JSONObject snapshot,String route,JSONObject first,JSONObject second){
  if(!dynamicReviewObservation(snapshot,route,first)||!dynamicReviewObservation(snapshot,route,second)||!sameDynamicReview(first,second))throw new IllegalArgumentException("Unverified dynamic response");
  try{
   JSONObject s=new JSONObject(snapshot.getJSONObject("state").toString());
   put(s,"confirmed",s.optInt("count"));put(s,"lastConfirmedAttempt",s.optInt("count"));
   put(s,"pending",false);put(s,"waitingNew",false);put(s,"running",false);put(s,"phase","PAUSED");
   put(s,"operationStage","ACK_OBSERVED");put(s,"receiptEvidence","user_reviewed_response");
   put(s,"recoveryGuard",false);put(s,"initialRecovery",false);put(s,"receiptCandidateTurn","");put(s,"receiptCandidateRevision","");put(s,"receiptCandidateAt",0);
   for(String k:new String[]{"stableSince","unknownSince","staleSince","alertSince","busySince"})put(s,k,0);
   return s;
  }catch(JSONException e){throw new IllegalStateException(e);}
 }
 static boolean ambiguous(JSONObject snapshot){
  JSONObject s=snapshot.optJSONObject("state");
  return snapshot.optInt("phase")!=0||(s!=null&&(s.optBoolean("pending")||(s.optBoolean("waitingNew")&&s.optInt("lastConfirmedAttempt")<s.optInt("count"))));
 }
 String history(){
  JSONObject s=load();JSONArray events=s.optJSONArray("events");if(events==null||events.length()==0)return "Δεν υπάρχει αποθηκευμένη συνεδρία.";
  StringBuilder out=new StringBuilder("Συνεδρία "+s.optString("id")+"\n");
  java.text.DateFormat fmt=java.text.DateFormat.getDateTimeInstance();
  for(int i=events.length()-1;i>=0;i--){JSONObject e=events.optJSONObject(i);if(e==null)continue;out.append(fmt.format(new java.util.Date(e.optLong("time")))).append(" · ").append(e.optString("event")).append(" · ").append(e.optInt("confirmed")).append("/").append(e.optInt("count")).append("\n");}
  return out.toString();
 }
}
