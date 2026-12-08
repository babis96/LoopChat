package gr.loopchat.app;
import org.json.JSONObject;

/** Production observation lane: identity checks, progress and adaptive polling. No UI dependency. */
final class CoreMonitor {
 static long interval(LoopCoreSession core,ResourcePolicy.Profile profile,boolean foreground,long lastFullAt,JSONObject activitySample,long now){
  boolean generating="GENERATING".equals(core.state.optString("phase")),offline=core.connectivity.offline();
  long interval=ResourcePolicy.polling(profile,core.runtime.active()||core.runtime.evaluating(),generating,offline);
  if(core.runtime.active()&&!offline&&ViewHealth.useLightLane(generating,core.state.optBoolean("recoveryGuard"),activitySample.optBoolean("valid"),lastFullAt,now))interval=ResourcePolicy.activityPolling(profile,foreground,interval);
  return core.memoryGate.polling(ResourcePolicy.handoffPolling(interval,core.runtime.handoff(),core.state.optInt("rendererRetryStreak")));
 }
 static boolean valid(LoopCoreSession core,JSONObject sample,String document){
  return sample!=null&&sample.optBoolean("valid")&&core.sessionRoute.equals(sample.optString("route"))&&document.equals(sample.optString("documentStamp"));
 }
 static boolean accept(LoopCoreSession core,JSONObject previous,JSONObject sample,long now){
  boolean same=previous.optBoolean("valid")&&sample.optString("key").equals(previous.optString("key"))&&sample.optString("documentStamp").equals(previous.optString("documentStamp"));
  boolean content=same&&(sample.optLong("content")>previous.optLong("content")||sample.optLong("height")>previous.optLong("height")+1);
  boolean scroll=same&&sample.optLong("scroll")>previous.optLong("scroll");
  if(content&&"GENERATING".equals(core.state.optString("phase")))CoreJournalWriter.put(core.state,"busySince",now);
  if(scroll)CoreJournalWriter.put(core.state,"lastVisualActivity",now);
  return content;
 }
}
