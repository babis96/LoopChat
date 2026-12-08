package gr.loopchat.app;
import org.json.JSONObject;

/** Frozen user-authorized settings for an active session. Runtime conditions remain live. */
final class CoreSettings {
 final int max,duration;
 final boolean strict,dynamic,rollover,recover,deleteRetired;
 final boolean attachProject;
 final ResourcePolicy.Profile profile;
 final ProjectPolicy policy;
 CoreSettings(int max,int duration,boolean strict,boolean dynamic,boolean rollover,boolean recover,boolean deleteRetired,ResourcePolicy.Profile profile,ProjectPolicy policy){
  this(max,duration,strict,dynamic,rollover,recover,deleteRetired,profile,policy,false);
 }
 CoreSettings(int max,int duration,boolean strict,boolean dynamic,boolean rollover,boolean recover,boolean deleteRetired,ResourcePolicy.Profile profile,ProjectPolicy policy,boolean attachProject){
  this.attachProject=attachProject;
  this.max=max;this.duration=duration;this.strict=strict;this.dynamic=dynamic;this.rollover=rollover;this.recover=recover;this.deleteRetired=deleteRetired;this.profile=profile;this.policy=policy;
 }
 JSONObject decisionConfig(boolean initialAuthorized,boolean backgroundAllowed,boolean batch,boolean queued,boolean handoffAllowed,boolean recoveryAllowed){
  JSONObject cfg=new JSONObject();
  CoreJournalWriter.put(cfg,"strict",strict);CoreJournalWriter.put(cfg,"dynamic",dynamic);CoreJournalWriter.put(cfg,"initialAuthorized",initialAuthorized);
  CoreJournalWriter.put(cfg,"max",max);CoreJournalWriter.put(cfg,"delay",8000);CoreJournalWriter.put(cfg,"allowHidden",backgroundAllowed);
  CoreJournalWriter.put(cfg,"rollover",policy.rollover(rollover));CoreJournalWriter.put(cfg,"dynamicRollover",dynamic&&!batch&&!queued);
  CoreJournalWriter.put(cfg,"idleRollover",dynamic&&handoffAllowed);CoreJournalWriter.put(cfg,"timeoutRecovery",recoveryAllowed);
  return cfg;
 }
}
