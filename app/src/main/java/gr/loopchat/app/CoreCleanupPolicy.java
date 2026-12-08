package gr.loopchat.app;
import org.json.JSONObject;

/** Only an explicitly authorized exact, uninterrupted handoff can schedule deletion.
 * A missing or ambiguous receipt never authorizes deletion or local history pruning.
 */
final class CoreCleanupPolicy {
 static boolean candidate(LoopCoreSession core,String old,boolean foreground,boolean bound,boolean retireAllowed){
  if(core==null||core.settings==null||old==null||old.isEmpty()||!foreground||!bound||!retireAllowed||!core.settings.deleteRetired||!core.settings.dynamic)return false;
  JSONObject state=core.state;
  return core.runtime.handoff()==0&&!core.receiptCommand.isEmpty()&&!state.optBoolean("recoveryGuard")&&!state.optBoolean("pending")&&state.optInt("count")>0&&state.optInt("count")==state.optInt("confirmed")&&state.optInt("count")==state.optInt("lastConfirmedAttempt")&&old.equals(state.optString("cleanupOldRoute"))&&old.equals(state.optString("handoffCommittedSource"))&&state.optBoolean("cleanupExactAuthorized")&&!old.equals(core.sessionRoute)&&!ClassicBrowser.reopenUrl(old).isEmpty();
 }
}
