package gr.loopchat.app;

import org.json.JSONObject;

/** Journal metadata and deduplication independent of Android UI controls. */
final class CoreJournalWriter {
 static void put(JSONObject state,String key,Object value){
  try{state.put(key,value);}catch(org.json.JSONException e){throw new IllegalStateException(e);}
 }
 static boolean save(LoopCoreSession c,SessionJournal journal,String event,boolean running,boolean force,
                     String policyFingerprint,int max,boolean strict,boolean dynamic,boolean rollover,int duration,boolean resume,int rollovers,int phase){
  if(journal==null||c.sessionId.isEmpty())return false;
  JSONObject state=c.state;
  put(state,"project",c.sessionProject);put(state,"policyFingerprint",policyFingerprint);put(state,"commandDigest",c.commandDigest);
  put(state,"configMax",max);put(state,"configStrict",strict);put(state,"configDynamic",dynamic);put(state,"configRollover",rollover);
  put(state,"configDuration",duration);put(state,"resumeAuthorized",running&&resume);
  String sig=event+"|"+running+"|"+phase+"|"+state.optInt("count")+"|"+state.optInt("confirmed")+"|"+state.optBoolean("pending")+"|"+state.optBoolean("waitingNew")+"|"+state.optString("sentTurn")+"|"+state.optString("operationStage")+"|"+state.optString("liveResponseTurn")+"|"+state.optInt("observedCompleted")+"|"+state.optInt("identicalReplies")+"|"+c.sessionRoute+"|"+RuntimeHealth.signature(state);
  if(!force&&sig.equals(c.journalSignature))return true;
  if(!journal.save(c.sessionId,c.sessionRoute,state,rollovers,phase,event,running)){c.journalFault=true;return false;}
  c.journalSignature=sig;return true;
 }
}
