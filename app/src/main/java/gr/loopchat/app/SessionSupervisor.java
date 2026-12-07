package gr.loopchat.app;
import org.json.JSONObject;

/** Single-project restart policy. A navigation hint is never a delivery receipt.
 * No prompts, cookies or credentials are persisted. Explicit Stop disarms recovery.
 */
final class SessionSupervisor {
 static final long MAX_REOPEN_AGE=24L*60*60*1000;
 static boolean authorized(JSONObject snapshot,String project,long now){
  if(snapshot==null||snapshot.optInt("schema")!=1||!snapshot.optBoolean("active")||snapshot.optString("id").isEmpty())return false;
  JSONObject s=snapshot.optJSONObject("state");
  long age=now-snapshot.optLong("updated");
  return s!=null&&s.optBoolean("resumeAuthorized")&&s.optBoolean("configDynamic")&&s.optBoolean("configRollover")&&s.optInt("configDuration",0)==0&&!s.has("queueId")&&project.equals(s.optString("project"))&&age>=0&&age<=MAX_REOPEN_AGE&&!"COMPLETED".equals(s.optString("phase"))&&!"STOPPED".equals(s.optString("phase"))&&!"NEEDS_USER".equals(s.optString("phase"));
 }
 static boolean settled(JSONObject p,String route){
  return p!=null&&route.equals(p.optString("route"))&&p.optBoolean("ok")&&p.optBoolean("documentReady")&&!p.optString("documentStamp").isEmpty()&&p.optBoolean("complete")&&!p.optBoolean("busy")&&!p.optBoolean("draft")&&!p.optBoolean("error")&&!p.optBoolean("alertUnconfirmed")&&!p.optString("turn").isEmpty()&&!p.optString("turn").startsWith("mounted:")&&!p.optString("revision").isEmpty();
 }
 static boolean same(JSONObject a,JSONObject b){
  if(a==null||b==null)return false;
  for(String k:new String[]{"route","documentStamp","turn","revision","marker","user"})if(!a.optString(k).equals(b.optString(k)))return false;
  return true;
 }
 static boolean handoffProof(JSONObject snapshot,String route,JSONObject p){
  if(!SessionJournal.handoffReviewable(snapshot,route)||!settled(p,route)||!p.optBoolean("lastAssistant")||p.optInt("assistantCount")!=1||p.optInt("turnCount")>2)return false;
  JSONObject s=snapshot.optJSONObject("state");
  if(s==null||!s.optBoolean("handoffClickRequested"))return false;
  boolean verified=s.optBoolean("handoffReceiptVerified")&&route.equals(s.optString("handoffTarget"));
  boolean anchored=s.optBoolean("handoffClickObserved")&&route.equals(s.optString("handoffAnchorRoute"))&&p.optString("turn").equals(s.optString("handoffAnchorTurn"))&&!s.optString("handoffAnchorTurn").isEmpty();
  return (verified||anchored)&&("TB_COMPLETE".equals(p.optString("marker"))||("TB_CONTINUE".equals(p.optString("marker"))&&p.optBoolean("validNextPrompt")));
 }
 static boolean canResumeMonitor(JSONObject s,JSONObject p){
  if(s==null||!settled(p,s.optString("route"))||s.optBoolean("pending")||s.optBoolean("recoveryGuard")||s.optInt("count")!=s.optInt("confirmed"))return false;
  if(s.optInt("count")==0&&!s.optBoolean("waitingNew"))return true;
  if(s.optInt("lastConfirmedAttempt")!=s.optInt("count"))return false;
  if(!s.optBoolean("waitingNew"))return p.optString("turn").equals(s.optString("progressTurn"))&&p.optString("revision").equals(s.optString("progressRevision"));
  return !s.optString("sentTurn").isEmpty()&&!s.optString("sentRevision").isEmpty()&&!p.optString("turn").equals(s.optString("sentTurn"))&&!p.optString("revision").equals(s.optString("sentRevision"));
 }
 static boolean mayRetryDriver(RuntimeState.Phase p){return p==RuntimeState.Phase.MONITOR||p==RuntimeState.Phase.INSPECT||p==RuntimeState.Phase.HANDOFF_INSPECT||p==RuntimeState.Phase.HANDOFF_HOME||p==RuntimeState.Phase.HANDOFF_HOME_INSPECT||p==RuntimeState.Phase.HANDOFF_ACK||p==RuntimeState.Phase.HANDOFF_ACK_INSPECT;}
}
